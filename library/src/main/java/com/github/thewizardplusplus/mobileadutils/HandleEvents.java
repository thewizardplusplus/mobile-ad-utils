package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Scheduler;
import io.reactivex.rxjava3.processors.FlowableProcessor;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Publishes to the plugin history and exposes only events for this handle. */
final class HandleEvents {
  private final UUID id = UUID.randomUUID();
  private final FlowableProcessor<AdEvent> source;
  private final Scheduler scheduler;
  private final Flowable<AdEvent> filtered;

  HandleEvents(@NonNull FlowableProcessor<AdEvent> source, @NonNull Scheduler scheduler) {
    this.source = Objects.requireNonNull(source, "source");
    this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    Optional<UUID> origin = Optional.of(id);
    filtered = source.filter(event -> origin.equals(event.adInstanceId()));
  }

  @NonNull
  UUID id() {
    return id;
  }

  void publish(@NonNull AdEvent event) {
    source.onNext(Objects.requireNonNull(event, "event"));
  }

  @NonNull
  Flowable<AdEvent> events() {
    return events(scheduler);
  }

  @NonNull
  Flowable<AdEvent> events(@NonNull Scheduler deliveryScheduler) {
    return filtered.observeOn(Objects.requireNonNull(deliveryScheduler, "deliveryScheduler"));
  }
}
