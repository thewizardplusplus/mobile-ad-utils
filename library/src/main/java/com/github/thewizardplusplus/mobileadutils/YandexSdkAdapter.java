package com.github.thewizardplusplus.mobileadutils;

import android.content.Context;
import androidx.annotation.NonNull;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.YandexAds;
import com.yandex.mobile.ads.interstitial.InterstitialAd;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader;
import java.util.Optional;

/** Applies the host's privacy choices before starting Yandex Mobile Ads. */
final class YandexSdkAdapter implements SdkAdapter {
  @Override
  @NonNull
  public Interstitial createInterstitial(@NonNull Context context) {
    return new Interstitial() {
      final InterstitialAdLoader loader = new InterstitialAdLoader(context);
      Optional<InterstitialAd> ad = Optional.empty();

      @Override
      public void load(@NonNull AdRequest request, @NonNull LoadCallback callback) {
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
                          gender ->
                              sdkTargeting.setGender(gender == Gender.MALE ? "male" : "female"));
                  targeting.contextQuery().ifPresent(sdkTargeting::setContextQuery);
                  targeting.contextTags().ifPresent(sdkTargeting::setContextTags);
                  targeting.location().ifPresent(sdkTargeting::setLocation);
                  builder.setTargeting(sdkTargeting.build());
                });
        loader.loadAd(
            builder.build(),
            new InterstitialAdLoadListener() {
              @Override
              public void onAdLoaded(@NonNull InterstitialAd loaded) {
                ad = Optional.of(loaded);
                callback.loaded();
              }

              @Override
              public void onAdFailedToLoad(@NonNull AdRequestError error) {
                callback.failed(
                    AdError.create(
                        error.getCode(),
                        error.getDescription(),
                        Optional.ofNullable(error.getAdUnitId())));
              }
            });
      }
    };
  }

  @Override
  public void initialize(
      @NonNull Context context, @NonNull PrivacyOptions privacy, @NonNull Runnable onInitialized) {
    YandexAds.setUserConsent(privacy.userConsent() == ConsentStatus.GRANTED);
    YandexAds.setAgeRestricted(privacy.ageRestricted());
    YandexAds.setLocationTracking(privacy.locationTracking());
    YandexAds.initialize(context, onInitialized::run);
  }
}
