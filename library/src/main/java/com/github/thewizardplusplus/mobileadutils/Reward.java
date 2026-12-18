package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.Objects;

/** Immutable reward details copied from the SDK. */
@AutoValue
public abstract class Reward {
  /** Returns the quantity earned. */
  public abstract int amount();

  /** Returns the configured reward type or currency name. */
  @NonNull
  public abstract String type();

  /** Creates a reward snapshot. */
  @NonNull
  public static Reward create(int amount, @NonNull String type) {
    return new AutoValue_Reward(amount, Objects.requireNonNull(type, "type"));
  }
}
