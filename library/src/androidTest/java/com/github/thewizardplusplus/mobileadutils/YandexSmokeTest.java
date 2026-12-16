package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.github.thewizardplusplus.mobileadutils.events.AdClicked;
import com.github.thewizardplusplus.mobileadutils.events.AdDismissed;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.AdShown;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Verifies the asynchronous SDK callback on an Android emulator. */
@RunWith(AndroidJUnit4.class)
public final class YandexSmokeTest {
  @Test
  public void realSdkInitializesLoadsShowsAndDismissesTestInterstitial()
      throws InterruptedException {
    TestSubscriber<SdkInitialized> initialized = new TestSubscriber<>();
    AtomicReference<AdsPlugin> instance = new AtomicReference<>();
    CompositeDisposable subscriptions = new CompositeDisposable();
    try (ActivityScenario<SmokeActivity> scenario = ActivityScenario.launch(SmokeActivity.class)) {
      scenario.onActivity(
          activity -> {
            AdsPlugin plugin = new AdsPlugin(PluginOptions.builder().setContext(activity).build());
            instance.set(plugin);
            plugin.events().ofType(SdkInitialized.class).take(1).subscribe(initialized);
            plugin.initialize(
                PrivacyOptions.builder()
                    .setUserConsent(ConsentStatus.DENIED)
                    .setAgeRestricted(false)
                    .setLocationTracking(false)
                    .build());
          });
      initialized.awaitDone(60, TimeUnit.SECONDS).assertValueCount(1).assertComplete();
      AtomicReference<FullscreenHandle> interstitial = new AtomicReference<>();
      BlockingQueue<AdEvent> events = new LinkedBlockingQueue<>();
      scenario.onActivity(
          activity -> {
            FullscreenHandle handle = instance.get().createInterstitial();
            interstitial.set(handle);
            subscriptions.add(
                handle
                    .events()
                    .filter(event -> !(event instanceof AdClicked || event instanceof AdImpression))
                    .take(3)
                    .subscribe(events::add));
            handle.load(AdRequest.builder().setAdUnitId("demo-interstitial-yandex").build());
          });
      AdEvent loaded = events.poll(90, TimeUnit.SECONDS);
      assertTrue("Expected AdLoaded, received " + loaded, loaded instanceof AdLoaded);
      Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
      Instrumentation.ActivityMonitor monitor =
          instrumentation.addMonitor("com.yandex.mobile.ads.common.AdActivity", null, false);
      try {
        scenario.onActivity(activity -> interstitial.get().show());
        AdEvent shown = events.poll(30, TimeUnit.SECONDS);
        assertTrue("Expected AdShown, received " + shown, shown instanceof AdShown);
        Activity adScreen = monitor.waitForActivityWithTimeout(TimeUnit.SECONDS.toMillis(30));
        assertNotNull("Yandex did not open the interstitial activity", adScreen);
        // Close the real SDK screen through Android, independent of the served creative's UI.
        instrumentation.runOnMainSync(adScreen::finish);
        AdEvent dismissed = events.poll(30, TimeUnit.SECONDS);
        assertTrue("Expected AdDismissed, received " + dismissed, dismissed instanceof AdDismissed);
      } finally {
        instrumentation.removeMonitor(monitor);
      }
      scenario.onActivity(activity -> interstitial.get().destroy());
    } finally {
      subscriptions.dispose();
    }
  }
}
