package com.github.thewizardplusplus.mobileadutils.commonutils;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import java.util.Objects;

/** Utilities for working with the Android main thread. */
public final class ThreadUtils {
  private static final Handler MAIN = new Handler(Looper.getMainLooper());

  private ThreadUtils() {}

  /** Throws IllegalStateException when called outside the Android main thread. */
  public static void requireMainThread(@NonNull String methodName) {
    Objects.requireNonNull(methodName, "methodName");
    if (!MAIN.getLooper().isCurrentThread()) {
      throw new IllegalStateException(methodName + " must be called on the Android main thread");
    }
  }

  /** Runs the action immediately on the main thread or posts it there from another thread. */
  public static void runOnMainThread(@NonNull Runnable action) {
    Objects.requireNonNull(action, "action");
    if (MAIN.getLooper().isCurrentThread()) {
      action.run();
    } else {
      MAIN.post(action);
    }
  }
}
