package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.github.thewizardplusplus.mobileadutils.BannerCreationError;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when a sticky banner cannot be created. */
@AutoValue
public abstract class BannerCreationFailed extends AdEvent {
  /** Returns the reason banner creation failed. */
  @NonNull
  public abstract BannerCreationError error();

  /** Creates an event for the originating handle. */
  @NonNull
  public static BannerCreationFailed create(@NonNull UUID id, @NonNull BannerCreationError error) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(error, "error");
    return new AutoValue_BannerCreationFailed(
        UUID.randomUUID(), Optional.of(id), Instant.now(), error);
  }
}
