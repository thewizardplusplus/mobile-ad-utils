package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Tracks resumed hosts on the main thread, including devices with multiple resumed activities. */
final class ResumedActivities implements Application.ActivityLifecycleCallbacks {
  private final List<WeakReference<Activity>> resumed = new ArrayList<>();

  @NonNull
  Optional<Activity> current(@NonNull Optional<Activity> preferred) {
    Optional<Activity> latest = Optional.empty();
    for (WeakReference<Activity> reference : resumed) {
      Activity activity = reference.get();
      if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
        latest = Optional.of(activity);
        if (latest.equals(preferred)) {
          return latest;
        }
      }
    }
    return latest;
  }

  @Override
  public void onActivityResumed(@NonNull Activity activity) {
    forget(activity);
    resumed.add(new WeakReference<>(activity));
  }

  @Override
  public void onActivityPaused(@NonNull Activity activity) {
    forget(activity);
  }

  @Override
  public void onActivityDestroyed(@NonNull Activity activity) {
    forget(activity);
  }

  private void forget(Activity activity) {
    resumed.removeIf(reference -> reference.get() == null || reference.get() == activity);
  }

  @Override
  public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {}

  @Override
  public void onActivityStarted(@NonNull Activity activity) {}

  @Override
  public void onActivityStopped(@NonNull Activity activity) {}

  @Override
  public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {}
}
