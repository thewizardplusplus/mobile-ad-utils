package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.content.Context;
import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import io.reactivex.rxjava3.core.Scheduler;
import java.lang.ref.WeakReference;
import java.util.Objects;
import java.util.Optional;

/** Context and event delivery configuration for one plugin instance. */
@AutoValue
public abstract class PluginOptions {
  /** Returns a builder that requires a context. */
  @NonNull
  public static Builder builder() {
    return new AutoValue_PluginOptions.Builder();
  }

  /** Returns the application context used to initialize the SDK. */
  @NonNull
  public abstract Context applicationContext();

  @NonNull
  abstract Optional<WeakReference<Activity>> hostActivityReference();

  /**
   * Returns the activity supplied to the builder while its weak reference is live, or an empty
   * value otherwise. The activity may be in any lifecycle state.
   */
  @NonNull
  public Optional<Activity> hostActivity() {
    return hostActivityReference().map(WeakReference::get);
  }

  /** Returns the configured scheduler, if supplied. */
  @NonNull
  public abstract Optional<Scheduler> eventScheduler();

  /** Builds an immutable plugin configuration. */
  @AutoValue.Builder
  public abstract static class Builder {
    /** Uses the application context and keeps only a weak reference to an activity host. */
    @NonNull
    public Builder setContext(@NonNull Context context) {
      Objects.requireNonNull(context, "context");
      setApplicationContext(context.getApplicationContext());
      return setHostActivityReference(
          context instanceof Activity activity
              ? Optional.of(new WeakReference<>(activity))
              : Optional.empty());
    }

    @NonNull
    abstract Builder setApplicationContext(@NonNull Context context);

    @NonNull
    abstract Builder setHostActivityReference(@NonNull Optional<WeakReference<Activity>> host);

    /** Selects the scheduler used by the default event stream. */
    @NonNull
    public abstract Builder setEventScheduler(@NonNull Scheduler scheduler);

    /** Builds the options after a context has been supplied. */
    @NonNull
    public abstract PluginOptions build();
  }
}
