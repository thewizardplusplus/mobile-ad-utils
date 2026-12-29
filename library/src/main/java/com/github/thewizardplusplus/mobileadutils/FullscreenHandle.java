package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.commonutils.ThreadUtils;
import com.github.thewizardplusplus.mobileadutils.events.AdClicked;
import com.github.thewizardplusplus.mobileadutils.events.AdDismissed;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression.ImpressionData;
import com.github.thewizardplusplus.mobileadutils.events.AdLoadFailed;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.AdShowFailed;
import com.github.thewizardplusplus.mobileadutils.events.AdShown;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned.Reward;
import com.github.thewizardplusplus.mobileadutils.events.UnexpectedSdkCallback;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Scheduler;
import io.reactivex.rxjava3.processors.FlowableProcessor;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Owns one fullscreen ad and filters its events from the shared replay history. */
public final class FullscreenHandle {
  private final HandleEvents handleEvents;
  private final SdkAdapter.FullscreenLoader sdk;
  private final boolean locationTracking;
  private final Supplier<Optional<Activity>> currentActivity;
  private Optional<SdkAdapter.LoadedAd> ad = Optional.empty();
  private State state = State.IDLE;

  private enum State {
    IDLE,
    LOADING,
    READY,
    SHOWING,
    SHOWN,
    FINISHED,
    DESTROYED
  }

  FullscreenHandle(
      @NonNull FlowableProcessor<AdEvent> source,
      @NonNull Scheduler scheduler,
      @NonNull SdkAdapter.FullscreenLoader sdk,
      @NonNull Supplier<Optional<Activity>> currentActivity,
      boolean locationTracking) {
    handleEvents = new HandleEvents(source, scheduler);
    this.sdk = Objects.requireNonNull(sdk, "sdk");
    this.currentActivity = Objects.requireNonNull(currentActivity, "currentActivity");
    this.locationTracking = locationTracking;
  }

  /** Starts a load, allowing a retry after a failure. */
  @MainThread
  public void load(@NonNull AdRequest request) {
    ThreadUtils.requireMainThread("FullscreenHandle.load()");
    Objects.requireNonNull(request, "request");
    request.validateLocation(locationTracking);
    if (state != State.IDLE) {
      throw new IllegalStateException("Cannot load in state " + state);
    }
    state = State.LOADING;
    sdk.load(request, new LoadEvents());
  }

  /** Consumes the loaded ad and attempts to display it in the current resumed activity. */
  @MainThread
  public void show() {
    ThreadUtils.requireMainThread("FullscreenHandle.show()");
    if (state != State.READY) {
      throw new IllegalStateException("Cannot show in state " + state);
    }
    Optional<Activity> activity = currentActivity.get();
    if (!activity.isPresent()) {
      finish();
      handleEvents.publish(AdShowFailed.create(handleEvents.id(), AdError.noResumedActivity()));
      return;
    }
    state = State.SHOWING;
    ad.get().show(activity.get(), new ShowEvents());
  }

  /** Invalidates the handle and releases its ad once no show attempt is active. */
  @MainThread
  public void destroy() {
    ThreadUtils.requireMainThread("FullscreenHandle.destroy()");
    if (state == State.SHOWING || state == State.SHOWN) {
      throw new IllegalStateException("A show attempt is active");
    }
    state = State.DESTROYED;
    releaseAd();
  }

  /** Returns this handle's events on the configured scheduler. */
  @NonNull
  public Flowable<AdEvent> events() {
    return handleEvents.events();
  }

  /** Returns this handle's events on the supplied scheduler. */
  @NonNull
  public Flowable<AdEvent> events(@NonNull Scheduler deliveryScheduler) {
    return handleEvents.events(deliveryScheduler);
  }

  private void finish() {
    state = State.FINISHED;
    releaseAd();
  }

  private void releaseAd() {
    Optional<SdkAdapter.LoadedAd> retained = ad;
    ad = Optional.empty();
    retained.ifPresent(SdkAdapter.LoadedAd::release);
  }

  private final class LoadEvents implements SdkAdapter.LoadCallback {
    private final UUID operationId = UUID.randomUUID();
    private boolean completed;

    private boolean firstCallback(@NonNull String name) {
      Objects.requireNonNull(name, "name");
      if (state == State.DESTROYED) {
        return false;
      }
      if (completed) {
        handleEvents.publish(
            UnexpectedSdkCallback.create(
                name, Optional.of(handleEvents.id()), Optional.of(operationId)));
        return false;
      }
      completed = true;
      return true;
    }

    @Override
    public void loaded(@NonNull SdkAdapter.LoadedAd loaded) {
      Objects.requireNonNull(loaded, "loaded");
      ThreadUtils.runOnMainThread(
          () -> {
            if (state == State.DESTROYED && !completed) {
              completed = true;
              loaded.release();
              return;
            }
            if (firstCallback("onAdLoaded")) {
              ad = Optional.of(loaded);
              state = State.READY;
              handleEvents.publish(AdLoaded.create(handleEvents.id()));
            }
          });
    }

    @Override
    public void failed(@NonNull AdError error) {
      Objects.requireNonNull(error, "error");
      ThreadUtils.runOnMainThread(
          () -> {
            if (firstCallback("onAdFailedToLoad")) {
              state = State.IDLE;
              handleEvents.publish(AdLoadFailed.create(handleEvents.id(), error));
            }
          });
    }
  }

  private final class ShowEvents implements SdkAdapter.ShowCallback {
    private final UUID operationId = UUID.randomUUID();
    private boolean earned;

    private void unexpected(@NonNull String name) {
      Objects.requireNonNull(name, "name");
      if (state != State.DESTROYED) {
        handleEvents.publish(
            UnexpectedSdkCallback.create(
                name, Optional.of(handleEvents.id()), Optional.of(operationId)));
      }
    }

    @Override
    public void shown() {
      ThreadUtils.runOnMainThread(
          () -> {
            if (state != State.SHOWING) {
              unexpected("onAdShown");
              return;
            }
            state = State.SHOWN;
            handleEvents.publish(AdShown.create(handleEvents.id()));
          });
    }

    @Override
    public void clicked() {
      ThreadUtils.runOnMainThread(
          () -> {
            if (state != State.SHOWING && state != State.SHOWN) {
              unexpected("onAdClicked");
              return;
            }
            handleEvents.publish(AdClicked.create(handleEvents.id()));
          });
    }

    @Override
    public void impression(@NonNull Optional<ImpressionData> data) {
      Objects.requireNonNull(data, "data");
      ThreadUtils.runOnMainThread(
          () -> {
            if (state != State.SHOWING && state != State.SHOWN) {
              unexpected("onAdImpression");
              return;
            }
            handleEvents.publish(AdImpression.create(handleEvents.id(), data));
          });
    }

    @Override
    public void rewarded(@NonNull Reward reward) {
      Objects.requireNonNull(reward, "reward");
      ThreadUtils.runOnMainThread(
          () -> {
            if (earned || (state != State.SHOWING && state != State.SHOWN)) {
              unexpected("onRewarded");
              return;
            }
            earned = true;
            handleEvents.publish(RewardEarned.create(handleEvents.id(), reward));
          });
    }

    @Override
    public void dismissed() {
      ThreadUtils.runOnMainThread(
          () -> {
            if (state != State.SHOWN && state != State.SHOWING) {
              unexpected("onAdDismissed");
              return;
            }
            finish();
            handleEvents.publish(AdDismissed.create(handleEvents.id()));
          });
    }

    @Override
    public void failed(@NonNull AdError error) {
      Objects.requireNonNull(error, "error");
      ThreadUtils.runOnMainThread(
          () -> {
            if (state != State.SHOWING && state != State.SHOWN) {
              unexpected("onAdFailedToShow");
              return;
            }
            finish();
            handleEvents.publish(AdShowFailed.create(handleEvents.id(), error));
          });
    }
  }
}
