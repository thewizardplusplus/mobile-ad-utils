package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.Optional;

/** Snapshot of a Yandex request error. */
@AutoValue
public abstract class AdError {
  /** Returns the SDK error code. */
  public abstract int code();

  /** Returns the SDK error description. */
  @NonNull
  public abstract String description();

  /** Returns the SDK-reported ad unit, when available. */
  @NonNull
  public abstract Optional<String> adUnitId();

  static AdError create(int code, @NonNull String description, @NonNull Optional<String> adUnitId) {
    return new AutoValue_AdError(code, description, adUnitId);
  }
}
