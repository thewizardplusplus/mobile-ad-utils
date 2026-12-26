package com.github.thewizardplusplus.mobileadutils;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.startup.AppInitializer;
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
import java.util.function.Supplier;

/** Owns SDK initialization and the replay history for one plugin instance. */
public final class AdsPlugin {
  private final PluginOptions options;
  private final SdkAdapter sdk;
  private final ResumedActivities activities;
  private final Scheduler scheduler;
  private final FlowableProcessor<AdEvent> source =
      ReplayProcessor.<AdEvent>create().toSerialized();
  private volatile boolean initialized;
  private Optional<PrivacyOptions> privacy = Optional.empty();

  /** Creates an uninitialized plugin on the Android main thread. */
  @MainThread
  public AdsPlugin(@NonNull PluginOptions options) {
    this(options, new YandexSdkAdapter(), applicationActivities(options));
  }

  @MainThread
  AdsPlugin(
      @NonNull PluginOptions options,
      @NonNull SdkAdapter sdk,
      @NonNull ResumedActivities activities) {
    ThreadUtils.requireMainThread("AdsPlugin()");
    this.options = Objects.requireNonNull(options, "options");
    this.sdk = Objects.requireNonNull(sdk, "sdk");
    this.activities = Objects.requireNonNull(activities, "activities");
    scheduler = options.eventScheduler().orElseGet(AndroidSchedulers::mainThread);
  }

  @NonNull
  private static ResumedActivities applicationActivities(@NonNull PluginOptions options) {
    ThreadUtils.requireMainThread("AdsPlugin()");
    Objects.requireNonNull(options, "options");
    return AppInitializer.getInstance(options.applicationContext())
        .initializeComponent(ActivityTrackingInitializer.class);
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
            initialized = true;
            source.onNext(SdkInitialized.create());
          }
        });
  }

  /** Schedules creation of a hidden sticky banner in the resumed activity. */
  @NonNull
  @MainThread
  public BannerHandle createBanner(@NonNull BannerOptions settings) {
    ThreadUtils.requireMainThread("AdsPlugin.createBanner()");
    Objects.requireNonNull(settings, "settings");
    requireInitialized();
    BannerHandle handle = new BannerHandle(source, scheduler);
    new Handler(Looper.getMainLooper())
        .post(
            () ->
                source.onNext(
                    BannerLayout.create(
                        handle.id(), settings, activities.current(options.hostActivity()), sdk)));
    return handle;
  }

  /** Creates an interstitial after SDK initialization completes. */
  @NonNull
  @MainThread
  public FullscreenHandle createInterstitial() {
    ThreadUtils.requireMainThread("AdsPlugin.createInterstitial()");
    return createFullscreen(() -> sdk.createInterstitial(options.applicationContext()));
  }

  /** Creates a rewarded ad after SDK initialization completes. */
  @NonNull
  @MainThread
  public FullscreenHandle createRewarded() {
    ThreadUtils.requireMainThread("AdsPlugin.createRewarded()");
    return createFullscreen(() -> sdk.createRewarded(options.applicationContext()));
  }

  @NonNull
  private FullscreenHandle createFullscreen(@NonNull Supplier<SdkAdapter.FullscreenLoader> loader) {
    requireInitialized();
    return new FullscreenHandle(
        source,
        scheduler,
        loader.get(),
        () -> activities.current(options.hostActivity()),
        privacy.get().locationTracking());
  }

  private void requireInitialized() {
    if (!initialized) {
      throw new IllegalStateException("SDK initialization is incomplete");
    }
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
