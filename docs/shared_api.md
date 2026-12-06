## Shared API

The following types and operations are shared across ad formats. Signatures describe the plugin API, not the underlying SDK.

See [Java coding conventions](coding_conventions.md) for identifier types, optional values, and timestamps.

### Plugin options

Construct the plugin with `AdsPlugin(PluginOptions options)`. Start with `PluginOptions.builder()` and call the required `setContext(Context context)` with an Activity or an application context. The builder derives the application context for SDK initialization. When given an Activity, it also makes that host available for UI operations while resumed, without retaining it strongly after use. With an application context alone, the plugin can initialize and load fullscreen ads; UI operations require a current resumed Activity observed through the application lifecycle.

The builder accepts an optional `setEventScheduler(Scheduler scheduler)` and returns immutable options from `build()`. Omitting the setter selects the default event scheduler.

### SDK Initialization

- `void initialize(PrivacyOptions options)`
  - Applies privacy settings before initializing the SDK.
  - Completes asynchronously through one `SdkInitialized`. Each additional `onInitialized` callback emits `UnexpectedSdkCallback`. Initialization remains complete.
  - Keep one plugin instance for the application lifetime and reuse it across Activity recreation. Initialization state and event history belong to that instance.
  - The first call fixes the privacy settings for that instance. While initialization is pending or after it completes, an equal settings snapshot is a no-op. Different settings throw `IllegalStateException` synchronously and produce no event.
  - Automatic SDK initialization must be disabled when using this explicit initialization flow.

### Privacy Options

- `PrivacyOptions`
  - `ConsentStatus userConsent` — consent status supplied by the application.
    - `UNKNOWN` — consent has not been determined.
    - `GRANTED` — consent has been granted.
    - `DENIED` — consent has been denied or withdrawn.
  - `boolean ageRestricted` — enables SDK restrictions for child users.
  - `boolean locationTracking` — enables SDK location tracking, subject to user consent and required Android permissions.
- `ConsentStatus` is a plugin type.
  - `GRANTED` maps to `YandexAds.setUserConsent(true)`.
  - `DENIED` maps to `YandexAds.setUserConsent(false)`.
  - `UNKNOWN` must not be treated as granted; it maps to `false` while remaining distinguishable within the plugin.
- Privacy settings are applied before SDK initialization.
- The application determines the settings, obtains any required consent, and stores the user's choices.
- The plugin does not display consent dialogs or request Android permissions automatically.

### Ad Requests

- `AdRequest`
  - `String adUnitId` — required.
  - `Optional<AdTargeting> targeting` — optional.
- `AdTargeting`
  - `Optional<Integer> age` — optional.
  - `Optional<Gender> gender` — optional; `MALE` or `FEMALE`.
  - `Optional<String> contextQuery` — optional; the user's actual search query.
  - `Optional<List<String>> contextTags` — optional; keywords describing the current content.
  - `Optional<Location> location` — optional; requires appropriate consent and SDK configuration.
- For each empty targeting field, leave the corresponding SDK setting unset.
- The plugin validates values and converts them to SDK types.
- Providing a location in `AdTargeting.location` requires `PrivacyOptions.locationTracking == true`.
  - Otherwise, the plugin rejects the request with a plugin-side validation error.
  - Enabling location tracking does not require providing an explicit location in each request.

### Common Behavior

- SDK calls and Android View operations run on the Android main thread.
- The plugin manages Activity lifecycle integration internally.
  - Showing requires an active, resumed Activity.
  - If showing is currently impossible, report a show failure instead of deferring the ad until an unexpected moment.
- Every ad event identifies its originating handle.
- Errors preserve available SDK details and distinguish SDK failures from plugin errors.
- Impression data contains advertising and revenue information, not a user profile.
- Construct the plugin and call initialization, factories, and handle commands (`load`, `show`, `setVisible`, `destroy`) on the Android main thread. Calling one from another thread throws `IllegalStateException` synchronously. Applications can obtain event streams, subscribe, and dispose from any thread. The Rx scheduler controls event delivery.
- Passing null for a required reference throws `NullPointerException`. Building options with a missing required property throws `IllegalStateException`.
- Reject invalid non-null command arguments synchronously with `IllegalArgumentException` and invalid operation order with `IllegalStateException`. For example, a disallowed targeting location is an argument error, and showing before loading is a state error. A rejected command produces no operation event.
- Report a failure of an accepted operation as an Rx event. For example, showing a loaded fullscreen ad without a resumed Activity produces `AdShowFailed`.
- The plugin does not automatically retry failed requests or show loaded ads.
