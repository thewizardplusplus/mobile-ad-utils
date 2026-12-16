package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.github.thewizardplusplus.mobileadutils.ImpressionData;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when the SDK registers an ad impression. */
@AutoValue
public abstract class AdImpression extends AdEvent {
  /** Returns the original impression data when available. */
  @NonNull
  public abstract Optional<ImpressionData> data();

  /** Creates an event for the originating handle. */
  @NonNull
  public static AdImpression create(@NonNull UUID id, @NonNull Optional<ImpressionData> data) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(data, "data");
    return new AutoValue_AdImpression(UUID.randomUUID(), Optional.of(id), Instant.now(), data);
  }
}
