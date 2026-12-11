package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdError;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when a fullscreen ad cannot be shown. */
@AutoValue
public abstract class AdShowFailed extends AdEvent {
  /** Returns the show failure details. */
  @NonNull
  public abstract AdError error();

  /** Creates an event for the originating handle. */
  @NonNull
  public static AdShowFailed create(@NonNull UUID id, @NonNull AdError error) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(error, "error");
    return new AutoValue_AdShowFailed(UUID.randomUUID(), Optional.of(id), Instant.now(), error);
  }
}
