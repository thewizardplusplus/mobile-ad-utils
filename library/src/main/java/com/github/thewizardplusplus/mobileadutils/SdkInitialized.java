package com.github.thewizardplusplus.mobileadutils;

import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Published once when SDK initialization completes. */
@AutoValue
public abstract class SdkInitialized extends AdEvent {
  static SdkInitialized create() {
    return new AutoValue_SdkInitialized(UUID.randomUUID(), Optional.empty(), Instant.now());
  }
}
