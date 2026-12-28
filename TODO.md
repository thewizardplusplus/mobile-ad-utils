# Plugin development plan

Implement and verify each step in a small pull request. The first end-to-end milestone is a test interstitial that loads, appears, and closes on an Android emulator. Follow the [API specifications and coding conventions](docs/README.md).

## 1. Build the Android library

**Status:** Complete. Verified that a clean checkout resolves Yandex Mobile Ads and produces `library/build/outputs/aar/library-debug.aar` with the command below.

Add the Gradle Wrapper, the `:library` module, and a minimal manifest. Select compatible JDK, Android Gradle Plugin, and Yandex Mobile Ads SDK versions. Set `minSdk` and verify support for `Optional` and `Instant`.

**Verify:** From a clean checkout, `./gradlew :library:assembleDebug` resolves the SDK dependency and produces an AAR.

## 2. Publish the first event through the public API

**Status:** Complete. Robolectric verified that initialization publishes one `SdkInitialized` event and that a late subscriber receives the same event ID. Pull request CI runs the JVM and Robolectric tests.

Implement `PluginOptions`, `AdsPlugin`, and `initialize()` using AutoValue, RxJava, and a fake SDK adapter that controls when initialization completes. Define the plugin lifetime and the behavior of repeated initialization with different privacy options. Update the RxJava usage example to use the AutoValue accessors `eventId()` and `reward()`. Configure CI to run plain JVM and Robolectric tests on each pull request.

**Verify:** In Robolectric, supply the required context, initialize the plugin, and observe `SdkInitialized`. A late subscriber receives the same event ID.

## 3. Initialize the real SDK

**Status:** Complete. The emulator smoke test observed `SdkInitialized` after the real Yandex SDK callback.

Connect the Yandex SDK adapter, disable automatic initialization, and apply privacy settings before initializing the SDK. Add a manually triggered emulator smoke test.

**Verify:** From a test activity, initialize the plugin and observe `SdkInitialized` on `plugin.events()` after the real SDK callback.

## 4. Load an interstitial

**Status:** Complete. Robolectric verified successful loading, per-handle replay, and retry after failure. The emulator smoke test loaded a Yandex test interstitial and observed `AdLoaded` on its handle.

Implement `createInterstitial()`, `AdRequest`, and `load()`. Expose load events on the plugin stream and filter each handle's stream by its ID.

**Verify:** Use the fake adapter to exercise a successful load and a failed load followed by a successful retry. In the emulator smoke test, load a Yandex test interstitial and observe `AdLoaded` on its handle.

## 5. Show and dismiss an interstitial

**Status:** Complete. Robolectric verified show preconditions, failure without a resumed activity, and resource cleanup. The [emulator smoke test](https://github.com/thewizardplusplus/mobile-ad-utils/actions/runs/48277059511) observed `SdkInitialized`, `AdLoaded`, `AdShown`, and `AdDismissed` in order with the real Yandex SDK.

Implement `show()` using the resumed activity, handle show and dismissal callbacks, and implement `destroy()`.

**Verify:** On the emulator, run the full sequence from initialization through `AdLoaded`, `AdShown`, and `AdDismissed`. In Robolectric, verify that showing before loading throws `IllegalStateException` and that showing a loaded ad without a resumed activity emits `AdShowFailed`.

**[Fullscreen API](docs/fullscreen_ads_api.md) follow-up complete.** Robolectric tests exercise the Yandex adapter's listeners and request conversion. They verify repeated clicks, impressions with and without original ILRD JSON, replay, load and show error details, and full, partial, and omitted targeting. They also cover late callbacks after destruction.

## 6. Support rewarded ads

**Status:** Complete. Robolectric tests with a fake adapter verified dismissal without a reward, one confirmed reward per handle, and one diagnostic per duplicate callback, including concurrent confirmations. Replay preserved all event IDs and their order.

Reuse `FullscreenHandle` for `createRewarded()` and map the SDK reward callback to `RewardEarned`.

**Verify:** Use the fake adapter to exercise dismissal without a reward and a confirmed reward. Verify one `RewardEarned` per rewarded handle and one `UnexpectedSdkCallback` for each duplicate reward callback. Replay preserves all event IDs.

## 7. Create and place a sticky banner

**Status:** Complete. Robolectric tests verified hidden placement in selected and default containers, padding and inset handling, and replay of the calculated dimensions in `BannerCreated`. A Yandex adapter test checked the configured sticky view's size before loading an ad.

Implement `createBanner()`, resolve the container, and create the initially hidden banner view. Publish its calculated dimensions in `BannerCreated`.

**Verify:** In a test activity, create the banner in a selected container. Check that the view is attached and hidden and that the handle emits `BannerCreated` with the expected size.

## 8. Load, show, and remove a sticky banner

**Status:** Complete. Robolectric tests with a fake SDK verified loading after `BannerCreated`, delivery of `AdLoaded`, visibility changes, and removal of direct and wrapped banners without removing the host's original children. They also covered SDK refreshes, retries after failure, and suppression of callbacks after destruction.

Implement banner loading, visibility changes, and cleanup through `destroy()`.

**Verify:** After `BannerCreated`, call `load()` with a test request and observe `AdLoaded`. Call `setVisible(true)` and verify that the banner is visible. Destroy it and verify that the container still contains its original child views and that the plugin's views have been removed.

## 9. Serialize ad callbacks with handle lifecycle commands

**Status:** Complete. Robolectric tests with a fake SDK verified both orders of competing show outcomes and reward confirmation versus dismissal. They also verified suppression of racing load and banner events after destruction, resource cleanup, and replay.

Process fullscreen and banner callbacks on the Android main thread, including callbacks received on worker threads. Keep the event delivery scheduler independent of lifecycle transitions.

**Verify:** Race duplicate show notifications, competing terminal outcomes, and reward confirmation against dismissal. Race fullscreen load results and banner callbacks against destruction. Check event order, diagnostics, single release, and replay of earlier events.
