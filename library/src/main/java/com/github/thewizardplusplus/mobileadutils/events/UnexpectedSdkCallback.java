package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** A callback repeated a transition that had already completed in its scope. */
@AutoValue
public abstract class UnexpectedSdkCallback extends AdEvent {
  /** Returns the name of the adapter callback that repeated the transition. */
  @NonNull
  public abstract String callbackName();

  /** Returns the operation identifier when the callback belongs to an identified operation. */
  @NonNull
  public abstract Optional<UUID> operationId();

  /** Creates a diagnostic for the callback and its originating scope. */
  @NonNull
  public static UnexpectedSdkCallback create(
      @NonNull String callbackName,
      @NonNull Optional<UUID> adInstanceId,
      @NonNull Optional<UUID> operationId) {
    Objects.requireNonNull(callbackName, "callbackName");
    Objects.requireNonNull(adInstanceId, "adInstanceId");
    Objects.requireNonNull(operationId, "operationId");
    return new AutoValue_UnexpectedSdkCallback(
        UUID.randomUUID(), adInstanceId, Instant.now(), callbackName, operationId);
  }
}
