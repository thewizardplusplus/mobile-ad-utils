package com.github.thewizardplusplus.mobileadutils;

import android.content.Context;
import androidx.annotation.NonNull;

/** Boundary for SDK initialization and its asynchronous completion callback. */
interface SdkAdapter {
  interface LoadCallback {
    void loaded();

    void failed(@NonNull AdError error);
  }

  interface Interstitial {
    void load(@NonNull AdRequest request, @NonNull LoadCallback callback);
  }

  @NonNull
  Interstitial createInterstitial(@NonNull Context context);

  void initialize(
      @NonNull Context context, @NonNull PrivacyOptions privacy, @NonNull Runnable onInitialized);
}
