package com.github.thewizardplusplus.mobileadutils;

import android.view.View;
import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;

/** Keeps the Android view separate from the replayable size snapshot. */
@AutoValue
abstract class SdkBanner {
  @NonNull
  abstract View view();

  @NonNull
  abstract BannerSize size();

  @NonNull
  static SdkBanner create(@NonNull View view, @NonNull BannerSize size) {
    return new AutoValue_SdkBanner(view, size);
  }
}
