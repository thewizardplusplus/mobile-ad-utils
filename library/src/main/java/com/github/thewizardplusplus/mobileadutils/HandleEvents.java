package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.events.UnexpectedSdkCallback;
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

  void unexpectedSdkCallback(@NonNull String callbackName, @NonNull UUID operationId) {
    Objects.requireNonNull(callbackName, "callbackName");
    Objects.requireNonNull(operationId, "operationId");
    publish(UnexpectedSdkCallback.create(callbackName, Optional.of(id), Optional.of(operationId)));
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
