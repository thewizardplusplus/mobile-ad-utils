package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Immutable metadata shared by all plugin events. */
public abstract class AdEvent {
  /** Returns the identifier assigned when this event was published. */
  @NonNull
  public abstract UUID eventId();

  /** Returns the originating handle ID, or an empty value for SDK events. */
  @NonNull
  public abstract Optional<UUID> adInstanceId();

  /** Returns the time this event was created. */
  @NonNull
  public abstract Instant timestamp();
}
