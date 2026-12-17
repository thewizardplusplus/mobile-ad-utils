package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when the SDK registers an ad impression. */
@AutoValue
public abstract class AdImpression extends AdEvent {
  /** Immutable snapshot of the SDK's impression-level revenue data. */
  @AutoValue
  public abstract static class ImpressionData {
    /** Returns the original ILRD JSON without parsing or reformatting it. */
    @NonNull
    public abstract String rawData();

    /** Creates a snapshot of the original ILRD JSON. */
    @NonNull
    public static ImpressionData create(@NonNull String rawData) {
      return new AutoValue_AdImpression_ImpressionData(Objects.requireNonNull(rawData, "rawData"));
    }
  }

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
