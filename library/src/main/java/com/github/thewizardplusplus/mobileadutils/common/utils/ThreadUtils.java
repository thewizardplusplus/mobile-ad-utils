package com.github.thewizardplusplus.mobileadutils.common.utils;

import android.os.Looper;

/** Thread checks for plugin commands. */
public final class ThreadUtils {
  private ThreadUtils() {}

  /** Throws IllegalStateException when called outside the Android main thread. */
  public static void requireMainThread() {
    if (!Looper.getMainLooper().isCurrentThread()) {
      throw new IllegalStateException("Plugin commands require the Android main thread");
    }
  }
}
