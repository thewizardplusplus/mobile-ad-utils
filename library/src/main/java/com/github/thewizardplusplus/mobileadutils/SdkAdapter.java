package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression.ImpressionData;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned.Reward;
import java.util.Optional;

/** Boundary for SDK initialization and ad operations. */
interface SdkAdapter {
  @NonNull
  SdkBanner createBanner(@NonNull Activity host, int widthDp);

  interface LoadCallback {
    void loaded(@NonNull LoadedAd ad);

    void failed(@NonNull AdError error);
  }

  interface LoadedAd {
    void show(@NonNull Activity activity, @NonNull ShowCallback callback);

    void release();
  }

  interface ShowCallback {
    void shown();

    void clicked();

    void impression(@NonNull Optional<ImpressionData> data);

    void rewarded(@NonNull Reward reward);

    void dismissed();

    void failed(@NonNull AdError error);
  }

  interface FullscreenLoader {
    void load(@NonNull AdRequest request, @NonNull LoadCallback callback);
  }

  @NonNull
  FullscreenLoader createInterstitial(@NonNull Context context);

  @NonNull
  FullscreenLoader createRewarded(@NonNull Context context);

  void initialize(
      @NonNull Context context, @NonNull PrivacyOptions privacy, @NonNull Runnable onInitialized);
}
