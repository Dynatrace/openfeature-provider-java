package com.dynatrace.openfeature;

import com.launchdarkly.eventsource.*;
import com.launchdarkly.eventsource.background.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Manages the SSE connection to the Ably event stream.
 *
 * <p>Message payloads are JSON envelopes parsed into {@link SseMessage} and dispatched to the
 * {@code onMessage} callback. Unparseable payloads are dropped (logged at debug). The SSE URL is
 * treated as an opaque HTTP endpoint — no Ably SDK is used. Reconnection backoff is delegated to
 * {@code okhttp-eventsource}.
 */
final class SseManager {

    private static final Logger log = LoggerFactory.getLogger(SseManager.class);

    // drops a silent stream; tolerates one missed 60s keepalive
    private static final long IDLE_TIMEOUT_SECONDS = 150;

    private final String sseUrl;
    // callbacks receive this manager, so the provider can ignore a replaced stream
    private final Consumer<SseManager> onConnected;
    private final Consumer<SseManager> onDisconnected;
    private final BiConsumer<SseManager, SseMessage> onMessage;

    // volatile: stop() may run on another thread while start() is still opening the stream
    private volatile BackgroundEventSource backgroundEventSource;

    SseManager(String sseUrl, Consumer<SseManager> onConnected, Consumer<SseManager> onDisconnected,
               BiConsumer<SseManager, SseMessage> onMessage) {
        this.sseUrl = sseUrl;
        this.onConnected = onConnected;
        this.onDisconnected = onDisconnected;
        this.onMessage = onMessage;
    }

    /** The stream URL this manager connects to; compared against each new config to detect rotation. */
    String url() {
        return sseUrl;
    }

    void start() {
        EventSource.Builder eventSourceBuilder = new EventSource.Builder(ConnectStrategy.http(URI.create(sseUrl)).clientBuilderActions(clientBuilder ->
                clientBuilder
                        .readTimeout(IDLE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        ));
        backgroundEventSource = new BackgroundEventSource.Builder(createHandler(), eventSourceBuilder).build();
        backgroundEventSource.start();
        log.info("SSE manager started (url={})", maskUrl(sseUrl));
    }

    /** Package-private for testing — creates the event handler that routes SSE callbacks. */
    BackgroundEventHandler createHandler() {
        return new BackgroundEventHandler() {
            @Override
            public void onOpen() {
                log.info("SSE connection opened (url={})", maskUrl(sseUrl));
                onConnected.accept(SseManager.this);
            }

            @Override
            public void onClosed() {
                log.info("SSE connection closed");
                onDisconnected.accept(SseManager.this);
            }

            @Override
            public void onMessage(String event, MessageEvent messageEvent) {
                String data = messageEvent.getData();
                SseMessage parsed = SseMessage.parse(data);
                if (parsed == null) {
                    log.debug("SSE event received (event={}) but payload unparseable; ignoring", event);
                    return;
                }
                log.debug("SSE event received (event={}, type={}, lastModified={})",
                        event, parsed.type, parsed.lastModified);
                onMessage.accept(SseManager.this, parsed);
            }

            @Override
            public void onComment(String comment) {
                // keep-alive comments; ignore
            }

            @Override
            public void onError(Throwable t) {
                log.warn("SSE error (url={}): {}", maskUrl(sseUrl), t.getMessage());
                onDisconnected.accept(SseManager.this);
            }
        };
    }

    void stop() {
        BackgroundEventSource bes = backgroundEventSource;
        if (bes != null) {
            try {
                bes.close();
            } catch (Exception e) {
                log.warn("error closing SSE connection: {}", e.getMessage());
            }
            log.info("SSE manager stopped");
        }
    }

    /** Masks the query string (contains Ably credentials) for safe logging. */
    private static String maskUrl(String url) {
        int q = url.indexOf('?');
        return q >= 0 ? url.substring(0, q) + "?<redacted>" : url;
    }
}
