package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression.ImpressionData;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned.Reward;
import com.google.auto.value.AutoValue;
import java.util.Optional;

/**
 * Boundary for SDK initialization and ad operations.
 *
 * <p>The plugin calls SDK operations, including release, on the Android main thread. Ad callbacks
 * may arrive synchronously, concurrently on arbitrary threads, or after destruction. Handles
 * process callbacks inline on the main thread and post worker callbacks to its queue. Main-thread
 * processing order determines which transition wins, independently of Rx delivery.
 */
interface SdkAdapter {
  /** Keeps the Android view separate from the replayable size snapshot. */
  @AutoValue
  abstract class Banner {
    @NonNull
    abstract View view();

    @NonNull
    abstract BannerSize size();

    @NonNull
    abstract BannerLoader loader();

    @NonNull
    abstract Runnable release();

    @NonNull
    static Banner create(
        @NonNull View view,
        @NonNull BannerSize size,
        @NonNull BannerLoader loader,
        @NonNull Runnable release) {
      return new AutoValue_SdkAdapter_Banner(view, size, loader, release);
    }
  }

  interface BannerLoader {
    void load(@NonNull AdRequest request, @NonNull BannerCallback callback);
  }

  interface BannerCallback {
    void loaded();

    void failed(@NonNull AdError error);

    void clicked();

    void impression(@NonNull Optional<ImpressionData> data);
  }

  interface LoadCallback {
    void loaded(@NonNull LoadedAd loaded);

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
  Banner createBanner(@NonNull Activity host, int widthDp);

  @NonNull
  FullscreenLoader createInterstitial(@NonNull Context context);

  @NonNull
  FullscreenLoader createRewarded(@NonNull Context context);

  void initialize(
      @NonNull Context context, @NonNull PrivacyOptions privacy, @NonNull Runnable onInitialized);
}
