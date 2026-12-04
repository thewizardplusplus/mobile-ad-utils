package com.github.thewizardplusplus.mobileadutils;

import android.content.Context;
import androidx.annotation.NonNull;

/** Boundary for SDK initialization and its asynchronous completion callback. */
interface SdkAdapter {
  void initialize(
      @NonNull Context context, @NonNull PrivacyOptions privacy, @NonNull Runnable onInitialized);
}
