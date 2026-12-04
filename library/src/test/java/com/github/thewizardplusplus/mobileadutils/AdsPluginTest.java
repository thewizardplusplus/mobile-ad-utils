package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import androidx.test.core.app.ApplicationProvider;
import io.reactivex.rxjava3.schedulers.Schedulers;
import io.reactivex.rxjava3.schedulers.TestScheduler;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** Exercises initialization through the plugin event stream. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class AdsPluginTest {
  private final Context context = ApplicationProvider.getApplicationContext();
  private final PrivacyOptions privacy =
      PrivacyOptions.builder()
          .setUserConsent(ConsentStatus.GRANTED)
          .setAgeRestricted(false)
          .setLocationTracking(false)
          .build();

  @Test
  public void callbackPublishesOnceAndReplaysOnEachSelectedScheduler() {
    TestScheduler scheduler = new TestScheduler();
    PluginOptions options =
        PluginOptions.builder().setContext(context).setEventScheduler(scheduler).build();
    List<Runnable> callbacks = new ArrayList<>();
    AdsPlugin plugin =
        new AdsPlugin(
            options,
            (sdkContext, settings, callback) -> {
              assertSame(context, sdkContext);
              assertEquals(privacy, settings);
              callbacks.add(callback);
            });
    PrivacyOptions different =
        PrivacyOptions.builder()
            .setUserConsent(ConsentStatus.DENIED)
            .setAgeRestricted(false)
            .setLocationTracking(false)
            .build();
    final TestSubscriber<AdEvent> early = plugin.events().test();
    plugin.initialize(privacy);
    plugin.initialize(privacy);
    assertThrows(IllegalStateException.class, () -> plugin.initialize(different));
    scheduler.triggerActions();
    early.assertNoValues();
    assertEquals(1, callbacks.size());
    callbacks.get(0).run();
    callbacks.get(0).run();
    plugin.initialize(privacy);
    assertThrows(IllegalStateException.class, () -> plugin.initialize(different));
    assertEquals(1, callbacks.size());
    early.assertNoValues();
    TestSubscriber<SdkInitialized> late =
        plugin.events(Schedulers.trampoline()).ofType(SdkInitialized.class).test();
    late.assertValueCount(1).assertNoErrors().assertNotComplete();
    scheduler.triggerActions();
    early.assertValueCount(1).assertNoErrors().assertNotComplete();
    assertEquals(early.values().get(0).eventId(), late.values().get(0).eventId());
    assertFalse(late.values().get(0).adInstanceId().isPresent());
  }

  @Test
  public void activityOptionsUseTheApplicationContext() {
    try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
      PluginOptions options = PluginOptions.builder().setContext(host.get()).build();
      assertSame(context, options.applicationContext());
      assertSame(host.get(), options.hostActivity().get());
      options.hostActivityReference().get().clear();
      assertFalse(options.hostActivity().isPresent());
    }
  }

  @Test
  public void applicationContextHasNoHostActivity() {
    PluginOptions options = PluginOptions.builder().setContext(context).build();
    assertFalse(options.hostActivity().isPresent());
  }

  @Test
  public void publicApiRejectsNullArguments() {
    assertThrows(NullPointerException.class, () -> new AdsPlugin(null));
    AdsPlugin plugin = new AdsPlugin(PluginOptions.builder().setContext(context).build());
    assertThrows(NullPointerException.class, () -> plugin.initialize(null));
    assertThrows(NullPointerException.class, () -> plugin.events(null));
  }

  @Test
  public void commandsRejectCallsFromWorkerThreads() throws Exception {
    PluginOptions options = PluginOptions.builder().setContext(context).build();
    AdsPlugin plugin = new AdsPlugin(options);
    FutureTask<Void> worker =
        new FutureTask<>(
            () -> {
              assertThrows(IllegalStateException.class, () -> new AdsPlugin(options));
              assertThrows(IllegalStateException.class, () -> plugin.initialize(privacy));
              plugin.events(Schedulers.trampoline()).test().assertNoValues().cancel();
              return null;
            });
    new Thread(worker).start();
    worker.get();
  }

  @Test
  public void publicConstructorCompletesOnMainLoop() {
    assertThrows(IllegalStateException.class, () -> PluginOptions.builder().build());
    AdsPlugin plugin = new AdsPlugin(PluginOptions.builder().setContext(context).build());
    TestSubscriber<AdEvent> subscriber = plugin.events().test();
    plugin.initialize(privacy);
    subscriber.assertNoValues();
    shadowOf(Looper.getMainLooper()).idle();
    subscriber.assertValue(SdkInitialized.class::isInstance);
    plugin.events(Schedulers.trampoline()).test().assertValue(subscriber.values().get(0));
  }
}
