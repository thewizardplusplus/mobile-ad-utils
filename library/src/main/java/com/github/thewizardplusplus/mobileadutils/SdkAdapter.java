package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression.ImpressionData;
import java.util.Optional;

/** Boundary for SDK initialization and its asynchronous completion callback. */
interface SdkAdapter {
  interface LoadCallback {
    void loaded(@NonNull LoadedInterstitial ad);

    void failed(@NonNull AdError error);
  }

  interface LoadedInterstitial {
    void show(@NonNull Activity activity, @NonNull ShowCallback callback);

    void release();
  }

  interface ShowCallback {
    void shown();

    void clicked();

    void impression(@NonNull Optional<ImpressionData> data);

    void dismissed();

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
