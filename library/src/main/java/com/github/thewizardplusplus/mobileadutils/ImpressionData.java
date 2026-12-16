package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.Objects;

/** Immutable snapshot of the SDK's impression-level revenue data. */
@AutoValue
public abstract class ImpressionData {
  /** Returns the original ILRD JSON without parsing or reformatting it. */
  @NonNull
  public abstract String rawData();

  @NonNull
  static ImpressionData create(@NonNull String rawData) {
    return new AutoValue_ImpressionData(Objects.requireNonNull(rawData, "rawData"));
  }
}
