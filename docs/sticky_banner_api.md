## Sticky Banner API

For event payloads and subscriptions, see [RxJava event access](rxjava_event_access_api.md).

### Creation

- `BannerHandle createBanner(BannerOptions options)`
  - Returns a handle immediately.
  - Creates and configures the Android View asynchronously.
  - Reports completion and calculated dimensions through `BannerCreated`.
  - Requires completed SDK initialization.
  - Does not load an advertisement.
  - Creates the banner hidden by default.

- `BannerOptions`
  - Use `BannerOptions.builder()` with `setWidth(BannerWidth width)` and `setPlacement(BannerPlacement placement)` to supply the required settings.
  - `setContainer(ViewGroup container)` selects an optional host for this banner. The built options represent it as `Optional<ViewGroup>`. When omitted, the plugin uses the resumed Activity's content container (`android.R.id.content`).
  - Resolve the container during banner creation. If the current Activity or a usable container in its view hierarchy is unavailable, publish `BannerCreationFailed`.
  - Measure available width and apply placement within the selected container. Destroying the banner removes only the views added by the plugin.
  - `BannerWidth width`
    - `BannerWidth.available()` — available application width.
    - `BannerWidth.fraction(double ratio)` — fraction of available width; `0 < ratio <= 1`.
    - `BannerWidth.dp(int width)` — explicit positive width in dp.
  - `BannerPlacement placement`
    - Choose `TOP_LEFT`, `TOP_CENTER`, `TOP_RIGHT`, `BOTTOM_LEFT`, `BOTTOM_CENTER`, or `BOTTOM_RIGHT`. Left and right refer to physical edges in both layout directions.
  - Available width excludes container padding and applicable system insets, counting insets already applied by the host only once.

- `BannerSize`
  - `int widthDp`, `int heightDp`
  - `int widthPx`, `int heightPx`
  - Height is calculated by the SDK before ad loading.
  - Dimensions remain stable while the relevant window configuration and requested width remain unchanged.

### Operations

- `void load(AdRequest request)`
  - After `BannerCreated`, the handle accepts one manual request at a time. The SDK listener has no request ID, so the plugin rejects overlapping calls.
  - If the initial load fails, the application can call `load` again. The plugin never retries automatically. The application chooses the delay and maximum number of retries. Follow [Yandex’s retry guidance](https://ads.yandex.com/helpcenter/en/dev/android/adaptive-sticky-banner#features) and [do not retry `SYSTEM_ERROR`](https://doc-static.yandex.net/src/support/RSYA-RMP/mobile-ads/ru/sdk8/javadoc/-yandex-mobile-ads/com.yandex.mobile.ads.common/-ad-request-error/-code/index.html).
  - After the first success, the SDK manages all refreshes. Even a failed refresh leaves manual loading disabled. Create a new handle to change the ad unit or targeting.
  - Before successful creation, during a pending load, after the first success, or after destruction, a valid request throws `IllegalStateException` synchronously. The handle stays unchanged, makes no SDK call and publishes no event.
  - A loaded ad renders automatically when the banner is visible. A past success does not guarantee which ad is currently visible.

- `void setVisible(boolean visible)`
  - Shows or hides the entire banner after successful creation, including while loading. Before successful creation or after destruction, the call throws `IllegalStateException`.
  - Manual attempts and SDK refreshes preserve the visibility setting regardless of outcome.
  - Does not modify or cover individual advertising elements.
  - Does not promise to suspend SDK network activity.

- `void destroy()`
  - Cancels pending creation or removes the View and releases SDK resources.
  - Is idempotent.
  - Ignores late callbacks and suppresses new events. Previously published events remain replayable.
  - Invalidates the handle for further operations.

### Events

- `BannerCreated`
  - The banner is ready to accept a load request.
- `BannerCreationFailed`
  - Plugin-side creation failed.
- `AdLoaded`
  - An advertisement loaded successfully.
  - May occur repeatedly during the handle's lifetime.
- `AdLoadFailed`
  - A manual attempt or an SDK refresh failed.
  - Does not automatically hide or destroy the banner.
- `AdClicked`
  - The SDK registered an ad click.
- `AdImpression`
  - The SDK registered an impression.
  - When impression data is available, the value exposes the original ILRD JSON. Otherwise, `data` is `Optional.empty()`.

### Layout Responsibility

- The application reserves space using the reported dimensions.
- Visibility changes must be coordinated with the application's layout.
- For the initial implementation, changes to window configuration or requested width require destroying and recreating the banner.
