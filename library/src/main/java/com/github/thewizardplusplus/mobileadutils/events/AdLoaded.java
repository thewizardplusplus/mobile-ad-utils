package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when a load succeeds. */
@AutoValue
public abstract class AdLoaded extends AdEvent {
  /** Creates an event for the originating handle. */
  @NonNull
  public static AdLoaded create(@NonNull UUID id) {
    Objects.requireNonNull(id, "id");
    return new AutoValue_AdLoaded(UUID.randomUUID(), Optional.of(id), Instant.now());
  }
}
