package com.github.thewizardplusplus.mobileadutils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.github.thewizardplusplus.mobileadutils.events.AdClicked;
import com.github.thewizardplusplus.mobileadutils.events.AdDismissed;
import com.github.thewizardplusplus.mobileadutils.events.AdImpression;
import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.AdShown;
import com.github.thewizardplusplus.mobileadutils.events.BannerCreated;
import com.github.thewizardplusplus.mobileadutils.events.RewardEarned;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Exercises all three ad formats with Yandex demo units on an Android emulator. */
@RunWith(AndroidJUnit4.class)
public final class YandexSmokeTest {
  private final CompositeDisposable subscriptions = new CompositeDisposable();
  private final BlockingQueue<AdEvent> transitions = new LinkedBlockingQueue<>();
  private final List<AdEvent> observed = new CopyOnWriteArrayList<>();
  private ActivityScenario<SmokeActivity> scenario;
  private AdsPlugin plugin;
  private FullscreenHandle fullscreen;
  private BannerHandle banner;
  private ViewGroup container;
  private View first;
  private View second;

  private void record(AdEvent event) {
    observed.add(event);
    if (!(event instanceof AdClicked || event instanceof AdImpression)) {
      transitions.add(event);
    }
  }

  private void expect(Class<? extends AdEvent> type, int seconds) throws InterruptedException {
    AdEvent next = transitions.poll(seconds, TimeUnit.SECONDS);
    assertTrue(
        "Expected " + type.getSimpleName() + ", observed " + observed, type.isInstance(next));
  }

  /** Starts a fresh host and waits for the real SDK before creating any handles. */
  @Before
  public void initialize() throws InterruptedException {
    scenario = ActivityScenario.launch(SmokeActivity.class);
    scenario.onActivity(
        activity -> {
          plugin = new AdsPlugin(PluginOptions.builder().setContext(activity).build());
          subscriptions.add(plugin.events().take(1).subscribe(this::record));
          plugin.initialize(
              PrivacyOptions.builder()
                  .setUserConsent(ConsentStatus.DENIED)
                  .setAgeRestricted(false)
                  .setLocationTracking(false)
                  .build());
        });
    expect(SdkInitialized.class, 60);
  }

  /** Stops event collection and releases the host even after a timeout. */
  @After
  public void close() {
    subscriptions.dispose();
    if (scenario != null) {
      scenario.close();
    }
  }

  @Test
  public void realSdkInitializesLoadsShowsAndDismissesTestInterstitial()
      throws InterruptedException {
    showFullscreen(false);
  }

  @Test
  public void rewardedDemoOnlyCountsConfirmationBeforeDismissal() throws InterruptedException {
    showFullscreen(true);
  }

  private void showFullscreen(boolean rewarded) throws InterruptedException {
    scenario.onActivity(
        activity -> {
          fullscreen = rewarded ? plugin.createRewarded() : plugin.createInterstitial();
          subscriptions.add(fullscreen.events().subscribe(this::record));
          String unit = rewarded ? "demo-rewarded-yandex" : "demo-interstitial-yandex";
          fullscreen.load(AdRequest.builder().setAdUnitId(unit).build());
        });
    expect(AdLoaded.class, 90);
    Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    Instrumentation.ActivityMonitor monitor =
        instrumentation.addMonitor("com.yandex.mobile.ads.common.AdActivity", null, false);
    try {
      scenario.onActivity(activity -> fullscreen.show());
      expect(AdShown.class, 30);
      Activity screen = monitor.waitForActivityWithTimeout(TimeUnit.SECONDS.toMillis(30));
      assertNotNull("Missing Yandex activity, observed " + observed, screen);
      // Give the creative time to confirm a reward or dismiss itself.
      AdEvent result = rewarded ? transitions.poll(60, TimeUnit.SECONDS) : null;
      boolean confirmed = result instanceof RewardEarned;
      if (!(result instanceof AdDismissed)) {
        assertTrue("Unexpected transition, observed " + observed, result == null || confirmed);
        instrumentation.runOnMainSync(screen::finish);
        expect(AdDismissed.class, 30);
      }
      scenario.onActivity(activity -> fullscreen.destroy());
      instrumentation.waitForIdleSync();
      long rewards = observed.stream().filter(RewardEarned.class::isInstance).count();
      assertEquals("Observed " + observed, confirmed ? 1 : 0, rewards);
      assertTrue("Unexpected trailing events, observed " + observed, transitions.isEmpty());
    } finally {
      instrumentation.removeMonitor(monitor);
    }
  }

  @Test
  public void stickyBannerLoadsHiddenAndPreservesHostChildren() throws InterruptedException {
    scenario.onActivity(
        activity -> {
          container = activity.findViewById(android.R.id.content);
          first = new View(activity);
          second = new View(activity);
          container.addView(first);
          container.addView(second);
          banner =
              plugin.createBanner(
                  BannerOptions.builder()
                      .setContainer(container)
                      .setWidth(BannerWidth.available())
                      .setPlacement(BannerPlacement.BOTTOM_CENTER)
                      .build());
          subscriptions.add(banner.events().subscribe(this::record));
        });
    try {
      expect(BannerCreated.class, 30);
      scenario.onActivity(
          activity -> {
            assertEquals("Observed " + observed, 3, container.getChildCount());
            assertEquals(
                "Observed " + observed, View.GONE, container.getChildAt(2).getVisibility());
            banner.load(AdRequest.builder().setAdUnitId("demo-banner-yandex").build());
          });
      expect(AdLoaded.class, 90);
      scenario.onActivity(
          activity -> {
            View view = container.getChildAt(2);
            assertEquals("Observed " + observed, View.GONE, view.getVisibility());
            banner.setVisible(true);
            assertEquals("Observed " + observed, View.VISIBLE, view.getVisibility());
            banner.setVisible(false);
            assertEquals("Observed " + observed, View.GONE, view.getVisibility());
          });
    } finally {
      scenario.onActivity(activity -> banner.destroy());
    }
    scenario.onActivity(
        activity -> {
          assertEquals("Observed " + observed, 2, container.getChildCount());
          assertSame("Observed " + observed, first, container.getChildAt(0));
          assertSame("Observed " + observed, second, container.getChildAt(1));
        });
  }
}
