package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression.ImpressionData;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned.Reward;
import com.yandex.mobile.ads.banner.BannerAdEventListener;
import com.yandex.mobile.ads.banner.BannerAdSize;
import com.yandex.mobile.ads.banner.BannerAdView;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.YandexAds;
import com.yandex.mobile.ads.interstitial.InterstitialAd;
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader;
import com.yandex.mobile.ads.rewarded.RewardedAd;
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoader;
import java.util.Objects;
import java.util.Optional;

/** Applies the host's privacy choices before starting Yandex Mobile Ads. */
final class YandexSdkAdapter implements SdkAdapter {
  @Override
  public void initialize(
      @NonNull Context context, @NonNull PrivacyOptions privacy, @NonNull Runnable onInitialized) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(privacy, "privacy");
    Objects.requireNonNull(onInitialized, "onInitialized");
    YandexAds.setUserConsent(privacy.userConsent() == ConsentStatus.GRANTED);
    YandexAds.setAgeRestricted(privacy.ageRestricted());
    YandexAds.setLocationTracking(privacy.locationTracking());
    YandexAds.initialize(context, onInitialized::run);
  }

  @Override
  @NonNull
  public Banner createBanner(@NonNull Activity host, int widthDp) {
    Objects.requireNonNull(host, "host");
    BannerAdSize size = BannerAdSize.sticky(host, widthDp);
    BannerAdView view = new BannerAdView(host);
    view.setAdSize(size);
    // Yandex makes its view visible on load. Keep the host visibility on a separate parent.
    FrameLayout container = new FrameLayout(host);
    container.addView(view);
    return Banner.create(
        container,
        BannerSize.create(
            size.getWidth(host),
            size.getHeight(host),
            size.getWidthInPixels(host),
            size.getHeightInPixels(host)),
        (request, callback) -> {
          var sdkRequest = toSdkRequest(request);
          view.setBannerAdEventListener(new BannerListener(callback));
          view.loadAd(sdkRequest);
        },
        () -> {
          view.setBannerAdEventListener(null);
          view.destroy();
        });
  }

  @Override
  @NonNull
  public FullscreenLoader createInterstitial(@NonNull Context context) {
    Objects.requireNonNull(context, "context");
    return (request, callback) -> {
      var sdkRequest = toSdkRequest(request);
      var listener = new LoadListener(callback);
      new InterstitialAdLoader(context).loadAd(sdkRequest, listener);
    };
  }

  @Override
  @NonNull
  public FullscreenLoader createRewarded(@NonNull Context context) {
    Objects.requireNonNull(context, "context");
    return (request, callback) -> {
      var sdkRequest = toSdkRequest(request);
      var listener = new LoadListener(callback);
      new RewardedAdLoader(context).loadAd(sdkRequest, listener);
    };
  }

  @NonNull
  static com.yandex.mobile.ads.common.AdRequest toSdkRequest(@NonNull AdRequest request) {
    Objects.requireNonNull(request, "request");
    var builder = new com.yandex.mobile.ads.common.AdRequest.Builder(request.adUnitId());
    request
        .targeting()
        .ifPresent(
            targeting -> {
              var sdkTargeting = new com.yandex.mobile.ads.common.AdTargeting.Builder();
              targeting.age().ifPresent(age -> sdkTargeting.setAge(age.toString()));
              targeting
                  .gender()
                  .ifPresent(
                      gender -> sdkTargeting.setGender(gender == Gender.MALE ? "male" : "female"));
              targeting.contextQuery().ifPresent(sdkTargeting::setContextQuery);
              targeting.contextTags().ifPresent(sdkTargeting::setContextTags);
              targeting.location().ifPresent(sdkTargeting::setLocation);
              builder.setTargeting(sdkTargeting.build());
            });
    return builder.build();
  }

  @NonNull
  private static AdError loadError(@NonNull AdRequestError error) {
    Objects.requireNonNull(error, "error");
    return AdError.create(
        error.getCode(), error.getDescription(), Optional.ofNullable(error.getAdUnitId()));
  }

  @NonNull
  private static Optional<ImpressionData> impressionData(
      @Nullable com.yandex.mobile.ads.common.ImpressionData data) {
    return Optional.ofNullable(data)
        .map(com.yandex.mobile.ads.common.ImpressionData::getRawData)
        .map(ImpressionData::create);
  }

  static final class BannerListener implements BannerAdEventListener {
    private final BannerCallback callback;

    BannerListener(@NonNull BannerCallback callback) {
      this.callback = Objects.requireNonNull(callback, "callback");
    }

    @Override
    public void onAdLoaded() {
      callback.loaded();
    }

    @Override
    public void onAdFailedToLoad(@NonNull AdRequestError error) {
      callback.failed(loadError(error));
    }

    @Override
    public void onAdClicked() {
      callback.clicked();
    }

    @Override
    public void onImpression(@Nullable com.yandex.mobile.ads.common.ImpressionData data) {
      callback.impression(impressionData(data));
    }
  }

  static final class LoadListener implements InterstitialAdLoadListener, RewardedAdLoadListener {
    private final LoadCallback callback;

    LoadListener(@NonNull LoadCallback callback) {
      this.callback = Objects.requireNonNull(callback, "callback");
    }

    @Override
    public void onAdLoaded(@NonNull InterstitialAd loaded) {
      Objects.requireNonNull(loaded, "loaded");
      callback.loaded(new YandexInterstitial(loaded));
    }

    @Override
    public void onAdLoaded(@NonNull RewardedAd loaded) {
      Objects.requireNonNull(loaded, "loaded");
      callback.loaded(new YandexRewarded(loaded));
    }

    @Override
    public void onAdFailedToLoad(@NonNull AdRequestError error) {
      callback.failed(loadError(error));
    }
  }

  static final class ShowListener implements InterstitialAdEventListener, RewardedAdEventListener {
    private final ShowCallback callback;

    ShowListener(@NonNull ShowCallback callback) {
      this.callback = Objects.requireNonNull(callback, "callback");
    }

    @Override
    public void onAdShown() {
      callback.shown();
    }

    @Override
    public void onRewarded(@NonNull com.yandex.mobile.ads.rewarded.Reward reward) {
      Objects.requireNonNull(reward, "reward");
      callback.rewarded(Reward.create(reward.getAmount(), reward.getType()));
    }

    @Override
    public void onAdDismissed() {
      callback.dismissed();
    }

    @Override
    public void onAdFailedToShow(@NonNull com.yandex.mobile.ads.common.AdError error) {
      Objects.requireNonNull(error, "error");
      callback.failed(AdError.create(0, error.getDescription(), Optional.empty()));
    }

    @Override
    public void onAdClicked() {
      callback.clicked();
    }

    @Override
    public void onAdImpression(@Nullable com.yandex.mobile.ads.common.ImpressionData data) {
      callback.impression(impressionData(data));
    }
  }

  private static final class YandexInterstitial implements LoadedAd {
    private final InterstitialAd ad;

    YandexInterstitial(@NonNull InterstitialAd ad) {
      this.ad = Objects.requireNonNull(ad, "ad");
    }

    @Override
    public void show(@NonNull Activity activity, @NonNull ShowCallback callback) {
      Objects.requireNonNull(activity, "activity");
      ad.setAdEventListener(new ShowListener(callback));
      ad.show(activity);
    }

    @Override
    public void release() {
      ad.setAdEventListener(null);
    }
  }

  private static final class YandexRewarded implements LoadedAd {
    private final RewardedAd ad;

    YandexRewarded(@NonNull RewardedAd ad) {
      this.ad = Objects.requireNonNull(ad, "ad");
    }

    @Override
    public void show(@NonNull Activity activity, @NonNull ShowCallback callback) {
      Objects.requireNonNull(activity, "activity");
      ad.setAdEventListener(new ShowListener(callback));
      ad.show(activity);
    }

    @Override
    public void release() {
      ad.setAdEventListener(null);
    }
  }
}
