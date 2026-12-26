package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import android.widget.FrameLayout;
import androidx.test.core.app.ApplicationProvider;
import java.util.Optional;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Tests banner options and width constraints. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BannerOptionsTest {
  @Test
  public void explicitContainerPreservesAllSettings() {
    FrameLayout host = new FrameLayout(ApplicationProvider.getApplicationContext());
    BannerOptions options =
        BannerOptions.builder()
            .setContainer(host)
            .setWidth(BannerWidth.dp(320))
            .setPlacement(BannerPlacement.TOP_RIGHT)
            .build();
    assertEquals(Optional.of(host), options.container());
    assertEquals(BannerWidth.dp(320), options.width());
    assertEquals(BannerPlacement.TOP_RIGHT, options.placement());
  }

  @Test
  public void requiredSettingsLeaveContainerEmpty() {
    BannerOptions options =
        BannerOptions.builder()
            .setWidth(BannerWidth.available())
            .setPlacement(BannerPlacement.BOTTOM_CENTER)
            .build();
    assertEquals(Optional.empty(), options.container());
    assertEquals(BannerWidth.available(), options.width());
    assertEquals(BannerPlacement.BOTTOM_CENTER, options.placement());
  }

  @Test
  public void missingSettingsAreRejected() {
    assertThrows(IllegalStateException.class, () -> BannerOptions.builder().build());
  }

  @Test
  public void nullWidthIsRejected() {
    assertThrows(
        NullPointerException.class,
        () -> BannerOptions.builder().setPlacement(BannerPlacement.TOP_LEFT).setWidth(null));
  }

  @Test
  public void invalidFractionsAreRejected() {
    for (double value : new double[] {-1, 0, 1.1, Double.NaN}) {
      assertThrows(IllegalArgumentException.class, () -> BannerWidth.fraction(value));
    }
  }

  @Test
  public void nonPositiveWidthIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> BannerWidth.dp(0));
  }
}
