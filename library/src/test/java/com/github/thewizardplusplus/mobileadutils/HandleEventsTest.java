package com.github.thewizardplusplus.mobileadutils;

import com.github.thewizardplusplus.mobileadutils.events.AdLoaded;
import com.github.thewizardplusplus.mobileadutils.events.SdkInitialized;
import io.reactivex.rxjava3.processors.ReplayProcessor;
import io.reactivex.rxjava3.schedulers.TestScheduler;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import org.junit.Test;

/** Checks delivery from the shared plugin history. */
public final class HandleEventsTest {
  private final ReplayProcessor<AdEvent> source = ReplayProcessor.create();
  private final TestScheduler scheduler = new TestScheduler();
  private final HandleEvents handle = new HandleEvents(source, scheduler);

  @Test
  public void explicitSchedulerBypassesDefaultForReplayAndLiveEvents() {
    TestScheduler explicit = new TestScheduler();
    AdEvent first = AdLoaded.create(handle.id());
    handle.publish(first);
    final TestSubscriber<AdEvent> defaults = handle.events().test();
    TestSubscriber<AdEvent> custom = handle.events(explicit).test();
    AdEvent second = AdLoaded.create(handle.id());
    handle.publish(second);

    custom.assertNoValues();
    explicit.triggerActions();
    custom.assertValues(first, second);
    defaults.assertNoValues();
    scheduler.triggerActions();
    defaults.assertValues(first, second);
  }

  @Test
  public void liveAndLateSubscribersSeeOnlyTheirHandleInPublicationOrder() {
    HandleEvents other = new HandleEvents(source, scheduler);
    final TestSubscriber<AdEvent> live = handle.events().test();
    AdEvent initialized = SdkInitialized.create();
    AdEvent first = AdLoaded.create(handle.id());
    AdEvent unrelated = AdLoaded.create(other.id());
    final AdEvent second = AdLoaded.create(handle.id());
    source.onNext(initialized);
    handle.publish(first);
    other.publish(unrelated);
    handle.publish(second);

    final TestSubscriber<AdEvent> late = handle.events().test();
    scheduler.triggerActions();
    source.test().assertValues(initialized, first, unrelated, second);
    live.assertValues(first, second);
    late.assertValues(first, second);
  }
}
