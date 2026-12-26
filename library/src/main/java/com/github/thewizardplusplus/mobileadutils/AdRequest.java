package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.Optional;

/** Immutable request for one ad unit. */
@AutoValue
public abstract class AdRequest {
  /** Starts a request builder. */
  @NonNull
  public static Builder builder() {
    return new AutoValue_AdRequest.Builder();
  }

  /** Returns the provider's ad unit identifier. */
  @NonNull
  public abstract String adUnitId();

  /** Returns optional targeting. */
  @NonNull
  public abstract Optional<AdTargeting> targeting();

  void validateLocation(boolean locationTracking) {
    if (!locationTracking && targeting().flatMap(AdTargeting::location).isPresent()) {
      throw new IllegalArgumentException("Location tracking is disabled");
    }
  }

  /** Collects request options. */
  @AutoValue.Builder
  public abstract static class Builder {
    /** Sets the required ad unit identifier. */
    @NonNull
    public abstract Builder setAdUnitId(@NonNull String id);

    /** Supplies optional targeting. */
    @NonNull
    public abstract Builder setTargeting(@NonNull AdTargeting targeting);

    /** Builds the request snapshot. */
    @NonNull
    public abstract AdRequest build();
  }
}
