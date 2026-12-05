package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Published once when SDK initialization completes. */
@AutoValue
public abstract class SdkInitialized extends AdEvent {
  /** Creates an SDK-wide event with a fresh identifier and the current timestamp. */
  @NonNull
  public static SdkInitialized create() {
    return new AutoValue_SdkInitialized(UUID.randomUUID(), Optional.empty(), Instant.now());
  }
}
