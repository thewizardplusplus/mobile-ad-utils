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
  private final UUID id = UUID.randomUUID();
  private final FlowableProcessor<AdEvent> source;
  private final Scheduler scheduler;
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
    this.source = Objects.requireNonNull(source, "source");
    this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    this.sdk = Objects.requireNonNull(sdk, "sdk");
    this.currentActivity = Objects.requireNonNull(currentActivity, "currentActivity");
    this.locationTracking = locationTracking;
  }

  /** Starts a load, allowing a retry after a failure. */
  @MainThread
  public void load(@NonNull AdRequest request) {
    ThreadUtils.requireMainThread("FullscreenHandle.load()");
    Objects.requireNonNull(request, "request");
    if (!locationTracking && request.targeting().flatMap(AdTargeting::location).isPresent()) {
      throw new IllegalArgumentException("Location tracking is disabled");
    }
    if (state != State.IDLE) {
      throw new IllegalStateException("Cannot load in state " + state);
    }
    state = State.LOADING;
    sdk.load(
        request,
        new SdkAdapter.LoadCallback() {
          private final UUID operationId = UUID.randomUUID();
          private boolean completed;

          private boolean firstCallback(@NonNull String name) {
            Objects.requireNonNull(name, "name");
            if (state == State.DESTROYED) {
              return false;
            }
            if (completed) {
              source.onNext(
                  UnexpectedSdkCallback.create(name, Optional.of(id), Optional.of(operationId)));
              return false;
            }
            completed = true;
            return true;
          }

          @Override
          public void loaded(@NonNull SdkAdapter.LoadedAd loaded) {
            Objects.requireNonNull(loaded, "loaded");
            if (firstCallback("onAdLoaded")) {
              ad = Optional.of(loaded);
              state = State.READY;
              source.onNext(AdLoaded.create(id));
            }
          }

          @Override
          public void failed(@NonNull AdError error) {
            Objects.requireNonNull(error, "error");
            if (firstCallback("onAdFailedToLoad")) {
              state = State.IDLE;
              source.onNext(AdLoadFailed.create(id, error));
            }
          }
        });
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
      source.onNext(AdShowFailed.create(id, AdError.noResumedActivity()));
      return;
    }
    state = State.SHOWING;
    ad.get()
        .show(
            activity.get(),
            new SdkAdapter.ShowCallback() {
              private final UUID operationId = UUID.randomUUID();

              private boolean earned;

              private void unexpected(@NonNull String name) {
                Objects.requireNonNull(name, "name");
                if (state != State.DESTROYED) {
                  source.onNext(
                      UnexpectedSdkCallback.create(
                          name, Optional.of(id), Optional.of(operationId)));
                }
              }

              @Override
              public void shown() {
                if (state != State.SHOWING) {
                  unexpected("onAdShown");
                  return;
                }
                state = State.SHOWN;
                source.onNext(AdShown.create(id));
              }

              @Override
              public void clicked() {
                if (state != State.SHOWING && state != State.SHOWN) {
                  unexpected("onAdClicked");
                  return;
                }
                source.onNext(AdClicked.create(id));
              }

              @Override
              public void impression(@NonNull Optional<ImpressionData> data) {
                Objects.requireNonNull(data, "data");
                if (state != State.SHOWING && state != State.SHOWN) {
                  unexpected("onAdImpression");
                  return;
                }
                source.onNext(AdImpression.create(id, data));
              }

              @Override
              public synchronized void rewarded(@NonNull Reward reward) {
                Objects.requireNonNull(reward, "reward");
                if (earned || (state != State.SHOWING && state != State.SHOWN)) {
                  unexpected("onRewarded");
                  return;
                }
                earned = true;
                source.onNext(RewardEarned.create(id, reward));
              }

              @Override
              public void dismissed() {
                if (state != State.SHOWN && state != State.SHOWING) {
                  unexpected("onAdDismissed");
                  return;
                }
                finish();
                source.onNext(AdDismissed.create(id));
              }

              @Override
              public void failed(@NonNull AdError error) {
                Objects.requireNonNull(error, "error");
                if (state != State.SHOWING && state != State.SHOWN) {
                  unexpected("onAdFailedToShow");
                  return;
                }
                finish();
                source.onNext(AdShowFailed.create(id, error));
              }
            });
  }

  private void finish() {
    state = State.FINISHED;
    releaseAd();
  }

  private void releaseAd() {
    ad.ifPresent(SdkAdapter.LoadedAd::release);
    ad = Optional.empty();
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
    return events(scheduler);
  }

  /** Returns this handle's events on the supplied scheduler. */
  @NonNull
  public Flowable<AdEvent> events(@NonNull Scheduler deliveryScheduler) {
    return source
        .filter(event -> event.adInstanceId().filter(id::equals).isPresent())
        .observeOn(Objects.requireNonNull(deliveryScheduler, "deliveryScheduler"));
  }
}
