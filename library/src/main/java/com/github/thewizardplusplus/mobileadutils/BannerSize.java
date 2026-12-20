package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;

/** Dimensions calculated by the SDK before loading an ad. */
@AutoValue
public abstract class BannerSize {
  /** Returns the width in dp. */
  public abstract int widthDp();

  /** Returns the height in dp. */
  public abstract int heightDp();

  /** Returns the width in pixels. */
  public abstract int widthPx();

  /** Returns the height in pixels. */
  public abstract int heightPx();

  @NonNull
  static BannerSize create(int widthDp, int heightDp, int widthPx, int heightPx) {
    return new AutoValue_BannerSize(widthDp, heightDp, widthPx, heightPx);
  }
}
