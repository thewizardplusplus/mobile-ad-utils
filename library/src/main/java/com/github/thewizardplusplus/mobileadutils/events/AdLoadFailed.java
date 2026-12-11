package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdError;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when a load fails. */
@AutoValue
public abstract class AdLoadFailed extends AdEvent {
  /** Returns the SDK failure details. */
  @NonNull
  public abstract AdError error();

  /** Creates an event for the originating handle. */
  @NonNull
  public static AdLoadFailed create(@NonNull UUID id, @NonNull AdError error) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(error, "error");
    return new AutoValue_AdLoadFailed(UUID.randomUUID(), Optional.of(id), Instant.now(), error);
  }
}
