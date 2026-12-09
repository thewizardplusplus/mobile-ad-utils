package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.KeyEvent;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.github.thewizardplusplus.mobileadutils.events.AdDismissed;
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
            subscriptions.add(handle.events().take(3).subscribe(events::add));
            handle.load(AdRequest.builder().setAdUnitId("demo-interstitial-yandex").build());
          });
      assertTrue(events.poll(90, TimeUnit.SECONDS) instanceof AdLoaded);
      scenario.onActivity(activity -> interstitial.get().show());
      assertTrue(events.poll(30, TimeUnit.SECONDS) instanceof AdShown);

      // Some test creatives enable Back only after their close countdown.
      long deadline = SystemClock.elapsedRealtime() + TimeUnit.SECONDS.toMillis(60);
      AdEvent next;
      do {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
        next = events.poll(2, TimeUnit.SECONDS);
      } while (next == null && SystemClock.elapsedRealtime() < deadline);
      assertTrue(next instanceof AdDismissed);
      scenario.onActivity(activity -> interstitial.get().destroy());
    } finally {
      subscriptions.dispose();
    }
  }
}
