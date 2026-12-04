package com.github.thewizardplusplus.mobileadutils;

import android.content.Context;

/** Boundary for SDK initialization and its asynchronous completion callback. */
interface SdkAdapter {
  void initialize(Context context, PrivacyOptions privacy, Runnable onInitialized);
}
