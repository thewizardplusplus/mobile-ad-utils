package com.github.thewizardplusplus.mobileadutils;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import java.util.Objects;

/** Serializes ad callbacks with handle commands on the Android main thread. */
final class SdkCallbacks {
  private static final Handler MAIN = new Handler(Looper.getMainLooper());

  private SdkCallbacks() {}

  static void dispatch(@NonNull Runnable callback) {
    Objects.requireNonNull(callback, "callback");
    if (MAIN.getLooper().isCurrentThread()) {
      callback.run();
    } else {
      MAIN.post(callback);
    }
  }
}
