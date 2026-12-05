package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Verifies the privacy snapshot used to compare initialization requests. */
public final class PrivacyOptionsTest {
  @Test
  public void allSettingsCaptureConsentAndPrivacyFlags() {
    PrivacyOptions options =
        PrivacyOptions.builder()
            .setUserConsent(ConsentStatus.GRANTED)
            .setAgeRestricted(false)
            .setLocationTracking(true)
            .build();
    assertEquals(ConsentStatus.GRANTED, options.userConsent());
    assertFalse(options.ageRestricted());
    assertTrue(options.locationTracking());
  }

  @Test
  public void emptyBuilderRejectsMissingSettings() {
    assertThrows(IllegalStateException.class, () -> PrivacyOptions.builder().build());
  }

  @Test
  public void nullConsentIsRejected() {
    PrivacyOptions.Builder builder =
        PrivacyOptions.builder().setAgeRestricted(false).setLocationTracking(true);
    assertThrows(NullPointerException.class, () -> builder.setUserConsent(null));
  }
}
