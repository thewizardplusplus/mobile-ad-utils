package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when a fullscreen ad closes. */
@AutoValue
public abstract class AdDismissed extends AdEvent {
  /** Creates an event for the originating handle. */
  @NonNull
  public static AdDismissed create(@NonNull UUID id) {
    Objects.requireNonNull(id, "id");
    return new AutoValue_AdDismissed(UUID.randomUUID(), Optional.of(id), Instant.now());
  }
}
