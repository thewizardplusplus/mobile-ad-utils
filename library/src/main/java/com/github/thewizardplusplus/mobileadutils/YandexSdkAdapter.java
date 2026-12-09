package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.ImpressionData;
import com.yandex.mobile.ads.common.YandexAds;
import com.yandex.mobile.ads.interstitial.InterstitialAd;
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader;
import java.util.Optional;

/** Applies the host's privacy choices before starting Yandex Mobile Ads. */
final class YandexSdkAdapter implements SdkAdapter {
  @Override
  @NonNull
  public Interstitial createInterstitial(@NonNull Context context) {
    return new Interstitial() {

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
        new InterstitialAdLoader(context)
            .loadAd(
                builder.build(),
                new InterstitialAdLoadListener() {
                  @Override
                  public void onAdLoaded(@NonNull InterstitialAd loaded) {
                    callback.loaded(new YandexInterstitial(loaded));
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

  private static final class YandexInterstitial implements LoadedInterstitial {
    private final InterstitialAd ad;

    YandexInterstitial(InterstitialAd ad) {
      this.ad = ad;
    }

    @Override
    public void show(@NonNull Activity activity, @NonNull ShowCallback callback) {
      ad.setAdEventListener(
          new InterstitialAdEventListener() {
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
              callback.failed(AdError.create(0, error.getDescription(), Optional.empty()));
            }

            @Override
            public void onAdClicked() {}

            @Override
            public void onAdImpression(@Nullable ImpressionData data) {}
          });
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
    YandexAds.setUserConsent(privacy.userConsent() == ConsentStatus.GRANTED);
    YandexAds.setAgeRestricted(privacy.ageRestricted());
    YandexAds.setLocationTracking(privacy.locationTracking());
    YandexAds.initialize(context, onInitialized::run);
  }
}
