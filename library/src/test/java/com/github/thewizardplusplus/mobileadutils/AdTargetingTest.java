package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import android.location.Location;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Verifies that targeting snapshots isolate mutable host inputs. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class AdTargetingTest {
  @Test
  public void suppliedFieldsAreSnapshotted() {
    Location location = new Location("gps");
    location.setLatitude(12);
    List<String> tags = new ArrayList<>(List.of("sports"));
    AdTargeting targeting =
        AdTargeting.builder()
            .setAge(25)
            .setGender(Gender.FEMALE)
            .setContextQuery("shoes")
            .setContextTags(tags)
            .setLocation(location)
            .build();
    tags.clear();
    location.setLatitude(0);
    targeting.location().get().setLatitude(0);
    assertEquals(Optional.of(25), targeting.age());
    assertEquals(Optional.of(Gender.FEMALE), targeting.gender());
    assertEquals(Optional.of("shoes"), targeting.contextQuery());
    assertEquals(Optional.of(List.of("sports")), targeting.contextTags());
    assertEquals(12, targeting.location().get().getLatitude(), 0);
  }

  @Test
  public void omittedFieldsDefaultToEmpty() {
    AdTargeting targeting = AdTargeting.builder().build();
    assertEquals(Optional.empty(), targeting.age());
    assertEquals(Optional.empty(), targeting.gender());
    assertEquals(Optional.empty(), targeting.contextQuery());
    assertEquals(Optional.empty(), targeting.contextTags());
    assertEquals(Optional.empty(), targeting.location());
  }

  @Test
  public void nullGenderIsRejected() {
    assertThrows(NullPointerException.class, () -> AdTargeting.builder().setGender(null));
  }
}
