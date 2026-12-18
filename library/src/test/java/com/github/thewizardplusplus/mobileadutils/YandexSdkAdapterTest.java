package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.location.Location;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Checks the requests passed to the Yandex SDK without loading network ads. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class YandexSdkAdapterTest {
  @Test
  public void absentTargetingLeavesSdkRequestUntargeted() {
    AdRequest request = AdRequest.builder().setAdUnitId("unit").build();
    var sdkRequest = YandexSdkAdapter.toSdkRequest(request);
    assertEquals("unit", sdkRequest.getAdUnitId());
    assertNull(sdkRequest.getTargeting());
  }

  @Test
  public void partialTargetingLeavesOtherSdkFieldsUnset() {
    AdTargeting targeting = AdTargeting.builder().setGender(Gender.MALE).build();
    AdRequest request = AdRequest.builder().setAdUnitId("unit").setTargeting(targeting).build();
    var sdkTargeting = YandexSdkAdapter.toSdkRequest(request).getTargeting();
    assertEquals("male", sdkTargeting.getGender());
    assertNull(sdkTargeting.getAge());
    assertNull(sdkTargeting.getContextQuery());
    assertNull(sdkTargeting.getContextTags());
    assertNull(sdkTargeting.getLocation());
  }

  @Test
  public void fullTargetingPreservesValuesInSdkRequest() {
    Location location = new Location("gps");
    location.setLatitude(12);
    location.setLongitude(34);
    AdTargeting targeting =
        AdTargeting.builder()
            .setAge(25)
            .setGender(Gender.FEMALE)
            .setContextQuery("shoes")
            .setContextTags(List.of("sports", "running"))
            .setLocation(location)
            .build();
    AdRequest request = AdRequest.builder().setAdUnitId("unit").setTargeting(targeting).build();
    var sdkTargeting = YandexSdkAdapter.toSdkRequest(request).getTargeting();
    assertEquals("25", sdkTargeting.getAge());
    assertEquals("female", sdkTargeting.getGender());
    assertEquals("shoes", sdkTargeting.getContextQuery());
    assertEquals(List.of("sports", "running"), sdkTargeting.getContextTags());
    assertEquals(12, sdkTargeting.getLocation().getLatitude(), 0);
    assertEquals(34, sdkTargeting.getLocation().getLongitude(), 0);
  }
}
