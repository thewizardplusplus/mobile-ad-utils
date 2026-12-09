package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Optional;
import org.junit.Test;

/** Verifies request snapshots and required properties. */
public final class AdRequestTest {
  @Test
  public void suppliedSettingsAreRetained() {
    AdTargeting targeting = AdTargeting.builder().setAge(22).build();
    AdRequest request = AdRequest.builder().setAdUnitId("unit").setTargeting(targeting).build();
    assertEquals("unit", request.adUnitId());
    assertEquals(Optional.of(targeting), request.targeting());
  }

  @Test
  public void targetingDefaultsToEmpty() {
    AdRequest request = AdRequest.builder().setAdUnitId("unit").build();
    assertEquals("unit", request.adUnitId());
    assertEquals(Optional.empty(), request.targeting());
  }

  @Test
  public void adUnitIsRequired() {
    assertThrows(IllegalStateException.class, () -> AdRequest.builder().build());
  }

  @Test
  public void nullAdUnitIsRejected() {
    assertThrows(NullPointerException.class, () -> AdRequest.builder().setAdUnitId(null));
  }
}
