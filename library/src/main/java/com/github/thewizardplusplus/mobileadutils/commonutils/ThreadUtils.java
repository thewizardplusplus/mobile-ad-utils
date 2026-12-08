package com.github.thewizardplusplus.mobileadutils.commonutils;

import android.os.Looper;
import androidx.annotation.NonNull;
import java.util.Objects;

/** Utilities for checking Android thread requirements. */
public final class ThreadUtils {
  private ThreadUtils() {}

  /** Throws IllegalStateException when called outside the Android main thread. */
  public static void requireMainThread(@NonNull String methodName) {
    Objects.requireNonNull(methodName, "methodName");
    if (!Looper.getMainLooper().isCurrentThread()) {
      throw new IllegalStateException(methodName + " must be called on the Android main thread");
    }
  }
}
