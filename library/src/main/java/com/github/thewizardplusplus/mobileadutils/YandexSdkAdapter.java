package com.github.thewizardplusplus.mobileadutils;

import android.content.Context;
import androidx.annotation.NonNull;
import com.yandex.mobile.ads.common.YandexAds;

/** Applies the host's privacy choices before starting Yandex Mobile Ads. */
final class YandexSdkAdapter implements SdkAdapter {
  @Override
  public void initialize(
      @NonNull Context context, @NonNull PrivacyOptions privacy, @NonNull Runnable onInitialized) {
    YandexAds.setUserConsent(privacy.userConsent() == ConsentStatus.GRANTED);
    YandexAds.setAgeRestricted(privacy.ageRestricted());
    YandexAds.setLocationTracking(privacy.locationTracking());
    YandexAds.initialize(context, onInitialized::run);
  }
}
