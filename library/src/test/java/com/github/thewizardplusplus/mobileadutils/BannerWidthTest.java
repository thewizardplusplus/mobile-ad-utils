package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** Checks width resolution at the container boundaries. */
public class BannerWidthTest {
  @Test
  public void fractionRoundingDownToZeroIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> BannerWidth.fraction(0.25).resolve(6, 2));
  }

  @Test
  public void fixedWidthExceedingAvailableSpaceByOnePixelIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> BannerWidth.dp(320).resolve(639, 2));
  }

  @Test
  public void exactFitIsAccepted() {
    assertEquals(320, BannerWidth.dp(320).resolve(640, 2));
  }
}
