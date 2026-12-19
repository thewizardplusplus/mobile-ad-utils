## Fullscreen Ads API

For event payloads and subscriptions, see [RxJava event access](rxjava_event_access_api.md).

### Creation

- `FullscreenHandle createInterstitial()`
- `FullscreenHandle createRewarded()`
  - Return a handle immediately.
  - Require completed SDK initialization.
  - Do not load or show an advertisement.
  - Do not create an application-managed advertising View.
  - No separate creation event is required; SDK loader setup is handled internally when loading.

### Operations

A `FullscreenHandle` for either format exposes the following operations.

- `void load(AdRequest request)`
  - Starts asynchronous loading.
  - Allows one pending request per handle.
  - Reports completion through `AdLoaded` or `AdLoadFailed`.
  - Loading may be retried after failure.
  - Rejects calls while loading, while an ad is ready, or after a show attempt.
- `void show()`
  - Requires a successfully loaded advertisement.
  - Uses the current Activity internally.
  - Reports display through `AdShown` or failure through `AdShowFailed`.
  - Does not block until the advertisement closes.
  - Consumes the loaded advertisement; another show attempt requires a new handle.
- `void destroy()`
  - Releases retained resources and listeners.
  - Is idempotent.
  - Invalidates the handle and suppresses new events for this handle.
  - During loading, discards late results; does not promise cancellation of the underlying network request.
  - Is not allowed while a show attempt is active; wait for `AdDismissed` or `AdShowFailed`.
  - Does not provide a way to forcibly close displayed advertising.

### Shared Fullscreen Events

- `AdLoaded`
  - The advertisement is ready for a show attempt.
- `AdLoadFailed`
  - Loading failed; no advertisement is ready.
- `AdShown`
  - The advertising screen was displayed.
  - Does not indicate completion of a video.
- `AdShowFailed`
  - The show attempt failed.
  - The plugin releases the loaded advertisement.
- `AdDismissed`
  - The advertising screen closed.
  - Does not distinguish early closure from closure after full viewing.
  - The plugin releases the loaded advertisement.
- `AdClicked`
  - The SDK registered an ad click.
- `AdImpression`
  - The SDK registered an impression.
  - When impression data is available, the value exposes the original ILRD JSON. Otherwise, `data` is `Optional.empty()`.
  - Does not indicate completion of viewing.

### Reward

- `RewardEarned.Reward`
  - `int amount` — reward quantity.
  - `String type` — reward type or currency name.
- An immutable plugin value object.
- The plugin copies these values from the SDK's `Reward` object.
- For advertising, reward values are configured in the rewarded ad unit settings in the publisher interface.
- Receiving `RewardEarned` confirms reward eligibility; the application grants and persists the reward.

### Rewarded Events

- `RewardEarned`
  - The SDK confirmed reward eligibility.
  - The application grants the reward.
  - The plugin publishes this event at most once per handle. Each duplicate reward callback for a live handle emits `UnexpectedSdkCallback` with that handle’s ID.
  - Only `RewardEarned` confirms reward eligibility.

### Application Responsibility

- Interstitial:
  - Select an appropriate natural break for showing the ad.
- Rewarded:
  - Obtain the user's explicit choice to view advertising for a stated reward.
  - Grant that reward upon `RewardEarned`.
- Both:
  - Manage game pause, audio, and any application-owned waiting UI.
  - Continue the game after dismissal or failure only when the application itself is active.
  - Create a new handle for the next advertisement.

### Design Notes

- Each handle represents a single show attempt, making it easier to associate events and rewards with that attempt.
- The underlying SDK loader may be reused internally.
- Disallowing `destroy()` during an active show attempt is a wrapper design decision intended to prevent accidental loss of reward notifications.
