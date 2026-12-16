package com.github.thewizardplusplus.mobileadutils;

import android.app.Application;
import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.RestrictTo;
import androidx.startup.Initializer;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Registers lifecycle observation before the first host activity resumes. */
@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class ActivityTrackingInitializer implements Initializer<ResumedActivities> {
  @Override
  @NonNull
  public ResumedActivities create(@NonNull Context context) {
    Objects.requireNonNull(context, "context");
    ResumedActivities tracker = new ResumedActivities();
    ((Application) context.getApplicationContext()).registerActivityLifecycleCallbacks(tracker);
    return tracker;
  }

  @Override
  @NonNull
  public List<Class<? extends Initializer<?>>> dependencies() {
    return Collections.emptyList();
  }
}
