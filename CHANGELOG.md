# Changelog

## [0.7.1](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.7.0...v0.7.1) (2026-12-23)


### ✨ New Features

* **sse:** follow stream changes advertised by new configs ([#81](https://github.com/Dynatrace/openfeature-provider-java/issues/81)) ([dd891aa](https://github.com/Dynatrace/openfeature-provider-java/commit/dd891aaa86cae0c7aa44dcaf70fe7e440b9ee643))


### 🐛 Bug Fixes

* **deps:** bump the minor-and-patch group with 3 updates ([#80](https://github.com/Dynatrace/openfeature-provider-java/issues/80)) ([bdcc401](https://github.com/Dynatrace/openfeature-provider-java/commit/bdcc40134d2195130993d24a9941c217e29f61d0))


### 🧹 Chore

* **deps-dev:** bump the minor-and-patch group with 3 updates ([#77](https://github.com/Dynatrace/openfeature-provider-java/issues/77)) ([6137c20](https://github.com/Dynatrace/openfeature-provider-java/commit/6137c2023c2f4157d7e519d23e9652dc1ada2ea8))
* **deps:** bump com.dynatrace.openfeature:dynatrace-openfeature-provider-java from 0.6.0-alpha to 0.7.0 in /examples/local-demo in the local-demo-minor-and-patch group ([#76](https://github.com/Dynatrace/openfeature-provider-java/issues/76)) ([f452170](https://github.com/Dynatrace/openfeature-provider-java/commit/f4521705b7fc39fdf375c3eeb65bdce2e15b154d))
* remove one-off release-as overrides ([#73](https://github.com/Dynatrace/openfeature-provider-java/issues/73)) ([4bb7016](https://github.com/Dynatrace/openfeature-provider-java/commit/4bb70169b4ae3ce3b9770e9f78c3139075d850b3))

## [0.7.0](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.6.1-alpha...v0.7.0) (2026-12-03)


### 🐛 Bug Fixes

* **deps:** bump and shade okhttp-eventsource ([#70](https://github.com/Dynatrace/openfeature-provider-java/issues/70)) ([00b8d4e](https://github.com/Dynatrace/openfeature-provider-java/commit/00b8d4e5f62734766554a58322ca0d9ffb4f7f3e))


### 🧹 Chore

* **deps-dev:** bump org.codehaus.mojo:exec-maven-plugin from 3.7.0 to 3.8.0 in /examples/local-demo in the local-demo-minor-and-patch group ([#69](https://github.com/Dynatrace/openfeature-provider-java/issues/69)) ([8df7568](https://github.com/Dynatrace/openfeature-provider-java/commit/8df7568f4b00bbd801327363b522b24a3c4ecd9a))
* **deps-dev:** bump org.junit.platform:junit-platform-suite from 1.13.4 to 6.1.3 ([#59](https://github.com/Dynatrace/openfeature-provider-java/issues/59)) ([001169f](https://github.com/Dynatrace/openfeature-provider-java/commit/001169f12e45f4857031cf69e52580461ac3a8b9))
* drop alpha prerelease; release-as next minor ([#72](https://github.com/Dynatrace/openfeature-provider-java/issues/72)) ([2c2ed80](https://github.com/Dynatrace/openfeature-provider-java/commit/2c2ed80d867a32c7101cc31e6f3a731f0ed89dda))

## [0.6.1-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.6.0-alpha...v0.6.1-alpha) (2026-12-01)


### ✨ New Features

* read provider config from environment variables (ref: AI-1638) ([#63](https://github.com/Dynatrace/openfeature-provider-java/issues/63)) ([d8725d8](https://github.com/Dynatrace/openfeature-provider-java/commit/d8725d87d83b5d1c5178675fde5a3c2ee2388f52))
* send per-evaluation flag version in metrics ([#67](https://github.com/Dynatrace/openfeature-provider-java/issues/67)) ([70987e7](https://github.com/Dynatrace/openfeature-provider-java/commit/70987e79fe8d2926a024d0be78cfac978e623ef1))


### 🐛 Bug Fixes

* commit CDN validators only after the config applies ([#49](https://github.com/Dynatrace/openfeature-provider-java/issues/49)) ([6dc2826](https://github.com/Dynatrace/openfeature-provider-java/commit/6dc2826359ef9983f8d46de4002835c2332c6d62))
* **deps:** bump the minor-and-patch group with 11 updates ([#55](https://github.com/Dynatrace/openfeature-provider-java/issues/55)) ([07f40d0](https://github.com/Dynatrace/openfeature-provider-java/commit/07f40d009581f22b84a8042d3dda08027fdc94a1))
* e2e background steps adjustments ([#64](https://github.com/Dynatrace/openfeature-provider-java/issues/64)) ([95dfd2a](https://github.com/Dynatrace/openfeature-provider-java/commit/95dfd2a22a7a005a24844515dd7d3f5f863e800c))


### 🧹 Chore

* **deps:** bump com.dynatrace.openfeature:dynatrace-openfeature-provider-java from 0.5.0-alpha to 0.6.0-alpha in /examples/local-demo in the local-demo-minor-and-patch group ([#65](https://github.com/Dynatrace/openfeature-provider-java/issues/65)) ([8bac444](https://github.com/Dynatrace/openfeature-provider-java/commit/8bac444f9eb596d0deedc6e24cf071c1ac8e1e1b))
* **deps:** bump the local-demo-minor-and-patch group in /examples/local-demo with 2 updates ([#52](https://github.com/Dynatrace/openfeature-provider-java/issues/52)) ([b39cd91](https://github.com/Dynatrace/openfeature-provider-java/commit/b39cd91f1c4adeb8f8d45514fe6fdb881860941e))
* fix ci dead-end if no releases ([#60](https://github.com/Dynatrace/openfeature-provider-java/issues/60)) ([4541985](https://github.com/Dynatrace/openfeature-provider-java/commit/4541985a0c3fb5cf2435cf3903076e71ee92d0a6))

## [0.6.0-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.5.0-alpha...v0.6.0-alpha) (2026-11-05)


### ⚠ BREAKING CHANGES

* update flagd-core to the latest major ([#46](https://github.com/Dynatrace/openfeature-provider-java/issues/46))

### ✨ New Features

* base provider state on CDN fetches only, not SSE connection state ([#44](https://github.com/Dynatrace/openfeature-provider-java/issues/44)) ([dd3b485](https://github.com/Dynatrace/openfeature-provider-java/commit/dd3b485e3a7d51ddeb1d7d2d6fd1f1d3d1effe1c))
* sse test case implementation (ref: AI-724) ([#36](https://github.com/Dynatrace/openfeature-provider-java/issues/36)) ([50bf529](https://github.com/Dynatrace/openfeature-provider-java/commit/50bf529b735df64104d32fc28815d75696baf5f7))
* update flagd-core to the latest major ([#46](https://github.com/Dynatrace/openfeature-provider-java/issues/46)) ([f99f37d](https://github.com/Dynatrace/openfeature-provider-java/commit/f99f37d25c4db5af4be123cff913c5a869b98b99))


### 🐛 Bug Fixes

* bound fetch duration and enforce single-flight CDN fetches ([#37](https://github.com/Dynatrace/openfeature-provider-java/issues/37)) ([ef0673d](https://github.com/Dynatrace/openfeature-provider-java/commit/ef0673dd7082ff4f887efc8245d2fcbdaaa12000))
* **deps:** bump jackson-databind to 2.22.4 (ref: ICP-11215) ([#48](https://github.com/Dynatrace/openfeature-provider-java/issues/48)) ([671da25](https://github.com/Dynatrace/openfeature-provider-java/commit/671da25273ddbb69e56c8f5df6afa9a323a89388))
* use a 150s read timeout for the SSE connection ([#45](https://github.com/Dynatrace/openfeature-provider-java/issues/45)) ([b5fc05d](https://github.com/Dynatrace/openfeature-provider-java/commit/b5fc05dc1b01c7519fa2064baaa2c4c8b5702e53))


### 🧹 Chore

* **deps:** bump com.fasterxml.jackson.core:jackson-databind from 2.22.1 to 2.22.3 ([#41](https://github.com/Dynatrace/openfeature-provider-java/issues/41)) ([1c2a1a6](https://github.com/Dynatrace/openfeature-provider-java/commit/1c2a1a6310d416133d93acd8374bbc3fc267ccb7))
* **deps:** bump local-demo provider pin to 0.5.0-alpha ([#32](https://github.com/Dynatrace/openfeature-provider-java/issues/32)) ([abf97a5](https://github.com/Dynatrace/openfeature-provider-java/commit/abf97a5e96165473ad3fb55d411dc769f7066aee))
* update the metrics url for LocalDemo.java NOISSUE ([#34](https://github.com/Dynatrace/openfeature-provider-java/issues/34)) ([b340003](https://github.com/Dynatrace/openfeature-provider-java/commit/b3400034deec7470b53b826a716fef382a2cf01c))


### 📚 Documentation

* align README with the standard provider format ([#35](https://github.com/Dynatrace/openfeature-provider-java/issues/35)) ([2c74f36](https://github.com/Dynatrace/openfeature-provider-java/commit/2c74f3686f8475f365a52142f21370b429cb717f))


### 🔄 Refactoring

* rename triggerSseRefetch to requestOutOfBandFetch ([#43](https://github.com/Dynatrace/openfeature-provider-java/issues/43)) ([29b5519](https://github.com/Dynatrace/openfeature-provider-java/commit/29b55197db73099cb0120f2a15f6ac494e505bdf))

## [0.5.0-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.4.4-alpha...v0.5.0-alpha) (2026-08-27)


### ⚠ BREAKING CHANGES

* rename metricsUrl to metricsOrigin, accept origin-only value ([#31](https://github.com/Dynatrace/openfeature-provider-java/issues/31))

### ✨ New Features

* rename metricsUrl to metricsOrigin, accept origin-only value ([#31](https://github.com/Dynatrace/openfeature-provider-java/issues/31)) ([e4e8179](https://github.com/Dynatrace/openfeature-provider-java/commit/e4e81797ae5d98454f59d652a06c05f4f36bf58a))
* **test:** introduce fm-provider-test-harness submodule (ICP-5904) - [#26](https://github.com/Dynatrace/openfeature-provider-java/issues/26) ([#30](https://github.com/Dynatrace/openfeature-provider-java/issues/30)) ([7a07774](https://github.com/Dynatrace/openfeature-provider-java/commit/7a077746373d46b47baf7aed2e7b0e297d1fef4b))


### 🐛 Bug Fixes

* validate configOrigin is a bare origin, not just path-free ([#27](https://github.com/Dynatrace/openfeature-provider-java/issues/27)) ([57dd4b8](https://github.com/Dynatrace/openfeature-provider-java/commit/57dd4b86969af663384a3056676ff17accdce223))


### 🧹 Chore

* **deps:** bump com.fasterxml.jackson.core:jackson-databind from 2.22.0 to 2.22.1 ([#25](https://github.com/Dynatrace/openfeature-provider-java/issues/25)) ([f4f332e](https://github.com/Dynatrace/openfeature-provider-java/commit/f4f332ea47f673869ef7d34e4d2f9e4dc9d27a0a))

## [0.4.4-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.4.3-alpha...v0.4.4-alpha) (2026-07-17)


### 🐛 Bug Fixes

* ICP-4502: Fix message body parsing to allow nested `.data` ([#23](https://github.com/Dynatrace/openfeature-provider-java/issues/23)) ([e316d03](https://github.com/Dynatrace/openfeature-provider-java/commit/e316d033dd484b0fce5cb534f2a90dd0d8eea3e9))

## [0.4.3-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.4.2-alpha...v0.4.3-alpha) (2026-07-13)


### ✨ New Features

* ICP-4502: Implement the remaining spec for SSE host parsing. ([#21](https://github.com/Dynatrace/openfeature-provider-java/issues/21)) ([9ed09a3](https://github.com/Dynatrace/openfeature-provider-java/commit/9ed09a3687a233660454133e6a6dd2a82e6719a4))

## [0.4.2-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.4.1-alpha...v0.4.2-alpha) (2026-07-13)


### ✨ New Features

* **sse:** SSE Support ([#11](https://github.com/Dynatrace/openfeature-provider-java/issues/11)) ([9f3c614](https://github.com/Dynatrace/openfeature-provider-java/commit/9f3c61442c75c76d7a3e77a8f2d6d8b2c3f9541b))


### 🧹 Chore

* **deps:** bump com.fasterxml.jackson.core:jackson-databind from 2.21.2 to 2.22.0 ([#20](https://github.com/Dynatrace/openfeature-provider-java/issues/20)) ([932a218](https://github.com/Dynatrace/openfeature-provider-java/commit/932a2187da40a59bc6b9557a136d1d0c6cb70482))

## [0.4.1-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.4.0-alpha...v0.4.1-alpha) (2026-06-01)


### ✨ New Features

* metric aggregation primitives and hook (1/2) ref: ICP-5377 ([#14](https://github.com/Dynatrace/openfeature-provider-java/issues/14)) ([e8a2952](https://github.com/Dynatrace/openfeature-provider-java/commit/e8a2952bcc2083623d6404597db27347527907b0))
* metric flusher and provider wiring (2/2) ref ICP-5378 ([#15](https://github.com/Dynatrace/openfeature-provider-java/issues/15)) ([3b4cde0](https://github.com/Dynatrace/openfeature-provider-java/commit/3b4cde031bbcf81a3dde7149f4132470bae6d038))

## [0.4.0-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.3.0-alpha...v0.4.0-alpha) (2026-05-26)


### ⚠ BREAKING CHANGES

* accept SDK key as first constructor argument ([#13](https://github.com/Dynatrace/openfeature-provider-java/issues/13))

### ✨ New Features

* accept SDK key as first constructor argument ([#13](https://github.com/Dynatrace/openfeature-provider-java/issues/13)) ([65f7e18](https://github.com/Dynatrace/openfeature-provider-java/commit/65f7e18a534d8e33ca04f340ad691ad195919165))

## [0.3.0-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.2.0-alpha...v0.3.0-alpha) (2026-05-20)


### ✨ New Features

* fixed-rate polling with in-flight retry cancellation ([#10](https://github.com/Dynatrace/openfeature-provider-java/issues/10)) ([8cd77e7](https://github.com/Dynatrace/openfeature-provider-java/commit/8cd77e7ce7c2c1f4b447feabbe10d91d79d0bd1d))

## [0.2.0-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.1.0-alpha...v0.2.0-alpha) (2026-05-13)


### ✨ New Features

* update SDK key format, ref: ICP-4977 ([#9](https://github.com/Dynatrace/openfeature-provider-java/issues/9)) ([e37fce5](https://github.com/Dynatrace/openfeature-provider-java/commit/e37fce5d9a77ab2b02b80fb1523525b90a902769))


### 🧹 Chore

* lint single-commit PR messages ([#7](https://github.com/Dynatrace/openfeature-provider-java/issues/7)) ([7b0e525](https://github.com/Dynatrace/openfeature-provider-java/commit/7b0e5258518362d931a01b1af6211647057c643f))

## [0.1.0-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.0.2-alpha...v0.1.0-alpha) (2026-05-12)


### ✨ New Features

* initial provider ([#2](https://github.com/Dynatrace/openfeature-provider-java/issues/2)) ([e3abf06](https://github.com/Dynatrace/openfeature-provider-java/commit/e3abf06cd3bfc22313f52447ff55aded9503e20b))
* retries, polling, state machine, ref: ICP: 3353 ([#4](https://github.com/Dynatrace/openfeature-provider-java/issues/4)) ([dbcce75](https://github.com/Dynatrace/openfeature-provider-java/commit/dbcce75f829cbb1cc144029ccd11a3bcef28e113))

## [0.0.2-alpha](https://github.com/Dynatrace/openfeature-provider-java/compare/v0.0.1-alpha...v0.0.2-alpha) (2026-04-16)


### 🧹 Chore

* signing and publishing ([d876687](https://github.com/Dynatrace/openfeature-provider-java/commit/d8766877d1d67aa0658209646958c98104f4f885))
