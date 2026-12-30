package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.commonutils.ThreadUtils;
import com.github.thewizardplusplus.mobileadutils.events.AdClicked;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression.ImpressionData;
import com.github.thewizardplusplus.mobileadutils.events.AdLoadFailed;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Scheduler;
import io.reactivex.rxjava3.processors.FlowableProcessor;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Provides access to one sticky banner's events. */
public final class BannerHandle {
  private final HandleEvents handleEvents;
  private final boolean locationTracking;
  private Optional<BannerLayout> layout = Optional.empty();
  private State state = State.CREATING;

  private enum State {
    CREATING,
    IDLE,
    LOADING,
    ACTIVE,
    CREATION_FAILED,
    DESTROYED
  }

  BannerHandle(
      @NonNull FlowableProcessor<AdEvent> source,
      @NonNull Scheduler scheduler,
      boolean locationTracking) {
    handleEvents = new HandleEvents(source, scheduler);
    this.locationTracking = locationTracking;
  }

  @NonNull
  UUID id() {
    return handleEvents.id();
  }

  void create(
      @NonNull BannerOptions options,
      @NonNull Optional<Activity> activity,
      @NonNull SdkAdapter sdk) {
    Objects.requireNonNull(options, "options");
    Objects.requireNonNull(activity, "activity");
    Objects.requireNonNull(sdk, "sdk");
    if (state != State.CREATING) {
      return;
    }
    AdEvent result =
        BannerLayout.create(
            handleEvents.id(), options, activity, sdk, attached -> layout = Optional.of(attached));
    if (state == State.DESTROYED) {
      releaseLayout();
      return;
    }
    state = layout.isPresent() ? State.IDLE : State.CREATION_FAILED;
    handleEvents.publish(result);
  }

  /**
   * Starts one manual attempt after creation or an initial load failure.
   *
   * <p>The plugin never retries automatically. The application controls retry delays and limits.
   * Follow <a
   * href="https://ads.yandex.com/helpcenter/en/dev/android/adaptive-sticky-banner#features">Yandex's
   * retry guidance</a> and do not retry <a
   * href="https://doc-static.yandex.net/src/support/RSYA-RMP/mobile-ads/ru/sdk8/javadoc/-yandex-mobile-ads/com.yandex.mobile.ads.common/-ad-request-error/-code/index.html">SYSTEM_ERROR</a>.
   *
   * <p>After the first success, only the SDK refreshes the banner. Each refresh can publish {@link
   * AdLoaded} or {@link AdLoadFailed}. A failed refresh does not enable manual loading. Create a
   * new handle to change the ad unit or targeting after success.
   *
   * @throws IllegalStateException if creation has not succeeded, a load is pending, a load has
   *     succeeded, or the handle has been destroyed
   */
  @MainThread
  public void load(@NonNull AdRequest request) {
    ThreadUtils.requireMainThread("BannerHandle.load()");
    Objects.requireNonNull(request, "request");
    request.validateLocation(locationTracking);
    BannerLayout attached = requireLayout("load", state == State.IDLE);
    state = State.LOADING;
    attached.banner.loader().load(request, new BannerEvents());
  }

  /**
   * Shows or hides the banner before, during, or after loading. Load outcomes and SDK refreshes
   * preserve this setting.
   *
   * @throws IllegalStateException if creation has not succeeded or the handle has been destroyed
   */
  @MainThread
  public void setVisible(boolean visible) {
    ThreadUtils.requireMainThread("BannerHandle.setVisible()");
    requireLayout(
            "setVisible", state == State.IDLE || state == State.LOADING || state == State.ACTIVE)
        .setVisible(visible);
  }

  /**
   * Cancels pending creation or removes the banner and releases its SDK resources once. Late
   * callbacks are ignored. Previously published events remain available for replay.
   */
  @MainThread
  public void destroy() {
    ThreadUtils.requireMainThread("BannerHandle.destroy()");
    state = State.DESTROYED;
    releaseLayout();
  }

  /** Returns this banner's events on the plugin scheduler. */
  @NonNull
  public Flowable<AdEvent> events() {
    return handleEvents.events();
  }

  /** Returns this banner's events on the supplied scheduler. */
  @NonNull
  public Flowable<AdEvent> events(@NonNull Scheduler deliveryScheduler) {
    return handleEvents.events(deliveryScheduler);
  }

  @NonNull
  private BannerLayout requireLayout(@NonNull String command, boolean allowed) {
    Objects.requireNonNull(command, "command");
    if (!allowed || !layout.isPresent()) {
      throw new IllegalStateException("Cannot " + command + " in state " + state);
    }
    return layout.get();
  }

  private void releaseLayout() {
    Optional<BannerLayout> attached = layout;
    layout = Optional.empty();
    attached.ifPresent(BannerLayout::destroy);
  }

  private final class BannerEvents implements SdkAdapter.BannerCallback {
    private final UUID operationId = UUID.randomUUID();
    private boolean retired;

    private boolean acceptsResult(@NonNull String callbackName) {
      Objects.requireNonNull(callbackName, "callbackName");
      if (state == State.DESTROYED) {
        return false;
      }
      if (retired) {
        handleEvents.unexpectedSdkCallback(callbackName, operationId);
        return false;
      }
      return true;
    }

    @Override
    public void loaded() {
      ThreadUtils.runOnMainThread(
          () -> {
            if (acceptsResult("onAdLoaded")) {
              state = State.ACTIVE;
              handleEvents.publish(AdLoaded.create(handleEvents.id()));
            }
          });
    }

    @Override
    public void failed(@NonNull AdError error) {
      Objects.requireNonNull(error, "error");
      ThreadUtils.runOnMainThread(
          () -> {
            if (!acceptsResult("onAdFailedToLoad")) {
              return;
            }
            if (state == State.LOADING) {
              retired = true;
              state = State.IDLE;
            }
            handleEvents.publish(AdLoadFailed.create(handleEvents.id(), error));
          });
    }

    @Override
    public void clicked() {
      ThreadUtils.runOnMainThread(
          () -> {
            if (!retired && state != State.DESTROYED) {
              handleEvents.publish(AdClicked.create(handleEvents.id()));
            }
          });
    }

    @Override
    public void impression(@NonNull Optional<ImpressionData> data) {
      Objects.requireNonNull(data, "data");
      ThreadUtils.runOnMainThread(
          () -> {
            if (!retired && state != State.DESTROYED) {
              handleEvents.publish(AdImpression.create(handleEvents.id(), data));
            }
          });
    }
  }
}
