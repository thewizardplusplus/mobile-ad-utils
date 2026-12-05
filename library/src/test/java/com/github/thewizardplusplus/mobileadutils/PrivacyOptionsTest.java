package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Verifies the privacy snapshot used to compare initialization requests. */
public final class PrivacyOptionsTest {
  @Test
  public void emptyBuilderRejectsMissingSettings() {
    assertThrows(IllegalStateException.class, () -> PrivacyOptions.builder().build());
  }

  @Test
  public void missingLocationTrackingIsRejected() {
    assertThrows(
        IllegalStateException.class,
        () ->
            PrivacyOptions.builder()
                .setUserConsent(ConsentStatus.UNKNOWN)
                .setAgeRestricted(false)
                .build());
  }

  @Test
  public void nullConsentIsRejected() {
    PrivacyOptions.Builder builder =
        PrivacyOptions.builder().setAgeRestricted(false).setLocationTracking(true);
    assertThrows(NullPointerException.class, () -> builder.setUserConsent(null));
  }

  @Test
  public void builtOptionsPreserveConsentAndRemainImmutable() {
    PrivacyOptions.Builder builder =
        PrivacyOptions.builder()
            .setUserConsent(ConsentStatus.UNKNOWN)
            .setAgeRestricted(false)
            .setLocationTracking(true);
    PrivacyOptions unknown = builder.build();
    assertFalse(unknown.ageRestricted());
    assertTrue(unknown.locationTracking());
    assertEquals(unknown, builder.build());
    assertNotEquals(unknown, builder.setUserConsent(ConsentStatus.DENIED).build());
    assertEquals(ConsentStatus.UNKNOWN, unknown.userConsent());
  }
}
