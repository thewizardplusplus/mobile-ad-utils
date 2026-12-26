package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Scheduler;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Provides access to one sticky banner's events. */
public final class BannerHandle {
  private final UUID id = UUID.randomUUID();
  private final Flowable<AdEvent> events;
  private final Scheduler scheduler;

  BannerHandle(@NonNull Flowable<AdEvent> source, @NonNull Scheduler scheduler) {
    Optional<UUID> origin = Optional.of(id);
    events = source.filter(event -> origin.equals(event.adInstanceId()));
    this.scheduler = scheduler;
  }

  @NonNull
  UUID id() {
    return id;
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
