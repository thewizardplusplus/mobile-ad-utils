package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.github.thewizardplusplus.mobileadutils.BannerSize;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Published when a hidden sticky banner has been attached. */
@AutoValue
public abstract class BannerCreated extends AdEvent {
  /** Returns the calculated dimensions. */
  @NonNull
  public abstract BannerSize size();

  /** Creates an event for the originating handle. */
  @NonNull
  public static BannerCreated create(@NonNull UUID id, @NonNull BannerSize size) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(size, "size");
    return new AutoValue_BannerCreated(UUID.randomUUID(), Optional.of(id), Instant.now(), size);
  }
}
