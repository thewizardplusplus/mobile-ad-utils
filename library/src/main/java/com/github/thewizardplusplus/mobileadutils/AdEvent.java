package com.github.thewizardplusplus.mobileadutils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Immutable metadata shared by all plugin events. */
public abstract class AdEvent {
  /** Returns the identifier assigned when this event was published. */
  public abstract UUID eventId();

  /** Returns the originating handle ID, or an empty value for SDK events. */
  public abstract Optional<UUID> adInstanceId();

  /** Returns the time this event was created. */
  public abstract Instant timestamp();
}
