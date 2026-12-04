package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import com.google.auto.value.AutoValue;
import io.reactivex.rxjava3.core.Scheduler;
import java.lang.ref.WeakReference;
import java.util.Optional;

/** Context and event delivery configuration for one plugin instance. */
@AutoValue
public abstract class PluginOptions {
  /** Returns a builder that requires a context. */
  public static Builder builder() {
    return new AutoValue_PluginOptions.Builder();
  }

  /** Returns the application context used to initialize the SDK. */
  public abstract Context applicationContext();

  abstract Optional<WeakReference<Activity>> hostActivity();

  /** Returns the configured scheduler, if supplied. */
  public abstract Optional<Scheduler> eventScheduler();

  /** Builds an immutable plugin configuration. */
  @AutoValue.Builder
  public abstract static class Builder {
    /** Uses the application context and keeps only a weak reference to an activity host. */
    public final Builder setContext(Context context) {
      Arguments.required(context, "context");
      setHostActivity(
          context instanceof Activity activity
              ? Optional.of(new WeakReference<>(activity))
              : Optional.empty());
      return setApplicationContext(
          Arguments.required(context.getApplicationContext(), "application context"));
    }

    abstract Builder setApplicationContext(Context context);

    abstract Builder setHostActivity(Optional<WeakReference<Activity>> host);

    /** Selects the scheduler used by the default event stream. */
    public final Builder setEventScheduler(Scheduler scheduler) {
      return setEventScheduler(Optional.of(Arguments.required(scheduler, "scheduler")));
    }

    abstract Builder setEventScheduler(Optional<Scheduler> scheduler);

    /** Builds the options after a context has been supplied. */
    public abstract PluginOptions build();
  }
}
