package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import androidx.test.core.app.ApplicationProvider;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import com.github.thewizardplusplus.mobileadutils.events.UnexpectedSdkCallback;
import io.reactivex.rxjava3.schedulers.Schedulers;
import io.reactivex.rxjava3.schedulers.TestScheduler;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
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
    TestSubscriber<AdEvent> late = plugin.events(Schedulers.trampoline()).test();
    late.assertValueCount(2)
        .assertNoErrors()
        .assertNotComplete()
        .assertValueAt(0, SdkInitialized.class::isInstance)
        .assertValueAt(1, UnexpectedSdkCallback.class::isInstance);
    UnexpectedSdkCallback diagnostic = (UnexpectedSdkCallback) late.values().get(1);
    assertEquals("onInitialized", diagnostic.callbackName());
    assertFalse(diagnostic.adInstanceId().isPresent());
    assertFalse(diagnostic.operationId().isPresent());
    assertFalse(late.values().get(0).adInstanceId().isPresent());
    assertNotEquals(late.values().get(0).eventId(), diagnostic.eventId());
    scheduler.triggerActions();
    early.assertValues(late.values().get(0), diagnostic).assertNoErrors().assertNotComplete();
  }

  @Test
  public void concurrentCallbacksPublishSuccessBeforeTheDiagnostic() throws Exception {
    PluginOptions options = PluginOptions.builder().setContext(context).build();
    List<Runnable> callbacks = new ArrayList<>();
    AdsPlugin plugin =
        new AdsPlugin(options, (sdkContext, settings, callback) -> callbacks.add(callback));
    plugin.initialize(privacy);
    Runnable callback = callbacks.get(0);
    CyclicBarrier start = new CyclicBarrier(2);
    FutureTask<Void> worker =
        new FutureTask<>(
            () -> {
              start.await(5, TimeUnit.SECONDS);
              callback.run();
              return null;
            });
    new Thread(worker).start();
    start.await(5, TimeUnit.SECONDS);
    callback.run();
    worker.get(5, TimeUnit.SECONDS);
    plugin
        .events(Schedulers.trampoline())
        .test()
        .assertValueCount(2)
        .assertValueAt(0, SdkInitialized.class::isInstance)
        .assertValueAt(1, UnexpectedSdkCallback.class::isInstance)
        .assertNoErrors()
        .assertNotComplete();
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
              assertEquals(
                  "AdsPlugin() must be called on the Android main thread",
                  assertThrows(IllegalStateException.class, () -> new AdsPlugin(options))
                      .getMessage());
              assertEquals(
                  "AdsPlugin.initialize() must be called on the Android main thread",
                  assertThrows(IllegalStateException.class, () -> plugin.initialize(privacy))
                      .getMessage());
              plugin.events(Schedulers.trampoline()).test().assertNoValues().cancel();
              return null;
            });
    new Thread(worker).start();
    worker.get();
  }

  @Test
  public void publicConstructorCompletesOnMainLoop() {
    AdsPlugin plugin = new AdsPlugin(PluginOptions.builder().setContext(context).build());
    TestSubscriber<AdEvent> subscriber = plugin.events().test();
    plugin.initialize(privacy);
    subscriber.assertNoValues();
    shadowOf(Looper.getMainLooper()).idle();
    subscriber.assertValue(SdkInitialized.class::isInstance);
    plugin.events(Schedulers.trampoline()).test().assertValue(subscriber.values().get(0));
  }
}
