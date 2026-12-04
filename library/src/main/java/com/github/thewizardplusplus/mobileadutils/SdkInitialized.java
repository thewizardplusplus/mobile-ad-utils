package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Published once when SDK initialization completes. */
@AutoValue
public abstract class SdkInitialized extends AdEvent {
  @NonNull
  static SdkInitialized create() {
    return new AutoValue_SdkInitialized(UUID.randomUUID(), Optional.empty(), Instant.now());
  }
}
