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
  - Available after `BannerCreated`.
  - Each valid call forwards a request to the SDK immediately, even while a previous request is pending. The plugin does not queue or merge requests. Load callbacks describe the banner and do not identify individual requests.
  - A loaded advertisement renders automatically when the banner is visible.
  - Subsequent sticky-banner refreshes are managed by the SDK.

- `void setVisible(boolean visible)`
  - Shows or hides the entire banner View without destroying the handle.
  - Does not modify or cover individual advertising elements.
  - Does not promise to suspend SDK network activity.

- `void destroy()`
  - Removes the View and releases SDK resources.
  - Is idempotent.
  - Suppresses new events for this handle.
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
  - Ad loading failed.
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
