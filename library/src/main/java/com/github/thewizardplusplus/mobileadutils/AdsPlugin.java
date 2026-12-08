package com.github.thewizardplusplus.mobileadutils;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.commonutils.ThreadUtils;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import com.github.thewizardplusplus.mobileadutils.events.UnexpectedSdkCallback;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Scheduler;
import io.reactivex.rxjava3.processors.FlowableProcessor;
import io.reactivex.rxjava3.processors.ReplayProcessor;
import java.util.Objects;
import java.util.Optional;

/** Owns SDK initialization and the replay history for one plugin instance. */
public final class AdsPlugin {
  private final PluginOptions options;
  private final SdkAdapter sdk;
  private final Scheduler scheduler;
  private final FlowableProcessor<AdEvent> source =
      ReplayProcessor.<AdEvent>create().toSerialized();
  private Optional<PrivacyOptions> privacy = Optional.empty();

  /** Creates an uninitialized plugin on the Android main thread. */
  @MainThread
  public AdsPlugin(@NonNull PluginOptions options) {
    // Simulate SDK completion on the next main-loop turn until the real adapter is integrated.
    this(
        options,
        (context, settings, callback) -> new Handler(Looper.getMainLooper()).post(callback));
  }

  @MainThread
  AdsPlugin(@NonNull PluginOptions options, @NonNull SdkAdapter sdk) {
    ThreadUtils.requireMainThread("AdsPlugin()");
    this.options = Objects.requireNonNull(options, "options");
    this.sdk = Objects.requireNonNull(sdk, "sdk");
    scheduler = options.eventScheduler().orElseGet(AndroidSchedulers::mainThread);
  }

  /** Starts initialization once, accepting subsequent calls with identical privacy settings. */
  @MainThread
  public void initialize(@NonNull PrivacyOptions settings) {
    ThreadUtils.requireMainThread("AdsPlugin.initialize()");
    Objects.requireNonNull(settings, "settings");
    if (privacy.isPresent()) {
      if (!privacy.get().equals(settings)) {
        throw new IllegalStateException(
            "Initialization already requested with different privacy settings");
      }
      return;
    }
    privacy = Optional.of(settings);
    sdk.initialize(
        options.applicationContext(),
        settings,
        new Runnable() {
          private boolean completed;

          @Override
          public synchronized void run() {
            if (completed) {
              source.onNext(
                  UnexpectedSdkCallback.create(
                      "onInitialized", Optional.empty(), Optional.empty()));
              return;
            }
            completed = true;
            source.onNext(SdkInitialized.create());
          }
        });
  }

  /** Returns retained and future events on the configured scheduler. */
  @NonNull
  public Flowable<AdEvent> events() {
    return events(scheduler);
  }

  /** Returns retained and future events on the specified delivery scheduler. */
  @NonNull
  public Flowable<AdEvent> events(@NonNull Scheduler deliveryScheduler) {
    return source.hide().observeOn(Objects.requireNonNull(deliveryScheduler, "deliveryScheduler"));
  }
}
