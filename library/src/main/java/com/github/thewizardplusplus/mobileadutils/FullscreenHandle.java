package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.commonutils.ThreadUtils;
import com.github.thewizardplusplus.mobileadutils.events.AdLoadFailed;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.UnexpectedSdkCallback;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Scheduler;
import io.reactivex.rxjava3.processors.FlowableProcessor;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Owns one fullscreen ad and filters its events from the shared replay history. */
public final class FullscreenHandle {
  private final UUID id = UUID.randomUUID();
  private final FlowableProcessor<AdEvent> source;
  private final Scheduler scheduler;
  private final SdkAdapter.Interstitial sdk;
  private final boolean locationTracking;
  private boolean loadAccepted;

  FullscreenHandle(
      @NonNull FlowableProcessor<AdEvent> source,
      @NonNull Scheduler scheduler,
      @NonNull SdkAdapter.Interstitial sdk,
      boolean locationTracking) {
    this.source = source;
    this.scheduler = scheduler;
    this.sdk = sdk;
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
    if (loadAccepted) {
      throw new IllegalStateException("Ad is loading or ready");
    }
    loadAccepted = true;
    sdk.load(
        request,
        new SdkAdapter.LoadCallback() {
          private final UUID operationId = UUID.randomUUID();
          private boolean completed;

          private boolean firstCallback(String name) {
            if (completed) {
              source.onNext(
                  UnexpectedSdkCallback.create(name, Optional.of(id), Optional.of(operationId)));
              return false;
            }
            completed = true;
            return true;
          }

          @Override
          public void loaded() {
            if (firstCallback("onAdLoaded")) {
              source.onNext(AdLoaded.create(id));
            }
          }

          @Override
          public void failed(@NonNull AdError error) {
            if (firstCallback("onAdFailedToLoad")) {
              loadAccepted = false;
              source.onNext(AdLoadFailed.create(id, error));
            }
          }
        });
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
