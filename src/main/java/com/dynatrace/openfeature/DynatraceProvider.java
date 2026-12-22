package com.dynatrace.openfeature;

import dev.openfeature.contrib.tools.flagd.api.FlagStoreException;
import dev.openfeature.contrib.tools.flagd.core.FlagdCore;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.EventProvider;
import dev.openfeature.sdk.Hook;
import dev.openfeature.sdk.Metadata;
import dev.openfeature.sdk.ProviderEvaluation;
import dev.openfeature.sdk.ProviderEventDetails;
import dev.openfeature.sdk.ProviderState;
import dev.openfeature.sdk.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dynatrace OpenFeature provider for Java (server-side).
 *
 * <p>Wraps flagd-core for in-process evaluation and adds HTTP config fetching from the
 * Dynatrace CDN with ETag revalidation, SSE change notifications, polling, retry, and state
 * management. Records evaluation metrics in-process and periodically POSTs them to the Dynatrace
 * metrics endpoint.
 *
 * <p>When SSE is connected, polling acts as a 10-minute safety net. When SSE is
 * disconnected or unavailable, polling runs every 10 seconds for faster recovery.
 *
 * <p>Usage:
 * <pre>{@code
 * // minimal
 * OpenFeatureAPI.getInstance().setProvider(new DynatraceProvider("dt01.server_us_abcdef1234.de848e97a9cc4cc78aae568e65f49a9d_a1b2c3d4e5"));
 *
 * // with proxy override
 * OpenFeatureAPI.getInstance().setProvider(
 *     new DynatraceProvider("dt01.server_us_abcdef1234.de848e97a9cc4cc78aae568e65f49a9d_a1b2c3d4e5",
 *         DynatraceProviderOptions.builder().configOrigin("https://my-proxy.example.com").build()));
 * }</pre>
 */
public final class DynatraceProvider extends EventProvider {

    private static final Logger log = LoggerFactory.getLogger(DynatraceProvider.class);

    static final String PROVIDER_NAME = "dynatrace";

    /** Poll interval when SSE is connected: SSE delivers notifications, polling is a safety net. */
    static final Duration POLL_INTERVAL_SSE_CONNECTED = Duration.ofMinutes(10);

    /** Poll interval when SSE is disconnected or disabled: aggressive, to catch missed notifications. */
    static final Duration POLL_INTERVAL_SSE_DISCONNECTED = Duration.ofSeconds(10);

    static final Duration GRACE_PERIOD = Duration.ofMinutes(1);

    /** SDK key format: {token}.server_{geo}_{publicRandom}.{secret}_{sha1} */
    static final Pattern KEY_PATTERN = Pattern.compile(
            "^(dt[0-9]{2})\\.(server)_([a-z]{2,})_([a-zA-Z0-9]{10,})\\.([a-fA-F0-9]{32,})_([a-f0-9]{10,})$");

    static final String ENV_SDK_KEY = "DT_FM_SDK_KEY";

    private static final Metadata METADATA = () -> PROVIDER_NAME;

    private final String cdnUrl;
    private final boolean sseEnabled;
    private final FlagdCore flagdCore;
    private final CdnFetcher fetcher;
    private final Duration gracePeriod;
    private final Duration pollIntervalConnected;
    private final Duration pollIntervalDisconnected;
    private final DynatraceMetricsAggregator metricsAggregator;
    private final EvaluationMetricsFlusher metricsFlusher;

    // Hook is used as a raw type to match OpenFeature's getProviderHooks() contract:
    //   public List<Hook> getProviderHooks()  // raw on purpose; hooks have heterogeneous T
    @SuppressWarnings("rawtypes")
    private final List<Hook> providerHooks;
    private final AtomicBoolean shutdown = new AtomicBoolean(false);

    private final AtomicReference<ProviderState> state = new AtomicReference<>(ProviderState.NOT_READY);

    /** True while the SSE stream is open; only selects the poll cadence. */
    private final AtomicBoolean sseConnected = new AtomicBoolean(false);

    /**
     * The stream the current config advertises, or null. Set before the stream is started, so its
     * own callbacks are recognised; a replaced stream's callbacks are ignored. Guarded by {@code this}.
     */
    private SseManager sseManager;
    private volatile PollingManager pollingManager;

    // grace timer: transitions STALE -> ERROR after grace period
    private volatile ScheduledExecutorService graceScheduler;
    private volatile ScheduledFuture<?> graceTimer;

    /**
     * Creates a provider configured entirely from env vars; the SDK key is read from
     * {@code DT_FM_SDK_KEY}.
     *
     * @throws IllegalArgumentException if {@code DT_FM_SDK_KEY} is unset or malformed, or an env value is invalid
     */
    public DynatraceProvider() {
        this(null, null);
    }

    /**
     * Creates a provider from options; the SDK key is read from {@code DT_FM_SDK_KEY}.
     *
     * @param options optional configuration (e.g. proxy base URL override)
     * @throws IllegalArgumentException if {@code DT_FM_SDK_KEY} is unset or malformed, or an env value is invalid
     */
    public DynatraceProvider(DynatraceProviderOptions options) {
        this(null, options);
    }

    /**
     * Creates a provider from the SDK key. CDN URL is derived automatically from the key.
     *
     * @param sdkKey SDK key in the format {@code dt{NN}.server_{geo}_{rand}.{secret}_{sha}};
     *               if null or blank, {@code DT_FM_SDK_KEY} is used
     * @throws IllegalArgumentException if no key is supplied or it is malformed
     */
    public DynatraceProvider(String sdkKey) {
        this(sdkKey, null);
    }

    /**
     * Creates a provider from the SDK key with additional options. Options not set in code
     * fall back to their env vars.
     *
     * @param sdkKey   SDK key in the format {@code dt{NN}.server_{geo}_{rand}.{secret}_{sha}};
     *                 if null or blank, {@code DT_FM_SDK_KEY} is used
     * @param options  optional configuration (e.g. proxy base URL override)
     * @throws IllegalArgumentException if no key is supplied, it is malformed, or an env value is invalid
     */
    public DynatraceProvider(String sdkKey, DynatraceProviderOptions options) {
        this(sdkKey, options, System::getenv);
    }

    // tests only: env lookup
    DynatraceProvider(String sdkKey, DynatraceProviderOptions options, Function<String, String> env) {
        this(resolveSdkKey(sdkKey, env), DynatraceProviderOptions.withEnvFallback(options, env),
                new FlagdCore(), buildDefaultHttpClient());
    }

    // for testing
    DynatraceProvider(String sdkKey, String cdnUrl, FlagdCore flagdCore, CdnFetcher fetcher) {
        this(sdkKey, null, cdnUrl, flagdCore, fetcher, buildDefaultHttpClient(),
                POLL_INTERVAL_SSE_CONNECTED, POLL_INTERVAL_SSE_DISCONNECTED, GRACE_PERIOD);
    }

    // for testing: a single fixed poll interval for both SSE states (cadence independent of SSE)
    DynatraceProvider(String sdkKey, String cdnUrl, FlagdCore flagdCore, CdnFetcher fetcher,
                      Duration pollInterval, Duration gracePeriod) {
        this(sdkKey, null, cdnUrl, flagdCore, fetcher, buildDefaultHttpClient(),
                pollInterval, pollInterval, gracePeriod);
    }

    // tests only: lets tests inject every collaborator individually
    DynatraceProvider(String sdkKey, DynatraceProviderOptions options, FlagdCore flagdCore, HttpClient httpClient) {
        this(sdkKey, options, buildCdnUrl(sdkKey, options), flagdCore,
                new CdnFetcher(buildCdnUrl(sdkKey, options), httpClient), httpClient,
                POLL_INTERVAL_SSE_CONNECTED, POLL_INTERVAL_SSE_DISCONNECTED, GRACE_PERIOD);
    }

    // tests only: production wiring with an overridden SSE-connected poll interval and grace period
    DynatraceProvider(String sdkKey, DynatraceProviderOptions options,
                      Duration pollIntervalConnected, Duration gracePeriod) {
        this(sdkKey, options, buildCdnUrl(sdkKey, options), new FlagdCore(), buildDefaultHttpClient(),
                pollIntervalConnected, gracePeriod);
    }

    private DynatraceProvider(String sdkKey, DynatraceProviderOptions options, String cdnUrl, FlagdCore flagdCore,
                              HttpClient httpClient, Duration pollIntervalConnected, Duration gracePeriod) {
        this(sdkKey, options, cdnUrl, flagdCore, new CdnFetcher(cdnUrl, httpClient), httpClient,
                pollIntervalConnected, POLL_INTERVAL_SSE_DISCONNECTED, gracePeriod);
    }

    // tests only: as above, plus a pre-built CdnFetcher and timing controls (fixed cadence both states)
    DynatraceProvider(String sdkKey, DynatraceProviderOptions options, FlagdCore flagdCore, CdnFetcher fetcher,
                      Duration pollInterval, Duration gracePeriod) {
        this(sdkKey, options, buildCdnUrl(sdkKey, options), flagdCore, fetcher, buildDefaultHttpClient(),
                pollInterval, pollInterval, gracePeriod);
    }

    // for testing: distinct connected/disconnected cadences, to observe the SSE-transition consequence
    DynatraceProvider(String sdkKey, String cdnUrl, FlagdCore flagdCore, CdnFetcher fetcher,
                      Duration pollIntervalConnected, Duration pollIntervalDisconnected,
                      Duration gracePeriod) {
        this(sdkKey, null, cdnUrl, flagdCore, fetcher, buildDefaultHttpClient(),
                pollIntervalConnected, pollIntervalDisconnected, gracePeriod);
    }

    private DynatraceProvider(String sdkKey, DynatraceProviderOptions options, String cdnUrl,
                              FlagdCore flagdCore, CdnFetcher fetcher, HttpClient metricsHttpClient,
                              Duration pollIntervalConnected, Duration pollIntervalDisconnected,
                              Duration gracePeriod) {
        String trimmedSdkKey = validateSdkKey(sdkKey).group(0);
        DynatraceProviderOptions safeOptions = options == null ? DynatraceProviderOptions.builder().build() : options;
        this.cdnUrl = cdnUrl;
        this.sseEnabled = safeOptions.isSseEnabled();
        this.flagdCore = flagdCore;
        this.fetcher = fetcher;
        this.pollIntervalConnected = pollIntervalConnected;
        this.pollIntervalDisconnected = pollIntervalDisconnected;
        this.gracePeriod = gracePeriod;
        this.metricsAggregator = new DynatraceMetricsAggregator(safeOptions.getMetricsHardCapDistinctFlags());
        this.metricsFlusher = new EvaluationMetricsFlusher(
                metricsAggregator,
                metricsHttpClient,
                trimmedSdkKey,
                buildMetricsUrl(trimmedSdkKey, safeOptions),
                safeOptions.getMetricsFlushInterval(),
                safeOptions.getMetricsSoftCapDistinctFlags(),
                resolveSdkVersion(),
                PROVIDER_NAME);
        this.providerHooks = Collections.singletonList(
                new DynatraceMetricsHook(metricsAggregator, Clock.systemUTC(), metricsFlusher::onRecord));
    }

    private static String resolveSdkKey(String sdkKey, Function<String, String> env) {
        if (sdkKey != null && !sdkKey.isBlank()) {
            return sdkKey;
        }
        String fromEnv = DynatraceProviderOptions.readEnv(env, ENV_SDK_KEY);
        if (fromEnv == null) {
            throw new IllegalArgumentException(
                    "SDK key is required; pass sdkKey or set " + ENV_SDK_KEY);
        }
        try {
            validateSdkKey(fromEnv);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(ENV_SDK_KEY + ": " + e.getMessage());
        }
        return fromEnv;
    }

    static String buildCdnUrl(String sdkKey, DynatraceProviderOptions options) {
        Matcher m = validateSdkKey(sdkKey);
        String trimmed = m.group(0);
        String type = m.group(2);
        String geo = m.group(3);
        URI override = options != null ? options.getConfigOrigin() : null;
        String base = override != null
                ? override.getScheme() + "://" + override.getAuthority() + "/" + type + "/"
                : "https://cdn." + geo + ".fm.dynatrace.com/" + type + "/";
        return base + trimmed + ".json";
    }

    static String buildMetricsUrl(String sdkKey, DynatraceProviderOptions options) {
        if (options != null && options.getMetricsUrl() != null) {
            return options.getMetricsUrl();
        }
        Matcher m = validateSdkKey(sdkKey);
        String geo = m.group(3);
        return "https://metrics." + geo + ".fm.dynatrace.com/v1/metrics";
    }

    private static Matcher validateSdkKey(String sdkKey) {
        if (sdkKey == null || sdkKey.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
        String trimmed = sdkKey.strip();
        Matcher m = KEY_PATTERN.matcher(trimmed);
        if (!m.matches()) {
            int lastDot = trimmed.lastIndexOf('.');
            String publicPart = lastDot > 0 ? trimmed.substring(0, lastDot) : "<redacted>";
            throw new IllegalArgumentException(
                    "invalid key (public: '" + publicPart + "'); "
                    + "expected dt{NN}.server_{geo}_{rand}.{secret}_{sha}");
        }
        return m;
    }

    @Override
    public Metadata getMetadata() {
        return METADATA;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List<Hook> getProviderHooks() {
        return providerHooks;
    }

    /**
     * Fetches the initial configuration from the CDN, starts polling, opens the SSE connection,
     * and starts the evaluation-metrics flusher.
     *
     * <p>Initialization order (per spec 3.1):
     * <ol>
     *   <li>Fetch flagd config JSON from CDN</li>
     *   <li>Load config into flagd-core</li>
     *   <li>Start polling timer, only once step 1 has completed, so the initial fetch never
     *       contends with the first tick (spec 2.1.1)</li>
     *   <li>Open SSE connection (async; errors handled by callbacks), only once polling has
     *       started, so the catch-up fetch on connect has a manager to run on</li>
     *   <li>Emit {@code PROVIDER_READY} (via return)</li>
     * </ol>
     *
     * <p>A failed initial fetch still starts the polling timer before rethrowing, so it recovers
     * like any other failure (spec 2.4); otherwise a transient 5xx at startup would strand the
     * provider in {@code ERROR} with nothing scheduled to retry. There is no config to read an
     * SSE URL from in that case, so it polls at the disconnected cadence until a poll succeeds
     * and SSE starts from the config that poll returned.
     */
    @Override
    public void initialize(EvaluationContext evaluationContext) throws Exception {
        String host = URI.create(cdnUrl).getHost();
        log.info("initializing Dynatrace feature flag provider (host={})", host);
        if (!sseEnabled) {
            log.debug("SSE disabled by configuration; running in polling-only mode");
        }

        // Created before the fetch: the failure path needs it for the grace timer.
        graceScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "dt-provider-grace-timer");
            t.setDaemon(true);
            return t;
        });

        RuntimeException initFailure = null;
        String initialConfig = null;
        try {
            FetchResult result;
            try {
                result = fetcher.fetch();
            } catch (IOException e) {
                throw new RuntimeException("initial CDN fetch failed: " + e.getMessage(), e);
            }

            if (result.isSkipped()) {
                throw new RuntimeException("initial CDN fetch was skipped; no request was made");
            }
            if (!result.isSuccess()) {
                throw new RuntimeException("initial CDN fetch returned HTTP " + result.getStatusCode());
            }

            String body = result.getBody();
            if (body == null || body.isBlank()) {
                throw new RuntimeException("initial CDN response body was empty");
            }

            try {
                flagdCore.setFlags(body);
                fetcher.commit();
                updateMetricsVersionFromFlagSet();
            } catch (FlagStoreException e) {
                throw new RuntimeException("initial CDN config is invalid: " + e.getMessage(), e);
            }

            state.set(ProviderState.READY);
            initialConfig = body;
        } catch (RuntimeException e) {
            // Don't rethrow yet: polling below recovers; nothing was committed, so its first fetch is unconditional.
            initFailure = e;
            state.set(ProviderState.ERROR);
            log.error("initialization failed; starting polling-only recovery at {}: {}",
                    pollIntervalDisconnected, e.getMessage());
        }

        // Started only now, after the initial fetch has completed, so init never contends with
        // the first tick (spec 2.1.1). Reached on the failure path too.
        pollingManager = new PollingManager(
                fetcher::fetch,
                this::storeFlags,
                fetcher::commit,
                fetcher::isNewerThanCommitted,
                this::onConfigurationChanged,
                this::onFetchSuccess,
                this::onFetchFailure,
                pollIntervalDisconnected);
        pollingManager.start();
        metricsFlusher.start();

        if (initialConfig != null) {
            syncSse(initialConfig);
        }

        if (initFailure != null) {
            throw initFailure;
        }
        log.info("Dynatrace provider initialized successfully");
    }

    /**
     * Follows the SSE stream advertised in {@code body}: opens it if none is open, reconnects when
     * its URL has rotated, and closes it when the config no longer advertises one, falling back to
     * polling only. Called with every config that is applied, so the post-failed-init recovery
     * path opens the stream on its first successful poll too.
     *
     * <p>The decision and the field swap happen under the monitor; stopping and starting run
     * outside it, so a blocking close cannot stall shutdown or the SSE callbacks.
     */
    private void syncSse(String body) {
        if (!sseEnabled) {
            return;
        }
        URI cdnUri = URI.create(cdnUrl);
        String sseUrl = extractSseUrl(body, cdnUri.getScheme() + "://" + cdnUri.getAuthority());

        SseManager toStop;
        SseManager toStart = null;
        synchronized (this) {
            if (shutdown.get()) {
                return;
            }
            SseManager current = sseManager;
            if (sseUrl == null) {
                if (current == null) {
                    return;
                }
                log.info("config no longer advertises an SSE stream; falling back to polling only");
            } else if (current != null) {
                if (current.url().equals(sseUrl)) {
                    return;
                }
                log.info("SSE stream URL rotated; reconnecting");
            }
            toStop = current;
            detachSseLocked();
            if (sseUrl != null) {
                toStart = newSseManager(sseUrl);
                sseManager = toStart;
            }
        }

        if (toStop != null) {
            toStop.stop();
        }
        if (toStart != null) {
            startSse(toStart);
        }
    }

    /**
     * Forgets the current stream and, if it was connected, returns polling to the disconnected
     * cadence. The caller stops the stream outside the monitor.
     */
    private void detachSseLocked() {
        sseManager = null;
        if (sseConnected.getAndSet(false)) {
            PollingManager pm = pollingManager;
            if (pm != null) {
                pm.setInterval(pollIntervalDisconnected);
            }
        }
    }

    /** Builds a stream whose callbacks name it, so they can be ignored once it is replaced. */
    private SseManager newSseManager(String sseUrl) {
        AtomicReference<SseManager> self = new AtomicReference<>();
        SseManager sm = new SseManager(sseUrl,
                () -> onSseConnected(self.get()),
                () -> onSseDisconnected(self.get()),
                msg -> onSseMessage(self.get(), msg));
        self.set(sm);
        return sm;
    }

    private void startSse(SseManager sm) {
        try {
            sm.start();
        } catch (Exception e) {
            log.warn("failed to start SSE connection; falling back to polling-only mode: {}", e.getMessage());
            synchronized (this) {
                if (sseManager == sm) {
                    sseManager = null;
                }
            }
            sm.stop();
            return;
        }
        boolean superseded;
        synchronized (this) {
            superseded = sseManager != sm;
        }
        if (superseded) {
            // shutdown or a newer config replaced this stream while it was starting; its stop()
            // may have run before start() had anything to close, so close it here.
            log.debug("SSE stream replaced while connecting; closing it");
            sm.stop();
        }
    }

    /**
     * Closes SSE, stops polling, cancels in-flight requests, performs a final metrics flush, and
     * cleans up. Idempotent.
     */
    @Override
    public void shutdown() {
        if (!shutdown.compareAndSet(false, true)) {
            return;
        }
        log.info("shutting down Dynatrace provider");

        // spec 6.1: close SSE first. A stream still starting sees it was detached and closes itself.
        SseManager sm;
        synchronized (this) {
            sm = sseManager;
            sseManager = null;
        }
        if (sm != null) {
            sm.stop();
        }
        PollingManager pm = pollingManager;
        if (pm != null) {
            pm.stop();
        }
        cancelGraceTimer();
        ScheduledExecutorService gs = graceScheduler;
        if (gs != null) {
            gs.shutdown();
        }
        try {
            metricsFlusher.shutdown();
        } catch (RuntimeException e) {
            log.warn("metrics flusher shutdown failed: {}", e.toString());
        }
        state.set(ProviderState.NOT_READY);
        super.shutdown();
        log.info("Dynatrace provider shut down");
    }

    // SSE callbacks name the stream they came from, so one already replaced or closed cannot act.
    private synchronized void onSseConnected(SseManager source) {
        if (source != null && source == sseManager) {
            onSseConnected();
        }
    }

    private synchronized void onSseDisconnected(SseManager source) {
        if (source != null && source == sseManager) {
            onSseDisconnected();
        }
    }

    private void onSseMessage(SseManager source, SseMessage msg) {
        synchronized (this) {
            if (source == null || source != sseManager) {
                return;
            }
        }
        onSseMessage(msg);
    }

    // SSE only selects the poll cadence; provider state follows CDN fetch outcomes alone.
    synchronized void onSseConnected() {
        sseConnected.set(true);
        PollingManager pm = pollingManager;
        if (pm == null) {
            return;
        }
        log.info("SSE connected");
        // catch up on anything announced while the stream was down; never dropped
        pm.requestOutOfBandFetch(null);
    }

    synchronized void onSseDisconnected() {
        if (!sseConnected.getAndSet(false)) {
            return;
        }
        log.warn("SSE disconnected; poll interval switched to {}", pollIntervalDisconnected);
        PollingManager pm = pollingManager;
        if (pm != null) {
            pm.setInterval(pollIntervalDisconnected);
        }
    }

    /** The poll/fetch coordinator, or null before {@link #initialize} has run. */
    PollingManager pollingManager() {
        return pollingManager;
    }

    /**
     * Handles a parsed SSE message per the SSE message format spec:
     * <ul>
     *   <li>Ignores any type other than {@code refetchConfig} (this is a server-side provider).</li>
     *   <li>Otherwise triggers a conditional GET against the CDN URL.</li>
     * </ul>
     *
     * <p>The message is only a "something changed" signal; the fetch always pulls CDN-current
     * config, and {@link CdnFetcher} rejects any response whose {@code Last-Modified} isn't newer
     * than what we last applied (it returns 304). Duplicate, stale, or out-of-order pokes
     * therefore collapse to a cheap conditional GET.
     *
     * <p>The announced {@code lastModified} is forwarded only so a re-fetch deferred behind an
     * in-flight fetch can be dropped when that fetch already returned a config at least as new
     * (KB section 2.1.1). It never drops the notification up front.
     */
    void onSseMessage(SseMessage msg) {
        if (msg == null) {
            return;
        }
        if (!SseMessage.TYPE_REFETCH_CONFIG.equals(msg.type)) {
            log.debug("ignoring SSE message of type '{}' (server provider only handles '{}')",
                    msg.type, SseMessage.TYPE_REFETCH_CONFIG);
            return;
        }
        log.debug("SSE refetchConfig received; triggering CDN re-fetch (lastModified={})",
                msg.lastModified);
        PollingManager pm = pollingManager;
        if (pm != null) {
            pm.requestOutOfBandFetch(msg.lastModified);
        }
    }

    // -- poll callbacks --

    // package-private to let tests drive a config switch without standing up a real PollingManager
    List<String> storeFlags(String json) {
        if (shutdown.get()) {
            throw new IllegalStateException(
                    "storeFlags called after provider shutdown; ignoring new config");
        }
        DynatraceMetricsAggregator.DrainedBatch sealedMetrics = metricsAggregator.drain();
        metricsFlusher.enqueueSealedBatch(sealedMetrics);
        metricsFlusher.triggerFlush();
        try {
            List<String> changed = flagdCore.setFlagsAndGetChangedKeys(json);
            updateMetricsVersionFromFlagSet();
            // Every applied config may open, rotate or withdraw the stream
            syncSse(json);
            return changed;
        } catch (FlagStoreException e) {
            throw new RuntimeException("failed to store flag configuration: " + e.getMessage(), e);
        }
    }

    private void updateMetricsVersionFromFlagSet() {
        Object version = flagdCore.getFlagSetMetadata().get("version");
        if (version instanceof String) {
            metricsAggregator.setVersion((String) version);
        }
    }

    private synchronized void onFetchSuccess() {
        if (sseConnected.get()) {
            pollingManager.setInterval(pollIntervalConnected);
        }
        cancelGraceTimer();
        ProviderState current = state.get();
        if (current == ProviderState.STALE || current == ProviderState.ERROR) {
            if (state.compareAndSet(current, ProviderState.READY)) {
                log.info("recovered from {} to READY", current);
                emitProviderReady(ProviderEventDetails.builder()
                        .message("recovered")
                        .build());
            }
        }
    }

    private synchronized void onFetchFailure(String reason) {
        // fetch at the fast cadence until one succeeds, even with SSE connected
        pollingManager.setInterval(pollIntervalDisconnected);
        if (state.compareAndSet(ProviderState.READY, ProviderState.STALE)) {
            log.warn("fetch failed, transitioning to STALE: {}", reason);
            emitProviderStale(ProviderEventDetails.builder()
                    .message(reason)
                    .build());
            startGraceTimer();
        } else {
            log.warn("fetch failed (state={}): {}", state.get(), reason);
        }
    }

    private void onConfigurationChanged(List<String> changedKeys) {
        emitProviderConfigurationChanged(ProviderEventDetails.builder()
                .flagsChanged(changedKeys)
                .build());
    }

    // -- grace timer --

    private synchronized void startGraceTimer() {
        cancelGraceTimer();
        try {
            graceTimer = graceScheduler.schedule(
                    this::graceExpired,
                    gracePeriod.toMillis(),
                    TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            // scheduler already shut down; ignore
        }
    }

    private synchronized void cancelGraceTimer() {
        ScheduledFuture<?> timer = graceTimer;
        if (timer != null) {
            timer.cancel(false);
            graceTimer = null;
        }
    }

    private synchronized void graceExpired() {
        if (state.compareAndSet(ProviderState.STALE, ProviderState.ERROR)) {
            log.error("grace period expired, transitioning to ERROR");
            emitProviderError(ProviderEventDetails.builder()
                    .message("grace period expired; CDN unreachable")
                    .build());
        }
    }

    // -- flag evaluation (delegate to flagd-core) --

    @Override
    public ProviderEvaluation<Boolean> getBooleanEvaluation(String key, Boolean defaultValue, EvaluationContext ctx) {
        return flagdCore.resolveBooleanValue(key, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
        return flagdCore.resolveStringValue(key, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<Integer> getIntegerEvaluation(String key, Integer defaultValue, EvaluationContext ctx) {
        return flagdCore.resolveIntegerValue(key, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
        return flagdCore.resolveDoubleValue(key, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
        return flagdCore.resolveObjectValue(key, defaultValue, ctx);
    }

    @Override
    public ProviderState getState() {
        return state.get();
    }

    // -- utilities --

    /**
     * Extracts the SSE URL from the CDN config JSON, using {@code fallbackOrigin} as the base
     * URL origin when the stream entry uses a structured {@code endpoint} with no explicit origin.
     *
     * <p>Looks for the first entry in {@code eventStreams} with {@code type == "sse"}.
     * Returns null if the field is absent or no SSE entry is present.
     */
    static String extractSseUrl(String configJson, String fallbackOrigin) {
        CdnConfigJSON config = CdnConfigJSON.parse(configJson);
        return config != null ? config.sseUrl(fallbackOrigin) : null;
    }

    private static HttpClient buildDefaultHttpClient() {
        return HttpClient.newBuilder().build();
    }

    private static String resolveSdkVersion() {
        Package pkg = DynatraceProvider.class.getPackage();
        String version = pkg == null ? null : pkg.getImplementationVersion();
        return version != null && !version.isBlank() ? version : "0.0.0";
    }
}
