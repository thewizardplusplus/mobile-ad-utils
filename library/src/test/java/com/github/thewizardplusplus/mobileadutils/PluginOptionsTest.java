package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import android.app.Activity;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import io.reactivex.rxjava3.schedulers.TestScheduler;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** Verifies the context, host activity, and scheduler produced by the plugin options builder. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class PluginOptionsTest {
  private final Context context = ApplicationProvider.getApplicationContext();

  @Test
  public void allSettingsCaptureTheActivityAndScheduler() {
    try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
      TestScheduler scheduler = new TestScheduler();
      PluginOptions options =
          PluginOptions.builder().setContext(host.get()).setEventScheduler(scheduler).build();
      assertSame(context, options.applicationContext());
      assertSame(host.get(), options.hostActivityReference().get().get());
      assertSame(host.get(), options.hostActivity().get());
      assertSame(scheduler, options.eventScheduler().get());

      options.hostActivityReference().get().clear();
      assertFalse(options.hostActivity().isPresent());
    }
  }

  @Test
  public void requiredSettingsAloneUseTheApplicationContext() {
    PluginOptions options = PluginOptions.builder().setContext(context).build();
    assertSame(context, options.applicationContext());
    assertFalse(options.hostActivityReference().isPresent());
    assertFalse(options.hostActivity().isPresent());
    assertFalse(options.eventScheduler().isPresent());
  }

  @Test
  public void emptyBuilderRejectsMissingContext() {
    assertThrows(IllegalStateException.class, () -> PluginOptions.builder().build());
  }

  @Test
  public void nullSchedulerIsRejected() {
    PluginOptions.Builder builder = PluginOptions.builder().setContext(context);
    assertThrows(NullPointerException.class, () -> builder.setEventScheduler(null));
  }
}
