package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.Objects;
import java.util.Optional;

/** Snapshot of an advertising operation failure. */
@AutoValue
public abstract class AdError {
  /** Returns the SDK error code, or zero if the operation supplied no code. */
  public abstract int code();

  /** Returns the SDK error description. */
  @NonNull
  public abstract String description();

  /** Returns the SDK-reported ad unit, when available. */
  @NonNull
  public abstract Optional<String> adUnitId();

  /** Returns whether the plugin detected this failure before calling the SDK. */
  public abstract boolean isPluginError();

  static AdError noResumedActivity() {
    return new AutoValue_AdError(0, "No resumed activity", Optional.empty(), true);
  }

  static AdError create(int code, @NonNull String description, @NonNull Optional<String> adUnitId) {
    Objects.requireNonNull(description, "description");
    Objects.requireNonNull(adUnitId, "adUnitId");
    return new AutoValue_AdError(code, description, adUnitId, false);
  }
}
