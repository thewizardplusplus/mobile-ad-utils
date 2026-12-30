package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.location.Location;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ApplicationProvider;
import com.github.thewizardplusplus.mobileadutils.events.AdClicked;
import com.github.thewizardplusplus.mobileadutils.events.AdDismissed;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression;
import com.github.thewizardplusplus.mobileadutils.events.AdLoadFailed;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.AdShowFailed;
import com.github.thewizardplusplus.mobileadutils.events.AdShown;
import com.github.thewizardplusplus.mobileadutils.events.BannerCreated;
import com.github.thewizardplusplus.mobileadutils.events.BannerCreationFailed;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned.Reward;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import com.github.thewizardplusplus.mobileadutils.events.UnexpectedSdkCallback;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.rewarded.RewardedAd;
import io.reactivex.rxjava3.processors.ReplayProcessor;
import io.reactivex.rxjava3.schedulers.Schedulers;
import io.reactivex.rxjava3.schedulers.TestScheduler;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.experimental.runners.Enclosed;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** Tests the public plugin API by contract. */
@RunWith(Enclosed.class)
public final class AdsPluginTest {
  private static final PrivacyOptions GRANTED = privacy(ConsentStatus.GRANTED);
  private static final PrivacyOptions DENIED = privacy(ConsentStatus.DENIED);

  private static PrivacyOptions privacy(ConsentStatus consent) {
    return PrivacyOptions.builder()
        .setUserConsent(consent)
        .setAgeRestricted(false)
        .setLocationTracking(false)
        .build();
  }

  private static PluginOptions.Builder options() {
    return PluginOptions.builder().setContext(ApplicationProvider.getApplicationContext());
  }

  private static void race(Runnable callback) throws Exception {
    race(callback, callback);
  }

  private static void race(Runnable callback, Runnable other) throws Exception {
    CyclicBarrier start = new CyclicBarrier(2);
    FutureTask<Void> worker =
        new FutureTask<>(
            () -> {
              start.await(5, TimeUnit.SECONDS);
              callback.run();
              return null;
            });
    new Thread(worker).start();
    start.await(5, TimeUnit.SECONDS);
    other.run();
    worker.get(5, TimeUnit.SECONDS);
    shadowOf(Looper.getMainLooper()).idle();
  }

  private static final class RecordingSdk implements SdkAdapter {
    private int bannerReleases;
    private final List<AdRequest> bannerRequests = new ArrayList<>();
    private final List<BannerCallback> bannerCallbacks = new ArrayList<>();

    @Override
    @NonNull
    public Banner createBanner(@NonNull Activity host, int widthDp) {
      float density = host.getResources().getDisplayMetrics().density;
      return Banner.create(
          new View(host),
          BannerSize.create(widthDp, 50, Math.round(widthDp * density), Math.round(50 * density)),
          (request, callback) -> {
            bannerRequests.add(request);
            bannerCallbacks.add(callback);
          },
          () -> bannerReleases++);
    }

    private record Call(Context context, PrivacyOptions settings, Runnable onInitialized) {}

    private final List<Call> calls = new ArrayList<>();

    @Override
    public void initialize(
        @NonNull Context context,
        @NonNull PrivacyOptions privacy,
        @NonNull Runnable onInitialized) {
      Objects.requireNonNull(context, "context");
      Objects.requireNonNull(privacy, "privacy");
      Objects.requireNonNull(onInitialized, "onInitialized");
      calls.add(new Call(context, privacy, onInitialized));
    }

    private static final class RecordingAd implements LoadedAd {
      private Activity host;
      private ShowCallback callback;
      private int releases;

      @Override
      public void show(@NonNull Activity activity, @NonNull ShowCallback listener) {
        host = Objects.requireNonNull(activity, "activity");
        callback = Objects.requireNonNull(listener, "listener");
      }

      @Override
      public void release() {
        assertSame(Looper.getMainLooper().getThread(), Thread.currentThread());
        releases++;
      }
    }

    private final List<LoadCallback> loads = new ArrayList<>();

    @Override
    @NonNull
    public FullscreenLoader createInterstitial(@NonNull Context context) {
      Objects.requireNonNull(context, "context");
      return (request, callback) -> {
        Objects.requireNonNull(request, "request");
        loads.add(Objects.requireNonNull(callback, "callback"));
      };
    }

    private final List<LoadCallback> rewardedLoads = new ArrayList<>();

    @Override
    @NonNull
    public FullscreenLoader createRewarded(@NonNull Context context) {
      Objects.requireNonNull(context, "context");
      return (request, callback) -> rewardedLoads.add(callback);
    }

    void completeInitialization() {
      calls.get(0).onInitialized().run();
    }
  }

  /** Sticky banner creation, loading and cleanup. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36, qualifiers = "w400dp-h800dp-xhdpi")
  public static class Banners {
    private final RecordingSdk sdk = new RecordingSdk();
    private final ResumedActivities activities = new ResumedActivities();
    private final AdsPlugin plugin =
        new AdsPlugin(
            options().setEventScheduler(Schedulers.trampoline()).build(), sdk, activities);

    private final AdRequest request = AdRequest.builder().setAdUnitId("demo-banner-yandex").build();

    private void initialize() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
    }

    @Test
    public void loadedBannerBecomesVisibleAndLeavesOriginalChildrenOnDestroy() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        FrameLayout container = new FrameLayout(host);
        View first = new View(host);
        View second = new View(host);
        container.addView(first);
        container.addView(second);
        BannerHandle handle = createBanner(host, container);
        TestSubscriber<AdEvent> events = handle.events().test();
        handle.load(request);
        assertEquals(List.of(request), sdk.bannerRequests);
        events.assertValueCount(1);
        sdk.bannerCallbacks.get(0).loaded();
        events.assertValueCount(2).assertValueAt(1, AdLoaded.class::isInstance);
        View view = container.getChildAt(2);
        assertEquals(View.GONE, view.getVisibility());
        handle.setVisible(true);
        assertEquals(View.VISIBLE, view.getVisibility());
        handle.destroy();
        assertEquals(2, container.getChildCount());
        assertSame(first, container.getChildAt(0));
        assertSame(second, container.getChildAt(1));
      }
    }

    @Test
    public void sdkRefreshesAndInteractionsPreserveEventIdentityOnReplay() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        final TestSubscriber<AdEvent> events = handle.events().test();
        handle.load(request);
        var listener = new YandexSdkAdapter.BannerListener(sdk.bannerCallbacks.get(0));
        listener.onAdLoaded();
        listener.onAdClicked();
        listener.onImpression(null);
        listener.onAdLoaded();
        String json = "{ \"revenue\": 0.0100 }";
        StringBuilder raw = new StringBuilder(json);
        listener.onImpression(raw::toString);
        raw.setLength(0);
        events
            .assertValueCount(6)
            .assertValueAt(1, AdLoaded.class::isInstance)
            .assertValueAt(2, AdClicked.class::isInstance)
            .assertValueAt(3, event -> !((AdImpression) event).data().isPresent())
            .assertValueAt(4, AdLoaded.class::isInstance)
            .assertValueAt(5, event -> ((AdImpression) event).data().get().rawData().equals(json));
        assertNotEquals(events.values().get(1).eventId(), events.values().get(4).eventId());
        handle.events().test().assertValueSequence(events.values());
        plugin.events().skip(1).test().assertValueSequence(events.values());
      }
    }

    @Test
    public void pendingLoadRejectsAnotherRequestWithoutReplacingTheFirst() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        AdRequest next = AdRequest.builder().setAdUnitId("second").build();
        handle.load(request);
        assertEquals(
            "Cannot load in state LOADING",
            assertThrows(IllegalStateException.class, () -> handle.load(next)).getMessage());
        assertEquals(List.of(request), sdk.bannerRequests);
        handle.events().test().assertValue(BannerCreated.class::isInstance);
        sdk.bannerCallbacks.get(0).loaded();
        handle.events().test().assertValueCount(2).assertValueAt(1, AdLoaded.class::isInstance);
      }
    }

    @Test
    public void successfulLoadRejectsFurtherManualRequests() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        handle.load(request);
        sdk.bannerCallbacks.get(0).loaded();
        assertEquals(
            "Cannot load in state ACTIVE",
            assertThrows(IllegalStateException.class, () -> handle.load(request)).getMessage());
        assertEquals(List.of(request), sdk.bannerRequests);
        handle.events().test().assertValueCount(2).assertValueAt(1, AdLoaded.class::isInstance);
      }
    }

    @Test
    public void failedRefreshKeepsManualLoadingDisabledAndAllowsLaterRefreshes() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        FrameLayout container = new FrameLayout(host);
        BannerHandle handle = createBanner(host, container);
        handle.load(request);
        handle.setVisible(true);
        var callback = sdk.bannerCallbacks.get(0);
        callback.loaded();
        assertEquals(View.VISIBLE, container.getChildAt(0).getVisibility());
        callback.failed(AdError.create(7, "offline", Optional.empty()));
        callback.failed(AdError.create(8, "timeout", Optional.empty()));
        assertEquals(View.VISIBLE, container.getChildAt(0).getVisibility());
        assertThrows(IllegalStateException.class, () -> handle.load(request));
        assertEquals(List.of(request), sdk.bannerRequests);
        handle.setVisible(false);
        callback.loaded();
        assertEquals(View.GONE, container.getChildAt(0).getVisibility());
        handle
            .events()
            .test()
            .assertValueCount(5)
            .assertValueAt(1, AdLoaded.class::isInstance)
            .assertValueAt(2, AdLoadFailed.class::isInstance)
            .assertValueAt(3, AdLoadFailed.class::isInstance)
            .assertValueAt(4, AdLoaded.class::isInstance);
      }
    }

    @Test
    public void loadFailureKeepsBannerVisibleAndAllowsRetry() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        FrameLayout container = new FrameLayout(host);
        BannerHandle handle = createBanner(host, container);
        handle.setVisible(true);
        handle.load(request);
        new YandexSdkAdapter.BannerListener(sdk.bannerCallbacks.get(0))
            .onAdFailedToLoad(new AdRequestError(7, "offline", "test"));
        assertEquals(View.VISIBLE, container.getChildAt(0).getVisibility());
        assertEquals(List.of(request), sdk.bannerRequests);
        handle.load(request);
        sdk.bannerCallbacks.get(1).loaded();
        assertEquals(View.VISIBLE, container.getChildAt(0).getVisibility());
        AdError expected = AdError.create(7, "offline", Optional.of("test"));
        handle
            .events()
            .test()
            .assertValueCount(3)
            .assertValueAt(1, event -> ((AdLoadFailed) event).error().equals(expected))
            .assertValueAt(2, AdLoaded.class::isInstance);
      }
    }

    @Test
    public void failureSubscriberCanRetryBeforeLateCallbacksFromTheFirstAttempt() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        final var events =
            handle
                .events()
                .doOnNext(
                    event -> {
                      if (event instanceof AdLoadFailed) {
                        handle.load(request);
                      }
                    })
                .test();
        handle.load(request);
        var first = sdk.bannerCallbacks.get(0);
        var error = AdError.create(7, "offline", Optional.empty());
        first.failed(error);
        assertEquals(List.of(request, request), sdk.bannerRequests);
        first.loaded();
        first.failed(error);
        sdk.bannerCallbacks.get(1).loaded();
        var history =
            events
                .assertValueCount(5)
                .assertNoErrors()
                .assertValueAt(1, AdLoadFailed.class::isInstance)
                .assertValueAt(4, AdLoaded.class::isInstance)
                .values();
        assertEquals(
            assertDiagnostic(history.get(2), handle, "onAdLoaded"),
            assertDiagnostic(history.get(3), handle, "onAdFailedToLoad"));
      }
    }

    @Test
    public void lateResultsKeepTheirFailedAttemptIdentityAcrossRetriesAndReplay() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        final var events = handle.events().test();
        var error = AdError.create(7, "offline", Optional.empty());
        handle.load(request);
        var first = sdk.bannerCallbacks.get(0);
        first.failed(error);
        first.loaded();
        first.failed(error);
        first.clicked();
        first.impression(Optional.empty());
        handle.load(request);
        var retry = sdk.bannerCallbacks.get(1);
        first.loaded();
        first.failed(error);
        retry.failed(error);
        retry.loaded();

        var history =
            events
                .assertValueCount(8)
                .assertNoErrors()
                .assertValueAt(1, AdLoadFailed.class::isInstance)
                .assertValueAt(6, AdLoadFailed.class::isInstance)
                .values();
        var firstId = assertDiagnostic(history.get(2), handle, "onAdLoaded");
        assertEquals(firstId, assertDiagnostic(history.get(3), handle, "onAdFailedToLoad"));
        assertEquals(firstId, assertDiagnostic(history.get(4), handle, "onAdLoaded"));
        assertEquals(firstId, assertDiagnostic(history.get(5), handle, "onAdFailedToLoad"));
        assertNotEquals(firstId, assertDiagnostic(history.get(7), handle, "onAdLoaded"));
        assertEquals(history.size(), history.stream().map(AdEvent::eventId).distinct().count());
        handle.events().test().assertValueSequence(history);
        plugin.events().skip(1).test().assertValueSequence(history);
      }
    }

    @NonNull
    private static UUID assertDiagnostic(
        @NonNull AdEvent event, @NonNull BannerHandle handle, @NonNull String name) {
      var diagnostic = (UnexpectedSdkCallback) event;
      assertEquals(Optional.of(handle.id()), diagnostic.adInstanceId());
      assertEquals(name, diagnostic.callbackName());
      return diagnostic.operationId().get();
    }

    @Test
    public void destroySuppressesQueuedDiagnosticsFromFailedAttempt() throws Exception {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        handle.load(request);
        var callback = sdk.bannerCallbacks.get(0);
        var error = AdError.create(7, "offline", Optional.empty());
        callback.failed(error);
        race(
            () -> {
              callback.loaded();
              callback.failed(error);
            },
            handle::destroy);
        handle.events().test().assertValueCount(2).assertValueAt(1, AdLoadFailed.class::isInstance);
      }
    }

    @Test
    public void destroySuppressesRacingBannerCallbacksAndPreservesLiveHistory() throws Exception {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        var container = new FrameLayout(host);
        BannerHandle handle = createBanner(host, container);
        var events = handle.events().test();
        handle.load(request);
        var callback = sdk.bannerCallbacks.get(0);
        Runnable refresh =
            () -> {
              callback.loaded();
              callback.clicked();
              callback.impression(Optional.empty());
            };
        race(refresh);
        events
            .assertValueCount(7)
            .assertValueAt(1, AdLoaded.class::isInstance)
            .assertValueAt(2, AdClicked.class::isInstance)
            .assertValueAt(3, AdImpression.class::isInstance)
            .assertValueAt(4, AdLoaded.class::isInstance)
            .assertValueAt(5, AdClicked.class::isInstance)
            .assertValueAt(6, AdImpression.class::isInstance);
        race(
            () -> {
              refresh.run();
              callback.failed(AdError.create(7, "offline", Optional.empty()));
            },
            handle::destroy);
        handle.destroy();
        assertEquals(1, sdk.bannerReleases);
        assertEquals(0, container.getChildCount());
        events.assertValueCount(7).assertNotComplete().assertNoErrors();
        handle.events().test().assertValueSequence(events.values());
      }
    }

    @Test
    public void destroySuppressesLateSdkEvents() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        handle.load(request);
        final var callback = sdk.bannerCallbacks.get(0);
        handle.destroy();
        handle.destroy();
        assertEquals(1, sdk.bannerReleases);
        callback.loaded();
        callback.failed(AdError.create(7, "offline", Optional.empty()));
        callback.clicked();
        callback.impression(Optional.empty());
        assertThrows(IllegalStateException.class, () -> handle.load(request));
        assertThrows(IllegalStateException.class, () -> handle.setVisible(true));
        handle.events().test().assertValue(BannerCreated.class::isInstance).assertNotComplete();
        plugin.events().test().assertValueCount(2);
      }
    }

    @Test
    public void missingBannerOptionsFailBeforeReportingMissingActivity() {
      ReplayProcessor<AdEvent> source = ReplayProcessor.create();
      BannerHandle handle = new BannerHandle(source, Schedulers.trampoline(), false);
      assertEquals(
          "options",
          assertThrows(NullPointerException.class, () -> handle.create(null, Optional.empty(), sdk))
              .getMessage());
      source.test().assertNoValues();
    }

    @Test
    public void bannerRejectsNullImpressionBeforePublishing() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        handle.load(request);
        var callback = sdk.bannerCallbacks.get(0);
        assertEquals(
            "data",
            assertThrows(NullPointerException.class, () -> callback.impression(null)).getMessage());
        handle.events().test().assertValue(BannerCreated.class::isInstance);
      }
    }

    @Test
    public void bannerRejectsNullRequest() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        assertThrows(NullPointerException.class, () -> handle.load(null));
        assertEquals(0, sdk.bannerRequests.size());
      }
    }

    @Test
    public void bannerCommandsRejectWorkerThread() throws Exception {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        Preconditions.runOnWorker(
            () -> {
              assertThrows(IllegalStateException.class, () -> handle.load(request));
              assertThrows(IllegalStateException.class, () -> handle.setVisible(true));
              assertThrows(IllegalStateException.class, handle::destroy);
            });
        assertEquals(0, sdk.bannerRequests.size());
        assertEquals(0, sdk.bannerReleases);
      }
    }

    @Test
    public void pendingBannerRejectsLoadAndVisibilityChanges() {
      initialize();
      BannerHandle handle = plugin.createBanner(settings().build());
      assertEquals(
          "Cannot load in state CREATING",
          assertThrows(IllegalStateException.class, () -> handle.load(request)).getMessage());
      assertEquals(
          "Cannot setVisible in state CREATING",
          assertThrows(IllegalStateException.class, () -> handle.setVisible(true)).getMessage());
      assertEquals(0, sdk.bannerRequests.size());
      handle.events().test().assertNoValues();
    }

    @Test
    public void failedCreationRejectsCommandsAndPreservesFailureAfterDestroy() {
      initialize();
      BannerHandle handle = plugin.createBanner(settings().build());
      shadowOf(Looper.getMainLooper()).idle();
      final var events = handle.events().test().assertValue(BannerCreationFailed.class::isInstance);
      assertEquals(
          "Cannot load in state CREATION_FAILED",
          assertThrows(IllegalStateException.class, () -> handle.load(request)).getMessage());
      assertEquals(
          "Cannot setVisible in state CREATION_FAILED",
          assertThrows(IllegalStateException.class, () -> handle.setVisible(true)).getMessage());
      handle.destroy();
      handle.destroy();
      assertEquals(0, sdk.bannerRequests.size());
      assertEquals(0, sdk.bannerReleases);
      handle.events().test().assertValueSequence(events.values()).assertValueCount(1);
    }

    @Test
    public void destroyedBannerRejectsLoad() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        handle.destroy();
        assertEquals(
            "Cannot load in state DESTROYED",
            assertThrows(IllegalStateException.class, () -> handle.load(request)).getMessage());
        handle.events().test().assertValue(BannerCreated.class::isInstance);
        assertEquals(0, sdk.bannerRequests.size());
      }
    }

    @Test
    public void disabledLocationTrackingRejectsTargetedBannerRequest() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        AdTargeting targeting = AdTargeting.builder().setLocation(new Location("gps")).build();
        AdRequest targeted =
            AdRequest.builder().setAdUnitId("test").setTargeting(targeting).build();
        assertThrows(IllegalArgumentException.class, () -> handle.load(targeted));
        assertEquals(0, sdk.bannerRequests.size());
        handle.events().test().assertValue(BannerCreated.class::isInstance);
      }
    }

    private BannerHandle createBanner(Activity host, ViewGroup container) {
      host.setContentView(container);
      shadowOf(Looper.getMainLooper()).idle();
      activities.onActivityResumed(host);
      initialize();
      BannerHandle handle = plugin.createBanner(settings().setContainer(container).build());
      shadowOf(Looper.getMainLooper()).idle();
      handle.events().test().assertValue(BannerCreated.class::isInstance);
      return handle;
    }

    @Test
    public void visibilityChangesIncludeThePlacementWrapper() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        LinearLayout container = new LinearLayout(host);
        BannerHandle handle = createBanner(host, container);
        FrameLayout wrapper = (FrameLayout) container.getChildAt(0);
        View view = wrapper.getChildAt(0);
        handle.setVisible(true);
        assertEquals(View.VISIBLE, wrapper.getVisibility());
        assertEquals(View.VISIBLE, view.getVisibility());
        handle.setVisible(false);
        assertEquals(View.GONE, wrapper.getVisibility());
        assertEquals(View.GONE, view.getVisibility());
      }
    }

    @Test
    public void destroyRemovesOnlyTheWrapperAndReleasesOnce() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        LinearLayout container = new LinearLayout(host);
        View original = new View(host);
        container.addView(original);
        BannerHandle handle = createBanner(host, container);
        assertEquals(2, container.getChildCount());
        handle.destroy();
        handle.destroy();
        assertEquals(1, container.getChildCount());
        assertSame(original, container.getChildAt(0));
        assertEquals(1, sdk.bannerReleases);
        handle.events().test().assertValue(BannerCreated.class::isInstance);
      }
    }

    @Test
    public void destroyBeforeCreationPreventsAttachmentAndPublication() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        FrameLayout container = new FrameLayout(host);
        host.setContentView(container);
        shadowOf(Looper.getMainLooper()).idle();
        activities.onActivityResumed(host);
        initialize();
        BannerHandle handle = plugin.createBanner(settings().setContainer(container).build());
        handle.destroy();
        handle.destroy();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0, sdk.bannerReleases);
        assertEquals(0, container.getChildCount());
        handle.events().test().assertNoValues();
      }
    }

    @Test
    public void destroyedBannerRejectsVisibilityChanges() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        BannerHandle handle = createBanner(host, new FrameLayout(host));
        handle.destroy();
        assertEquals(
            "Cannot setVisible in state DESTROYED",
            assertThrows(IllegalStateException.class, () -> handle.setVisible(true)).getMessage());
        handle.events().test().assertValue(BannerCreated.class::isInstance);
        assertEquals(0, sdk.bannerRequests.size());
      }
    }

    private BannerOptions.Builder settings() {
      return BannerOptions.builder()
          .setWidth(BannerWidth.available())
          .setPlacement(BannerPlacement.BOTTOM_RIGHT);
    }

    @Test
    public void pendingInitializationRejectsCreation() {
      plugin.initialize(GRANTED);
      assertThrows(IllegalStateException.class, () -> plugin.createBanner(settings().build()));
      plugin.events().test().assertNoValues();
    }

    @Test
    public void paddedContentOnlyNeedsUncoveredSystemInsets() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        FrameLayout container =
            new FrameLayout(host) {
              @Override
              @NonNull
              public WindowInsets getRootWindowInsets() {
                return Objects.requireNonNull(
                    new WindowInsetsCompat.Builder()
                        .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(24, 40, 30, 48))
                        .build()
                        .toWindowInsets(),
                    "insets");
              }
            };
        FrameLayout decor = (FrameLayout) host.getWindow().getDecorView();
        FrameLayout.LayoutParams layout =
            new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        layout.setMargins(8, 6, 4, 10);
        container.setPadding(16, 6, 6, 40);
        decor.addView(container, layout);
        shadowOf(Looper.getMainLooper()).idle();
        activities.onActivityResumed(host);
        initialize();

        BannerHandle banner = plugin.createBanner(settings().setContainer(container).build());
        shadowOf(Looper.getMainLooper()).idle();

        // Of the 800 px window, 24 px on the left and 30 px on the right are reserved.
        banner
            .events()
            .test()
            .assertValue(event -> ((BannerCreated) event).size().widthPx() == 746);
        FrameLayout.LayoutParams params =
            (FrameLayout.LayoutParams) container.getChildAt(0).getLayoutParams();
        assertEquals(0, params.leftMargin);
        assertEquals(28, params.topMargin);
        assertEquals(20, params.rightMargin);
        assertEquals(0, params.bottomMargin);
      }
    }

    @Test
    public void selectedContainerGetsHiddenBannerWithFractionalWidth() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        FrameLayout container = new FrameLayout(host);
        container.setPadding(20, 0, 40, 0);
        View original = new View(host);
        container.addView(original);
        host.setContentView(container);
        shadowOf(Looper.getMainLooper()).idle();
        activities.onActivityResumed(host);
        initialize();
        BannerHandle banner =
            plugin.createBanner(
                settings().setWidth(BannerWidth.fraction(0.5)).setContainer(container).build());
        TestSubscriber<AdEvent> events = banner.events().test();
        events.assertNoValues();
        assertEquals(1, container.getChildCount());
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(2, container.getChildCount());
        assertSame(original, container.getChildAt(0));
        View view = container.getChildAt(1);
        assertEquals(View.GONE, view.getVisibility());
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        assertEquals(BannerPlacement.BOTTOM_RIGHT.gravity, params.gravity);
        assertEquals(370, params.width);
        assertEquals(100, params.height);
        events.assertValueCount(1);
        BannerCreated created = (BannerCreated) events.values().get(0);
        assertEquals(BannerSize.create(185, 50, 370, 100), created.size());
        assertEquals(Optional.of(banner.id()), created.adInstanceId());
        plugin.events().ofType(BannerCreated.class).test().assertValue(created);
        banner.events(Schedulers.trampoline()).test().assertValue(created);
      }
    }

    @Test
    public void availableWidthUsesPaddedLinearLayoutContent() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        LinearLayout container = new LinearLayout(host);
        container.setPadding(20, 0, 40, 0);
        host.setContentView(container);
        shadowOf(Looper.getMainLooper()).idle();
        activities.onActivityResumed(host);
        initialize();
        BannerHandle banner =
            plugin.createBanner(
                settings()
                    .setContainer(container)
                    .setPlacement(BannerPlacement.TOP_CENTER)
                    .build());
        shadowOf(Looper.getMainLooper()).idle();
        banner
            .events()
            .test()
            .assertValue(event -> ((BannerCreated) event).size().widthDp() == 370);
        FrameLayout frame = (FrameLayout) container.getChildAt(0);
        assertEquals(View.GONE, frame.getVisibility());
        FrameLayout.LayoutParams params =
            (FrameLayout.LayoutParams) frame.getChildAt(0).getLayoutParams();
        assertEquals(Gravity.TOP | Gravity.CENTER_HORIZONTAL, params.gravity);
      }
    }

    @Test
    public void omittedContainerUsesActivityContent() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        activities.onActivityResumed(host);
        initialize();
        FrameLayout content = host.findViewById(android.R.id.content);
        int before = content.getChildCount();
        BannerHandle banner = plugin.createBanner(settings().setWidth(BannerWidth.dp(320)).build());
        shadowOf(Looper.getMainLooper()).idle();
        banner
            .events()
            .test()
            .assertValue(event -> ((BannerCreated) event).size().widthDp() == 320);
        assertEquals(before + 1, content.getChildCount());
        assertEquals(View.GONE, content.getChildAt(before).getVisibility());
      }
    }

    @Test
    public void pausedBeforeCreationReportsFailureOnlyToOriginatingHandle() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        activities.onActivityResumed(controller.get());
        initialize();
        BannerHandle first = plugin.createBanner(settings().build());
        final BannerHandle second = plugin.createBanner(settings().build());
        activities.onActivityPaused(controller.get());
        shadowOf(Looper.getMainLooper()).idle();
        first
            .events()
            .test()
            .assertValue(
                event ->
                    ((BannerCreationFailed) event).error()
                        == BannerCreationError.NO_RESUMED_ACTIVITY);
        second
            .events()
            .test()
            .assertValue(event -> event.adInstanceId().equals(Optional.of(second.id())));
      }
    }

    @Test
    public void oversizedWidthReportsUnusableContainerWithoutAddingViews() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        Activity host = controller.get();
        activities.onActivityResumed(host);
        initialize();
        FrameLayout content = host.findViewById(android.R.id.content);
        final int before = content.getChildCount();
        BannerHandle banner = plugin.createBanner(settings().setWidth(BannerWidth.dp(401)).build());
        shadowOf(Looper.getMainLooper()).idle();
        banner
            .events()
            .test()
            .assertValue(
                event ->
                    ((BannerCreationFailed) event).error()
                        == BannerCreationError.UNUSABLE_CONTAINER);
        assertEquals(before, content.getChildCount());
      }
    }

    @Test
    public void detachedContainerFailsWithoutAttachingViews() {
      try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
        activities.onActivityResumed(controller.get());
        initialize();
        FrameLayout detached = new FrameLayout(controller.get());
        BannerHandle banner = plugin.createBanner(settings().setContainer(detached).build());
        shadowOf(Looper.getMainLooper()).idle();
        banner
            .events()
            .test()
            .assertValue(
                event ->
                    ((BannerCreationFailed) event).error()
                        == BannerCreationError.UNUSABLE_CONTAINER);
        assertEquals(0, detached.getChildCount());
      }
    }
  }

  /** Initialization arguments and repeat calls. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36)
  public static class Initialization {
    private final RecordingSdk sdk = new RecordingSdk();
    private final AdsPlugin plugin = new AdsPlugin(options().build(), sdk, new ResumedActivities());

    @Test
    public void firstInitializeCallsSdkOnceWithApplicationContextAndPrivacySettings() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        Activity activity = host.get();
        PluginOptions options = PluginOptions.builder().setContext(activity).build();
        AdsPlugin activityPlugin = new AdsPlugin(options, sdk, new ResumedActivities());

        activityPlugin.initialize(DENIED);

        assertEquals(1, sdk.calls.size());
        RecordingSdk.Call call = sdk.calls.get(0);
        assertSame(activity.getApplicationContext(), call.context());
        assertEquals(DENIED, call.settings());
      }
    }

    @Test
    public void equalSettingsWhilePendingDoNotRestartSdk() {
      plugin.initialize(GRANTED);
      plugin.initialize(privacy(ConsentStatus.GRANTED));
      assertEquals(1, sdk.calls.size());
    }

    @Test
    public void equalSettingsAfterCompletionDoNotRestartSdk() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      plugin.initialize(privacy(ConsentStatus.GRANTED));
      assertEquals(1, sdk.calls.size());
    }

    @Test
    public void changedSettingsWhilePendingAreRejected() {
      plugin.initialize(GRANTED);
      assertThrows(IllegalStateException.class, () -> plugin.initialize(DENIED));
    }

    @Test
    public void changedSettingsAfterCompletionAreRejected() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      assertThrows(IllegalStateException.class, () -> plugin.initialize(DENIED));
    }
  }

  /** Interstitial loading and handle-scoped replay. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36)
  public static class InterstitialLoading {
    private final RecordingSdk sdk = new RecordingSdk();
    private final AdsPlugin plugin =
        new AdsPlugin(
            options().setEventScheduler(Schedulers.trampoline()).build(),
            sdk,
            new ResumedActivities());
    private final AdRequest request = AdRequest.builder().setAdUnitId("test").build();

    @Test
    public void pendingInitializationRejectsCreation() {
      plugin.initialize(GRANTED);
      assertThrows(IllegalStateException.class, plugin::createInterstitial);
    }

    @Test
    public void successfulLoadIsReplayedOnlyForItsHandle() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createInterstitial();
      final FullscreenHandle other = plugin.createInterstitial();
      handle.load(request);
      sdk.loads.get(0).loaded(new RecordingSdk.RecordingAd());
      AdEvent loaded =
          handle.events().test().assertValue(AdLoaded.class::isInstance).values().get(0);
      plugin.events().test().assertValueAt(1, loaded);
      other.events().test().assertNoValues();
    }

    @Test
    public void callbackWithNullAdLeavesLoadPending() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createInterstitial();
      handle.load(request);
      SdkAdapter.LoadCallback callback = sdk.loads.get(0);
      assertEquals(
          "loaded",
          assertThrows(NullPointerException.class, () -> callback.loaded(null)).getMessage());
      callback.loaded(new RecordingSdk.RecordingAd());
      handle.events().test().assertValue(AdLoaded.class::isInstance);
    }

    @Test
    public void nullRewardedAdIsRejectedBeforeCompletingLoad() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createRewarded();
      handle.load(request);
      var listener = new YandexSdkAdapter.LoadListener(sdk.rewardedLoads.get(0));
      assertEquals(
          "loaded",
          assertThrows(NullPointerException.class, () -> listener.onAdLoaded((RewardedAd) null))
              .getMessage());
      handle.events().test().assertNoValues();
      listener.onAdFailedToLoad(new AdRequestError(3, "no fill"));
      handle.events().test().assertValue(AdLoadFailed.class::isInstance);
    }

    @Test
    public void loadErrorWithoutSdkUnitIdDoesNotInventOne() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createInterstitial();
      handle.load(request);
      new YandexSdkAdapter.LoadListener(sdk.loads.get(0))
          .onAdFailedToLoad(new AdRequestError(3, "no fill"));
      AdError expected = AdError.create(3, "no fill", Optional.empty());
      handle
          .events()
          .ofType(AdLoadFailed.class)
          .test()
          .assertValue(event -> event.error().equals(expected));
    }

    @Test
    public void lateSuccessFromFailedAttemptDoesNotCompleteRetry() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createInterstitial();
      handle.load(request);
      SdkAdapter.LoadCallback first = sdk.loads.get(0);
      first.failed(AdError.create(7, "offline", Optional.of("test")));
      handle.load(request);
      first.loaded(new RecordingSdk.RecordingAd());
      sdk.loads.get(1).loaded(new RecordingSdk.RecordingAd());

      handle
          .events()
          .test()
          .assertValueCount(3)
          .assertValueAt(0, AdLoadFailed.class::isInstance)
          .assertValueAt(
              1, event -> ((UnexpectedSdkCallback) event).callbackName().equals("onAdLoaded"))
          .assertValueAt(2, AdLoaded.class::isInstance);
    }

    @Test
    public void duplicateSuccessAndFailureKeepTheLoadedAdReady() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createInterstitial();
      handle.load(request);
      var callback = sdk.loads.get(0);
      var original = new RecordingSdk.RecordingAd();
      callback.loaded(original);
      callback.loaded(new RecordingSdk.RecordingAd());
      callback.failed(AdError.create(7, "offline", Optional.empty()));
      var history =
          handle
              .events()
              .test()
              .assertValueCount(3)
              .assertValueAt(0, AdLoaded.class::isInstance)
              .values();
      var second = (UnexpectedSdkCallback) history.get(1);
      var third = (UnexpectedSdkCallback) history.get(2);
      assertEquals("onAdLoaded", second.callbackName());
      assertEquals("onAdFailedToLoad", third.callbackName());
      assertEquals(second.operationId().get(), third.operationId().get());
      assertNotEquals(second.eventId(), third.eventId());
      assertThrows(IllegalStateException.class, () -> handle.load(request));
      handle.destroy();
      assertEquals(1, original.releases);
    }

    @Test
    public void racingLoadCallbacksPublishTheWinnerBeforeTheDiagnostic() throws Exception {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createRewarded();
      handle.load(request);
      var callback = sdk.rewardedLoads.get(0);
      var error = AdError.create(7, "offline", Optional.empty());
      var events = handle.events().test();
      race(() -> callback.loaded(new RecordingSdk.RecordingAd()), () -> callback.failed(error));
      var history = events.assertValueCount(2).assertNoErrors().assertNotComplete().values();
      var diagnostic = (UnexpectedSdkCallback) history.get(1);
      if (history.get(0) instanceof AdLoaded) {
        assertEquals("onAdFailedToLoad", diagnostic.callbackName());
        assertThrows(IllegalStateException.class, () -> handle.load(request));
      } else {
        assertEquals(error, ((AdLoadFailed) history.get(0)).error());
        assertEquals("onAdLoaded", diagnostic.callbackName());
        handle.load(request);
        assertEquals(2, sdk.rewardedLoads.size());
      }
    }

    @Test
    public void failedLoadCanBeRetriedSuccessfully() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle handle = plugin.createInterstitial();
      handle.load(request);
      new YandexSdkAdapter.LoadListener(sdk.loads.get(0))
          .onAdFailedToLoad(new AdRequestError(7, "offline", "test"));
      handle.load(request);
      sdk.loads.get(1).loaded(new RecordingSdk.RecordingAd());
      AdError error = AdError.create(7, "offline", Optional.of("test"));
      handle
          .events()
          .test()
          .assertValueCount(2)
          .assertValueAt(0, event -> ((AdLoadFailed) event).error().equals(error))
          .assertValueAt(1, AdLoaded.class::isInstance);
    }
  }

  /** Selection among resumed hosts. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36)
  public static class HostSelection {
    @Test
    public void finishingPreferredHostFallsBackToLatestResumedHost() {
      ResumedActivities activities = new ResumedActivities();
      try (ActivityController<Activity> first = Robolectric.buildActivity(Activity.class).setup();
          ActivityController<Activity> second = Robolectric.buildActivity(Activity.class).setup()) {
        activities.onActivityResumed(first.get());
        activities.onActivityResumed(second.get());
        Optional<Activity> preferred = Optional.of(first.get());
        assertEquals(preferred, activities.current(preferred));
        first.get().finish();
        assertEquals(Optional.of(second.get()), activities.current(preferred));
      }
    }
  }

  /** Reward eligibility and replay across single-use handles. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36)
  public static class RewardedPresentation {
    private final RecordingSdk sdk = new RecordingSdk();
    private final ResumedActivities activities = new ResumedActivities();
    private final AdsPlugin plugin =
        new AdsPlugin(
            options().setEventScheduler(Schedulers.trampoline()).build(), sdk, activities);
    private final Reward coins = Reward.create(10, "coins");

    private FullscreenHandle show(RecordingSdk.RecordingAd ad) {
      FullscreenHandle handle = plugin.createRewarded();
      handle.load(AdRequest.builder().setAdUnitId("rewarded").build());
      sdk.rewardedLoads.get(sdk.rewardedLoads.size() - 1).loaded(ad);
      handle.show();
      ad.callback.shown();
      return handle;
    }

    private void initialize(Activity host) {
      activities.onActivityResumed(host);
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
    }

    @Test
    public void creationWhileInitializationIsPendingThrows() {
      plugin.initialize(GRANTED);
      assertThrows(IllegalStateException.class, plugin::createRewarded);
    }

    @Test
    public void dismissalWithoutConfirmationReleasesAdWithoutReward() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        initialize(host.get());
        var ad = new RecordingSdk.RecordingAd();
        FullscreenHandle handle = show(ad);
        ad.callback.dismissed();

        handle
            .events()
            .test()
            .assertValueCount(3)
            .assertValueAt(0, AdLoaded.class::isInstance)
            .assertValueAt(1, AdShown.class::isInstance)
            .assertValueAt(2, AdDismissed.class::isInstance);
        assertEquals(1, ad.releases);
      }
    }

    @Test
    public void sdkConfirmationCopiesRewardForEachHandle() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        initialize(host.get());
        var rewards = plugin.events().ofType(RewardEarned.class).test();
        for (int i = 0; i < 2; i++) {
          var ad = new RecordingSdk.RecordingAd();
          FullscreenHandle handle = show(ad);
          new YandexSdkAdapter.ShowListener(ad.callback)
              .onRewarded(
                  new com.yandex.mobile.ads.rewarded.Reward() {
                    @Override
                    public int getAmount() {
                      return 10;
                    }

                    @Override
                    @NonNull
                    public String getType() {
                      return "coins";
                    }
                  });
          ad.callback.dismissed();
          handle
              .events()
              .ofType(RewardEarned.class)
              .test()
              .assertValue(event -> event.reward().equals(coins));
        }
        rewards.assertValueCount(2);
        assertNotEquals(
            rewards.values().get(0).adInstanceId(), rewards.values().get(1).adInstanceId());
      }
    }

    @Test
    public void eachDuplicateProducesOneDiagnosticAndReplayPreservesAllIds() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        initialize(host.get());
        var ad = new RecordingSdk.RecordingAd();
        FullscreenHandle handle = show(ad);
        final var events = handle.events().test();
        ad.callback.rewarded(coins);
        ad.callback.rewarded(Reward.create(20, "gems"));
        ad.callback.dismissed();
        ad.callback.rewarded(coins);

        events
            .assertValueCount(6)
            .assertValueAt(2, event -> ((RewardEarned) event).reward().equals(coins))
            .assertValueAt(4, AdDismissed.class::isInstance)
            .assertNoErrors()
            .assertNotComplete();
        var history = events.values();
        for (int index : new int[] {3, 5}) {
          var diagnostic = (UnexpectedSdkCallback) history.get(index);
          assertEquals("onRewarded", diagnostic.callbackName());
          assertEquals(history.get(0).adInstanceId(), diagnostic.adInstanceId());
        }
        assertEquals(6, history.stream().map(AdEvent::eventId).distinct().count());
        handle.events().test().assertValueSequence(history);
      }
    }

    @Test
    public void dismissalBeforeWorkerConfirmationReportsLateRewardDiagnostic() throws Exception {
      try (var host = Robolectric.buildActivity(Activity.class).setup()) {
        initialize(host.get());
        var ad = new RecordingSdk.RecordingAd();
        FullscreenHandle handle = show(ad);
        race(() -> ad.callback.rewarded(coins), ad.callback::dismissed);
        handle
            .events()
            .test()
            .assertValueCount(4)
            .assertValueAt(2, AdDismissed.class::isInstance)
            .assertValueAt(
                3, event -> ((UnexpectedSdkCallback) event).callbackName().equals("onRewarded"));
        assertEquals(1, ad.releases);
      }
    }

    @Test
    public void confirmationBeforeWorkerDismissalPublishesOneReward() throws Exception {
      try (var host = Robolectric.buildActivity(Activity.class).setup()) {
        initialize(host.get());
        var ad = new RecordingSdk.RecordingAd();
        FullscreenHandle handle = show(ad);
        race(ad.callback::dismissed, () -> ad.callback.rewarded(coins));
        handle
            .events()
            .test()
            .assertValueCount(4)
            .assertValueAt(2, event -> ((RewardEarned) event).reward().equals(coins))
            .assertValueAt(3, AdDismissed.class::isInstance);
        assertEquals(1, ad.releases);
      }
    }

    @Test
    public void simultaneousConfirmationsPublishRewardBeforeDiagnostic() throws Exception {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        initialize(host.get());
        var ad = new RecordingSdk.RecordingAd();
        FullscreenHandle handle = show(ad);
        race(() -> ad.callback.rewarded(coins));
        ad.callback.dismissed();
        handle
            .events()
            .test()
            .assertValueCount(5)
            .assertValueAt(2, RewardEarned.class::isInstance)
            .assertValueAt(3, UnexpectedSdkCallback.class::isInstance)
            .assertValueAt(4, AdDismissed.class::isInstance);
      }
    }

    @Test
    public void rewardAfterDestructionIsIgnored() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        initialize(host.get());
        var ad = new RecordingSdk.RecordingAd();
        FullscreenHandle handle = show(ad);
        ad.callback.dismissed();
        handle.destroy();
        ad.callback.rewarded(coins);
        handle.events().test().assertValueCount(3);
      }
    }
  }

  /** Single-use shows and destruction. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36)
  public static class InterstitialPresentation {
    private final RecordingSdk sdk = new RecordingSdk();
    private final RecordingSdk.RecordingAd ad = new RecordingSdk.RecordingAd();
    private final AdRequest request = AdRequest.builder().setAdUnitId("test").build();

    private final ResumedActivities activities =
        new ActivityTrackingInitializer().create(ApplicationProvider.getApplicationContext());

    private FullscreenHandle createHandle(Context context) {
      PluginOptions settings =
          PluginOptions.builder()
              .setContext(context)
              .setEventScheduler(Schedulers.trampoline())
              .build();
      AdsPlugin plugin = new AdsPlugin(settings, sdk, activities);
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      return plugin.createInterstitial();
    }

    private FullscreenHandle load(Context context) {
      FullscreenHandle handle = createHandle(context);
      handle.load(request);
      sdk.loads.get(0).loaded(ad);
      return handle;
    }

    @Test
    public void showingBeforeLoadThrows() {
      FullscreenHandle handle = createHandle(ApplicationProvider.getApplicationContext());
      assertThrows(IllegalStateException.class, handle::show);
      handle.events().test().assertNoValues();
    }

    @Test
    public void pausedHostProducesPluginFailureAndConsumesAd() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        host.pause();
        handle.show();
        handle
            .events()
            .test()
            .assertValueCount(2)
            .assertValueAt(1, event -> ((AdShowFailed) event).error().isPluginError());
        assertEquals(1, ad.releases);
        assertThrows(IllegalStateException.class, handle::show);
      }
    }

    @Test
    public void resumedHostShowsAndDismissesLoadedAd() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        handle.show();
        assertSame(host.get(), ad.host);
        ad.callback.shown();
        ad.callback.dismissed();
        handle
            .events()
            .test()
            .assertValueCount(3)
            .assertValueAt(0, AdLoaded.class::isInstance)
            .assertValueAt(1, AdShown.class::isInstance)
            .assertValueAt(2, AdDismissed.class::isInstance);
        assertEquals(1, ad.releases);
      }
    }

    @Test
    public void sdkClicksArePublishedIndividuallyUntilDismissal() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        handle.show();
        var listener = new YandexSdkAdapter.ShowListener(ad.callback);
        listener.onAdShown();
        listener.onAdClicked();
        listener.onAdClicked();
        listener.onAdDismissed();
        listener.onAdClicked();
        handle.destroy();
        listener.onAdClicked();
        listener.onAdImpression(null);
        var events =
            handle
                .events()
                .test()
                .assertValueCount(6)
                .assertValueAt(2, AdClicked.class::isInstance)
                .assertValueAt(3, AdClicked.class::isInstance)
                .assertValueAt(4, AdDismissed.class::isInstance)
                .assertValueAt(5, UnexpectedSdkCallback.class::isInstance)
                .values();
        assertNotEquals(events.get(2).eventId(), events.get(3).eventId());
      }
    }

    @Test
    public void impressionSnapshotsOriginalJsonAndReplaysTheSameEvent() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        handle.show();
        var listener = new YandexSdkAdapter.ShowListener(ad.callback);
        final var live = handle.events().ofType(AdImpression.class).test();
        String json = "{ \"revenue\": 0.0100 }";
        StringBuilder raw = new StringBuilder(json);
        listener.onAdImpression(raw::toString);
        raw.setLength(0);
        listener.onAdShown();
        listener.onAdDismissed();
        AdImpression event = live.assertValueCount(1).values().get(0);
        assertEquals(json, event.data().get().rawData());
        handle.events().ofType(AdImpression.class).test().assertValue(event);
      }
    }

    @Test
    public void missingSdkImpressionDataStillProducesAnEvent() {
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        handle.show();
        var listener = new YandexSdkAdapter.ShowListener(ad.callback);
        listener.onAdShown();
        listener.onAdImpression(null);
        listener.onAdDismissed();
        handle
            .events()
            .ofType(AdImpression.class)
            .test()
            .assertValue(event -> !event.data().isPresent());
      }
    }

    @Test
    public void racingShownCallbacksPublishShownBeforeDiagnostic() throws Exception {
      try (var host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        handle.show();
        race(ad.callback::shown);
        handle
            .events()
            .test()
            .assertValueCount(3)
            .assertValueAt(1, AdShown.class::isInstance)
            .assertValueAt(
                2, event -> ((UnexpectedSdkCallback) event).callbackName().equals("onAdShown"));
        assertThrows(IllegalStateException.class, handle::destroy);
        ad.callback.dismissed();
      }
    }

    @Test
    public void dismissalRacingWorkerFailureFinishesAndReleasesOnce() throws Exception {
      try (var host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        handle.show();
        var error = AdError.create(1, "show failed", Optional.empty());
        race(() -> ad.callback.failed(error), ad.callback::dismissed);
        handle
            .events()
            .test()
            .assertValueCount(3)
            .assertValueAt(1, AdDismissed.class::isInstance)
            .assertValueAt(
                2,
                event -> ((UnexpectedSdkCallback) event).callbackName().equals("onAdFailedToShow"));
        assertEquals(1, ad.releases);
      }
    }

    @Test
    public void failureRacingWorkerDismissalFinishesAndReleasesOnce() throws Exception {
      try (var host = Robolectric.buildActivity(Activity.class).setup()) {
        FullscreenHandle handle = load(host.get());
        handle.show();
        var error = AdError.create(1, "show failed", Optional.empty());
        race(ad.callback::dismissed, () -> ad.callback.failed(error));
        handle
            .events()
            .test()
            .assertValueCount(3)
            .assertValueAt(1, event -> ((AdShowFailed) event).error().equals(error))
            .assertValueAt(
                2, event -> ((UnexpectedSdkCallback) event).callbackName().equals("onAdDismissed"));
        assertEquals(1, ad.releases);
      }
    }

    @Test
    public void activeShowRejectsDestructionUntilFailure() {
      FullscreenHandle handle = load(ApplicationProvider.getApplicationContext());
      try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
        handle.show();
        assertSame(host.get(), ad.host);
        assertThrows(IllegalStateException.class, handle::destroy);
        AdError error = AdError.create(0, "show failed", Optional.empty());
        new YandexSdkAdapter.ShowListener(ad.callback).onAdFailedToShow(() -> "show failed");
        handle
            .events()
            .test()
            .assertValueAt(1, event -> ((AdShowFailed) event).error().equals(error));
        handle.destroy();
        assertEquals(1, ad.releases);
      }
    }

    @Test
    public void destroyingReadyAdTwiceReleasesItOnce() {
      FullscreenHandle handle = load(ApplicationProvider.getApplicationContext());
      handle.destroy();
      handle.destroy();
      assertEquals(1, ad.releases);
      assertThrows(IllegalStateException.class, handle::show);
      assertThrows(IllegalStateException.class, () -> handle.load(request));
    }

    @Test
    public void destroyDiscardsRacingLoadSuccessAndReleasesAdOnce() throws Exception {
      FullscreenHandle handle = createHandle(ApplicationProvider.getApplicationContext());
      handle.load(request);
      var callback = sdk.loads.get(0);
      race(() -> callback.loaded(ad), handle::destroy);
      handle.destroy();
      assertEquals(1, ad.releases);
      assertDestroyed(handle);
    }

    @Test
    public void destroyDiscardsRacingLoadFailureAndPreventsRetry() throws Exception {
      FullscreenHandle handle = createHandle(ApplicationProvider.getApplicationContext());
      handle.load(request);
      var callback = sdk.loads.get(0);
      var error = AdError.create(1, "offline", Optional.empty());
      race(() -> callback.failed(error), handle::destroy);
      assertDestroyed(handle);
    }

    private void assertDestroyed(FullscreenHandle handle) {
      handle.events().test().assertNoValues();
      assertThrows(IllegalStateException.class, handle::show);
      assertThrows(IllegalStateException.class, () -> handle.load(request));
    }

    @Test
    public void destroyingDuringLoadSuppressesLateEvents() {
      FullscreenHandle handle = createHandle(ApplicationProvider.getApplicationContext());
      handle.load(request);
      handle.destroy();
      sdk.loads.get(0).loaded(ad);
      sdk.loads.get(0).failed(AdError.create(1, "offline", Optional.empty()));
      handle.events().test().assertNoValues();
    }
  }

  /** Event publication, scheduling, and replay. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36)
  public static class Events {
    private final RecordingSdk sdk = new RecordingSdk();
    private final TestScheduler scheduler = new TestScheduler();
    private final AdsPlugin plugin =
        new AdsPlugin(options().setEventScheduler(scheduler).build(), sdk, new ResumedActivities());

    private TestSubscriber<AdEvent> subscribeImmediately() {
      return plugin.events(Schedulers.trampoline()).test();
    }

    @Test
    public void unconfiguredHandlesReplayOnTheMainLooper() {
      AdsPlugin defaults = new AdsPlugin(options().build(), sdk, new ResumedActivities());
      defaults.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle fullscreen = defaults.createInterstitial();
      fullscreen.load(AdRequest.builder().setAdUnitId("test").build());
      sdk.loads.get(0).loaded(new RecordingSdk.RecordingAd());
      BannerHandle banner =
          defaults.createBanner(
              BannerOptions.builder()
                  .setWidth(BannerWidth.available())
                  .setPlacement(BannerPlacement.BOTTOM_RIGHT)
                  .build());
      shadowOf(Looper.getMainLooper()).idle();
      var fullscreenReplay = fullscreen.events().test().assertEmpty();
      var bannerReplay = banner.events().test().assertEmpty();
      shadowOf(Looper.getMainLooper()).idle();
      fullscreenReplay.assertValue(AdLoaded.class::isInstance);
      bannerReplay.assertValue(BannerCreationFailed.class::isInstance);
    }

    @Test
    public void bothHandleTypesDeliverOnlyOnTheSelectedScheduler() {
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      FullscreenHandle fullscreen = plugin.createRewarded();
      BannerHandle banner =
          plugin.createBanner(
              BannerOptions.builder()
                  .setWidth(BannerWidth.available())
                  .setPlacement(BannerPlacement.BOTTOM_RIGHT)
                  .build());
      assertThrows(NullPointerException.class, () -> fullscreen.events(null));
      assertThrows(NullPointerException.class, () -> banner.events(null));
      TestScheduler explicit = new TestScheduler();
      final var defaultFullscreen = fullscreen.events().test();
      final var defaultBanner = banner.events().test();
      final var explicitFullscreen = fullscreen.events(explicit).test();
      final var explicitBanner = banner.events(explicit).test();
      fullscreen.load(AdRequest.builder().setAdUnitId("test").build());
      sdk.rewardedLoads.get(0).loaded(new RecordingSdk.RecordingAd());
      // No resumed activity, so creation publishes a failure on the banner handle.
      shadowOf(Looper.getMainLooper()).idle();
      explicitFullscreen.assertEmpty();
      explicitBanner.assertEmpty();
      explicit.triggerActions();
      explicitFullscreen.assertValue(AdLoaded.class::isInstance);
      explicitBanner.assertValue(BannerCreationFailed.class::isInstance);
      defaultFullscreen.assertEmpty();
      defaultBanner.assertEmpty();
      scheduler.triggerActions();
      defaultFullscreen.assertValueSequence(explicitFullscreen.values());
      defaultBanner.assertValueSequence(explicitBanner.values());
    }

    @Test
    public void pendingInitializationPublishesNoEvents() {
      TestSubscriber<AdEvent> subscriber = subscribeImmediately();
      plugin.initialize(GRANTED);
      subscriber.assertEmpty();
    }

    @Test
    public void firstCallbackPublishesOneSdkWideInitializationEvent() {
      TestSubscriber<AdEvent> subscriber = subscribeImmediately();
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      subscriber.assertValue(SdkInitialized.class::isInstance);
      assertFalse(subscriber.values().get(0).adInstanceId().isPresent());
    }

    @Test
    public void duplicateCallbackPublishesAnSdkWideDiagnostic() {
      final TestSubscriber<AdEvent> subscriber = subscribeImmediately();
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      sdk.completeInitialization();

      subscriber
          .assertValueCount(2)
          .assertValueAt(1, UnexpectedSdkCallback.class::isInstance)
          .assertNoErrors()
          .assertNotComplete();
      UnexpectedSdkCallback diagnostic = (UnexpectedSdkCallback) subscriber.values().get(1);
      assertEquals("onInitialized", diagnostic.callbackName());
      assertFalse(diagnostic.adInstanceId().isPresent());
      assertFalse(diagnostic.operationId().isPresent());
      assertNotEquals(subscriber.values().get(0).eventId(), diagnostic.eventId());
    }

    @Test
    public void lateSubscriberReplaysOriginalEventsInPublicationOrder() {
      final TestSubscriber<AdEvent> early = subscribeImmediately();
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      sdk.completeInitialization();
      early.assertValueCount(2);
      subscribeImmediately().assertValues(early.values().get(0), early.values().get(1));
    }

    @Test
    public void defaultSubscriptionDeliversOnConfiguredScheduler() {
      TestSubscriber<AdEvent> subscriber = plugin.events().test();
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      subscriber.assertNoValues();
      scheduler.triggerActions();
      subscriber.assertValue(SdkInitialized.class::isInstance);
    }

    @Test
    public void explicitSchedulerDeliversWithoutAdvancingDefaultScheduler() {
      TestScheduler explicit = new TestScheduler();
      TestSubscriber<AdEvent> subscriber = plugin.events(explicit).test();
      plugin.initialize(GRANTED);
      sdk.completeInitialization();
      subscriber.assertNoValues();
      explicit.triggerActions();
      subscriber.assertValue(SdkInitialized.class::isInstance);
    }

    @Test
    public void concurrentCallbacksPublishSuccessBeforeTheDiagnostic() throws Exception {
      plugin.initialize(GRANTED);
      race(sdk::completeInitialization);
      subscribeImmediately()
          .assertValueCount(2)
          .assertValueAt(0, SdkInitialized.class::isInstance)
          .assertValueAt(1, UnexpectedSdkCallback.class::isInstance)
          .assertNoErrors()
          .assertNotComplete();
    }
  }

  /** Required arguments and thread constraints. */
  @RunWith(RobolectricTestRunner.class)
  @Config(sdk = 36)
  public static class Preconditions {
    private final PluginOptions options = options().build();

    private static void runOnWorker(Runnable action) throws Exception {
      FutureTask<Void> task = new FutureTask<>(action, null);
      new Thread(task).start();
      task.get(5, TimeUnit.SECONDS);
    }

    @Test
    public void rejectedFullscreenCommandsLeaveBothFormatsUnchanged() throws Exception {
      RecordingSdk sdk = new RecordingSdk();
      AdsPlugin plugin =
          new AdsPlugin(
              options().setEventScheduler(Schedulers.trampoline()).build(),
              sdk,
              new ResumedActivities());
      plugin.initialize(DENIED);
      sdk.completeInitialization();
      AdRequest request = AdRequest.builder().setAdUnitId("test").build();
      AdRequest targeted =
          AdRequest.builder()
              .setAdUnitId("test")
              .setTargeting(AdTargeting.builder().setLocation(new Location("gps")).build())
              .build();
      for (FullscreenHandle handle :
          List.of(plugin.createInterstitial(), plugin.createRewarded())) {
        assertThrows(NullPointerException.class, () -> handle.load(null));
        assertThrows(IllegalArgumentException.class, () -> handle.load(targeted));
        runOnWorker(
            () -> {
              assertThrows(IllegalStateException.class, () -> handle.load(request));
              assertEquals(
                  "FullscreenHandle.show() must be called on the Android main thread",
                  assertThrows(IllegalStateException.class, handle::show).getMessage());
              assertThrows(IllegalStateException.class, handle::destroy);
            });
        handle.events().test().assertEmpty();
      }
      assertEquals(0, sdk.loads.size());
      assertEquals(0, sdk.rewardedLoads.size());
      plugin.events().test().assertValue(SdkInitialized.class::isInstance);
    }

    @Test
    public void constructorRejectsNullOptions() {
      assertThrows(NullPointerException.class, () -> new AdsPlugin(null));
    }

    @Test
    public void initializeRejectsNullPrivacySettings() {
      AdsPlugin plugin = new AdsPlugin(options);
      assertThrows(NullPointerException.class, () -> plugin.initialize(null));
    }

    @Test
    public void eventsRejectsNullScheduler() {
      AdsPlugin plugin = new AdsPlugin(options);
      assertThrows(NullPointerException.class, () -> plugin.events(null));
    }

    @Test
    public void constructorRejectsWorkerThread() throws Exception {
      runOnWorker(
          () ->
              assertEquals(
                  "AdsPlugin() must be called on the Android main thread",
                  assertThrows(IllegalStateException.class, () -> new AdsPlugin(options))
                      .getMessage()));
    }

    @Test
    public void initializeRejectsWorkerThread() throws Exception {
      AdsPlugin plugin = new AdsPlugin(options);
      runOnWorker(
          () ->
              assertEquals(
                  "AdsPlugin.initialize() must be called on the Android main thread",
                  assertThrows(IllegalStateException.class, () -> plugin.initialize(GRANTED))
                      .getMessage()));
    }

    @Test
    public void workerThreadCanSubscribeToEvents() throws Exception {
      AdsPlugin plugin = new AdsPlugin(options);
      runOnWorker(() -> plugin.events(Schedulers.trampoline()).test().assertEmpty().cancel());
    }
  }
}
