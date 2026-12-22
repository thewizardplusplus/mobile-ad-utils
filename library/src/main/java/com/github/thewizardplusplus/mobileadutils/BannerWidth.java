package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.Optional;

/** Requested sticky banner width. */
@AutoValue
public abstract class BannerWidth {
  /** Uses all available space. */
  @NonNull
  public static BannerWidth available() {
    return fraction(1);
  }

  /** Uses a fraction of the available space, in (0, 1]. */
  @NonNull
  public static BannerWidth fraction(double ratio) {
    if (!(ratio > 0 && ratio <= 1)) {
      throw new IllegalArgumentException("ratio must be in (0, 1]");
    }
    return new AutoValue_BannerWidth(Optional.empty(), ratio);
  }

  /** Uses a fixed positive width in density-independent pixels. */
  @NonNull
  public static BannerWidth dp(int width) {
    if (width <= 0) {
      throw new IllegalArgumentException("width must be positive");
    }
    return new AutoValue_BannerWidth(Optional.of(width), 1);
  }

  @NonNull
  abstract Optional<Integer> fixedDp();

  abstract double ratio();

  int resolve(int availablePx, float density) {
    int width = fixedDp().orElse((int) (availablePx * ratio() / density));
    if (width <= 0 || width > availablePx / density) {
      throw new IllegalArgumentException("Resolved banner width must fit the available space");
    }
    return width;
  }
}
