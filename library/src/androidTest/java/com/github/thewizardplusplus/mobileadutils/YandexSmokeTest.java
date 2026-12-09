package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.graphics.Rect;
import android.os.SystemClock;
import android.widget.ImageView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import com.github.thewizardplusplus.mobileadutils.events.AdDismissed;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.AdShown;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Verifies the asynchronous SDK callback on an Android emulator. */
@RunWith(AndroidJUnit4.class)
public final class YandexSmokeTest {
  @Test
  public void realSdkInitializesLoadsShowsAndDismissesTestInterstitial()
      throws InterruptedException, IOException {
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
      AdEvent loaded = events.poll(90, TimeUnit.SECONDS);
      assertTrue("Expected AdLoaded, received " + loaded, loaded instanceof AdLoaded);
      scenario.onActivity(activity -> interstitial.get().show());
      AdEvent shown = events.poll(30, TimeUnit.SECONDS);
      assertTrue("Expected AdShown, received " + shown, shown instanceof AdShown);

      UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
      Pattern closeLabel = Pattern.compile("close( ad)?|dismiss|закрыть", Pattern.CASE_INSENSITIVE);
      // Test creatives can expose their close control after a countdown.
      long deadline = SystemClock.elapsedRealtime() + TimeUnit.SECONDS.toMillis(60);
      AdEvent next;
      do {
        UiObject2 close =
            device.findObject(By.res(Pattern.compile(".*:id/monetization_ads_close")));
        if (close == null) {
          close = device.findObject(By.desc(closeLabel));
        }
        if (close == null) {
          close = device.findObject(By.text(closeLabel));
        }
        if (close == null) {
          // The paged demo uses an unlabeled image for both Skip and Close in its top bar.
          for (UiObject2 icon : device.findObjects(By.clazz(ImageView.class).clickable(true))) {
            Rect bounds = icon.getVisibleBounds();
            if (bounds.centerX() > device.getDisplayWidth() * 0.85
                && bounds.centerY() < device.getDisplayHeight() * 0.12) {
              close = icon;
              break;
            }
          }
        }
        if (close != null && close.isEnabled()) {
          close.click();
        } else {
          device.pressBack();
        }
        next = events.poll(2, TimeUnit.SECONDS);
      } while (next == null && SystemClock.elapsedRealtime() < deadline);
      if (!(next instanceof AdDismissed)) {
        String outputDir =
            InstrumentationRegistry.getArguments().getString("additionalTestOutputDir");
        if (outputDir != null) {
          device.takeScreenshot(new File(outputDir, "interstitial.png"));
        }
        ByteArrayOutputStream hierarchy = new ByteArrayOutputStream();
        device.dumpWindowHierarchy(hierarchy);
        fail(
            "Expected AdDismissed, received "
                + next
                + ". Window: "
                + hierarchy.toString(StandardCharsets.UTF_8.name()));
      }
      scenario.onActivity(activity -> interstitial.get().destroy());
    } finally {
      subscriptions.dispose();
    }
  }
}
