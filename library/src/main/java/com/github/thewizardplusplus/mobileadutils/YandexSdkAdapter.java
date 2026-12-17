package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression.ImpressionData;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.YandexAds;
import com.yandex.mobile.ads.interstitial.InterstitialAd;
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader;
import java.util.Objects;
import java.util.Optional;

/** Applies the host's privacy choices before starting Yandex Mobile Ads. */
final class YandexSdkAdapter implements SdkAdapter {
  @Override
  @NonNull
  public Interstitial createInterstitial(@NonNull Context context) {
    Objects.requireNonNull(context, "context");
    return new Interstitial() {

      @Override
      public void load(@NonNull AdRequest request, @NonNull LoadCallback callback) {
        var sdkRequest = toSdkRequest(request);
        var listener = loadListener(callback);
        new InterstitialAdLoader(context).loadAd(sdkRequest, listener);
      }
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
  static InterstitialAdLoadListener loadListener(@NonNull LoadCallback callback) {
    Objects.requireNonNull(callback, "callback");
    return new InterstitialAdLoadListener() {
      @Override
      public void onAdLoaded(@NonNull InterstitialAd loaded) {
        Objects.requireNonNull(loaded, "loaded");
        callback.loaded(new YandexInterstitial(loaded));
      }

      @Override
      public void onAdFailedToLoad(@NonNull AdRequestError error) {
        Objects.requireNonNull(error, "error");
        callback.failed(
            AdError.create(
                error.getCode(), error.getDescription(), Optional.ofNullable(error.getAdUnitId())));
      }
    };
  }

  @NonNull
  static InterstitialAdEventListener showListener(@NonNull ShowCallback callback) {
    Objects.requireNonNull(callback, "callback");
    return new InterstitialAdEventListener() {
      @Override
      public void onAdShown() {
        callback.shown();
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
        callback.impression(
            Optional.ofNullable(data)
                .map(com.yandex.mobile.ads.common.ImpressionData::getRawData)
                .map(ImpressionData::create));
      }
    };
  }

  private static final class YandexInterstitial implements LoadedInterstitial {
    private final InterstitialAd ad;

    YandexInterstitial(@NonNull InterstitialAd ad) {
      this.ad = Objects.requireNonNull(ad, "ad");
    }

    @Override
    public void show(@NonNull Activity activity, @NonNull ShowCallback callback) {
      Objects.requireNonNull(activity, "activity");
      ad.setAdEventListener(showListener(callback));
      ad.show(activity);
    }

    @Override
    public void release() {
      ad.setAdEventListener(null);
    }
  }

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
}
