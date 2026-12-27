package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.commonutils.ThreadUtils;
import com.github.thewizardplusplus.mobileadutils.events.AdClicked;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression;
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
  private final UUID id = UUID.randomUUID();
  private final Flowable<AdEvent> events;
  private final Scheduler scheduler;
  private final boolean locationTracking;
  private final FlowableProcessor<AdEvent> source;
  private Optional<BannerLayout> layout = Optional.empty();
  private volatile boolean destroyed;

  BannerHandle(
      @NonNull FlowableProcessor<AdEvent> source,
      @NonNull Scheduler scheduler,
      boolean locationTracking) {
    this.locationTracking = locationTracking;
    this.source = source;
    Optional<UUID> origin = Optional.of(id);
    events = source.filter(event -> origin.equals(event.adInstanceId()));
    this.scheduler = scheduler;
  }

  @NonNull
  UUID id() {
    return id;
  }

  void create(
      @NonNull BannerOptions options,
      @NonNull Optional<Activity> activity,
      @NonNull SdkAdapter sdk) {
    if (destroyed) {
      return;
    }
    AdEvent result =
        BannerLayout.create(id, options, activity, sdk, attached -> layout = Optional.of(attached));
    if (destroyed) {
      releaseLayout();
      return;
    }
    source.onNext(result);
  }

  @NonNull
  private BannerLayout requireLayout() {
    return layout.orElseThrow(() -> new IllegalStateException("Banner is unavailable"));
  }

  /** Starts loading a created banner. The SDK manages subsequent refreshes. */
  @MainThread
  public void load(@NonNull AdRequest request) {
    ThreadUtils.requireMainThread("BannerHandle.load()");
    Objects.requireNonNull(request, "request");
    request.validateLocation(locationTracking);
    requireLayout().banner.loader().load(request, new BannerEvents());
  }

  private final class BannerEvents implements SdkAdapter.BannerCallback {
    @Override
    public void loaded() {
      publish(AdLoaded.create(id));
    }

    @Override
    public void failed(@NonNull AdError error) {
      publish(AdLoadFailed.create(id, error));
    }

    @Override
    public void clicked() {
      publish(AdClicked.create(id));
    }

    @Override
    public void impression(@NonNull Optional<AdImpression.ImpressionData> data) {
      publish(AdImpression.create(id, data));
    }

    private void publish(@NonNull AdEvent event) {
      if (!destroyed) {
        source.onNext(event);
      }
    }
  }

  /** Shows or hides the entire banner after creation. */
  @MainThread
  public void setVisible(boolean visible) {
    ThreadUtils.requireMainThread("BannerHandle.setVisible()");
    requireLayout().setVisible(visible);
  }

  /** Cancels pending creation or removes this banner and releases its SDK resources once. */
  @MainThread
  public void destroy() {
    ThreadUtils.requireMainThread("BannerHandle.destroy()");
    destroyed = true;
    releaseLayout();
  }

  private void releaseLayout() {
    Optional<BannerLayout> attached = layout;
    layout = Optional.empty();
    attached.ifPresent(BannerLayout::destroy);
  }

  /** Returns this banner's events on the plugin scheduler. */
  @NonNull
  public Flowable<AdEvent> events() {
    return events(scheduler);
  }

  /** Returns this banner's events on the supplied scheduler. */
  @NonNull
  public Flowable<AdEvent> events(@NonNull Scheduler deliveryScheduler) {
    return events.observeOn(Objects.requireNonNull(deliveryScheduler, "deliveryScheduler"));
  }
}
