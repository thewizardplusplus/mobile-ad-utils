package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when a fullscreen ad appears. */
@AutoValue
public abstract class AdShown extends AdEvent {
  /** Creates an event for the originating handle. */
  @NonNull
  public static AdShown create(@NonNull UUID id) {
    Objects.requireNonNull(id, "id");
    return new AutoValue_AdShown(UUID.randomUUID(), Optional.of(id), Instant.now());
  }
}
