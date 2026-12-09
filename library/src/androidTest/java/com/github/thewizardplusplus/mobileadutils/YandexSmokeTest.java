package com.github.thewizardplusplus.mobileadutils;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Verifies the asynchronous SDK callback on an Android emulator. */
@RunWith(AndroidJUnit4.class)
public final class YandexSmokeTest {
  @Test
  public void realSdkInitializesAndLoadsTestInterstitial() {
    TestSubscriber<SdkInitialized> initialized = new TestSubscriber<>();
    AtomicReference<AdsPlugin> instance = new AtomicReference<>();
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
      TestSubscriber<AdEvent> load = new TestSubscriber<>();
      scenario.onActivity(
          activity -> {
            FullscreenHandle handle = instance.get().createInterstitial();
            handle.events().take(1).subscribe(load);
            handle.load(AdRequest.builder().setAdUnitId("demo-interstitial-yandex").build());
          });
      load.awaitDone(90, TimeUnit.SECONDS).assertValue(AdLoaded.class::isInstance).assertComplete();
    }
  }
}
