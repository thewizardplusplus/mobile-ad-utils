package com.github.thewizardplusplus.mobileadutils;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Verifies the asynchronous SDK callback on an Android emulator. */
@RunWith(AndroidJUnit4.class)
public final class YandexSmokeTest {
  @Test
  public void realSdkPublishesInitialization() {
    TestSubscriber<SdkInitialized> initialized = new TestSubscriber<>();
    try (ActivityScenario<SmokeActivity> scenario = ActivityScenario.launch(SmokeActivity.class)) {
      scenario.onActivity(
          activity -> {
            AdsPlugin plugin = new AdsPlugin(PluginOptions.builder().setContext(activity).build());
            plugin.events().ofType(SdkInitialized.class).take(1).subscribe(initialized);
            plugin.initialize(
                PrivacyOptions.builder()
                    .setUserConsent(ConsentStatus.DENIED)
                    .setAgeRestricted(false)
                    .setLocationTracking(false)
                    .build());
          });
      initialized.awaitDone(60, TimeUnit.SECONDS).assertValueCount(1).assertComplete();
    }
  }
}
