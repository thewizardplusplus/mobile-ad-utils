package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.events.BannerCreated;
import com.github.thewizardplusplus.mobileadutils.events.BannerCreationFailed;
import java.util.Optional;
import java.util.UUID;

/** Resolves the current window and attaches an unloaded banner on the main thread. */
final class BannerLayout {
  private BannerLayout() {}

  @NonNull
  static AdEvent create(
      @NonNull UUID id,
      @NonNull BannerOptions options,
      @NonNull Optional<Activity> activity,
      @NonNull SdkAdapter sdk) {
    if (!activity.isPresent()) {
      return BannerCreationFailed.create(id, BannerCreationError.NO_RESUMED_ACTIVITY);
    }
    Activity host = activity.get();
    ViewGroup container =
        options.container().orElseGet(() -> host.findViewById(android.R.id.content));
    if (container == null
        || !container.isAttachedToWindow()
        || container.getRootView() != host.getWindow().getDecorView()) {
      return BannerCreationFailed.create(id, BannerCreationError.UNUSABLE_CONTAINER);
    }
    Rect margins = remainingInsets(container);
    int available =
        container.getWidth()
            - container.getPaddingLeft()
            - container.getPaddingRight()
            - margins.left
            - margins.right;
    float density = container.getResources().getDisplayMetrics().density;
    int width;
    try {
      width = options.width().resolve(available, density);
    } catch (IllegalArgumentException invalidWidth) {
      return BannerCreationFailed.create(id, BannerCreationError.UNUSABLE_CONTAINER);
    }
    try {
      SdkAdapter.Banner banner = sdk.createBanner(host, width);
      attach(container, banner, options.placement(), margins);
      return BannerCreated.create(id, banner.size());
    } catch (RuntimeException failure) {
      return BannerCreationFailed.create(id, BannerCreationError.BANNER_CREATION_FAILED);
    }
  }

  private static void attach(
      @NonNull ViewGroup container,
      @NonNull SdkAdapter.Banner banner,
      @NonNull BannerPlacement placement,
      @NonNull Rect margins) {
    View view = banner.view();
    view.setVisibility(View.GONE);
    BannerSize size = banner.size();
    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(size.widthPx(), size.heightPx(), placement.gravity);
    boolean centered =
        (placement.gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL;
    if (container instanceof FrameLayout && (!centered || margins.left == margins.right)) {
      params.setMargins(margins.left, margins.top, margins.right, margins.bottom);
      container.addView(view, params);
    } else {
      FrameLayout frame = new FrameLayout(container.getContext());
      // Padding keeps the center aligned with the safe area even with asymmetric insets.
      frame.setPadding(margins.left, margins.top, margins.right, margins.bottom);
      frame.addView(view, params);
      frame.setVisibility(View.GONE);
      container.addView(
          frame, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }
  }

  // Only the part of a system bar still overlapping the padded content needs a margin.
  @NonNull
  private static Rect remainingInsets(@NonNull ViewGroup container) {
    View root = container.getRootView();

    int[] location = new int[2];
    container.getLocationInWindow(location);
    Rect content =
        new Rect(
            location[0] + container.getPaddingLeft(),
            location[1] + container.getPaddingTop(),
            location[0] + container.getWidth() - container.getPaddingRight(),
            location[1] + container.getHeight() - container.getPaddingBottom());
    return remainingInsets(content, root.getWidth(), root.getHeight(), systemBars(root));
  }

  @NonNull
  static Rect remainingInsets(@NonNull Rect content, int width, int height, @NonNull Rect bars) {
    return new Rect(
        Math.max(0, bars.left - content.left),
        Math.max(0, bars.top - content.top),
        Math.max(0, bars.right - (width - content.right)),
        Math.max(0, bars.bottom - (height - content.bottom)));
  }

  @SuppressWarnings("deprecation")
  @NonNull
  private static Rect systemBars(@NonNull View root) {
    WindowInsets insets = root.getRootWindowInsets();
    if (insets == null) {
      return new Rect();
    }
    if (Build.VERSION.SDK_INT >= 30) {
      var bars =
          insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
      return new Rect(bars.left, bars.top, bars.right, bars.bottom);
    }
    return new Rect(
        insets.getSystemWindowInsetLeft(),
        insets.getSystemWindowInsetTop(),
        insets.getSystemWindowInsetRight(),
        insets.getSystemWindowInsetBottom());
  }
}
