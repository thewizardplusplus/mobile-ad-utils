package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** Verifies the privacy snapshot used to compare initialization requests. */
public final class PrivacyOptionsTest {
  @Test
  public void builderRequiresEverySetting() {
    assertThrows(
        IllegalStateException.class,
        () ->
            PrivacyOptions.builder()
                .setUserConsent(ConsentStatus.UNKNOWN)
                .setAgeRestricted(false)
                .build());
    assertThrows(
        IllegalArgumentException.class, () -> PrivacyOptions.builder().setUserConsent(null));
  }

  @Test
  public void builtOptionsPreserveConsentAndRemainImmutable() {
    PrivacyOptions.Builder builder =
        PrivacyOptions.builder()
            .setUserConsent(ConsentStatus.UNKNOWN)
            .setAgeRestricted(false)
            .setLocationTracking(false);
    PrivacyOptions unknown = builder.build();
    assertEquals(unknown, builder.build());
    assertNotEquals(unknown, builder.setUserConsent(ConsentStatus.DENIED).build());
    assertEquals(ConsentStatus.UNKNOWN, unknown.userConsent());
  }
}
