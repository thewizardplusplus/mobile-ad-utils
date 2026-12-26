package com.github.thewizardplusplus.mobileadutils;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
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
    Insets margins = remainingInsets(container);
    int availableWidth =
        container.getWidth()
            - container.getPaddingLeft()
            - container.getPaddingRight()
            - margins.left
            - margins.right;
    float density = container.getResources().getDisplayMetrics().density;
    int width;
    try {
      width = options.width().resolve(availableWidth, density);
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
      @NonNull Insets margins) {
    View view = banner.view();
    view.setVisibility(View.GONE);
    BannerSize size = banner.size();
    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(size.widthPx(), size.heightPx(), placement.gravity);
    boolean centered =
        (placement.gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL;
    // FrameLayout shifts a centered child by the full leftMargin - rightMargin difference.
    // Unequal insets shift the safe area center by only half that difference, so we use
    // padding on a wrapper to center the banner within the safe area.
    // https://android.googlesource.com/platform/frameworks/base/+/android-16.0.0_r1/core/java/android/widget/FrameLayout.java#303
    if (container instanceof FrameLayout && (!centered || margins.left == margins.right)) {
      params.setMargins(margins.left, margins.top, margins.right, margins.bottom);
      container.addView(view, params);
    } else {
      FrameLayout frame = new FrameLayout(container.getContext());
      frame.setPadding(margins.left, margins.top, margins.right, margins.bottom);
      frame.addView(view, params);
      frame.setVisibility(View.GONE);
      container.addView(
          frame, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }
  }

  // Only the part of a system bar still overlapping the padded content needs a margin.
  @NonNull
  private static Insets remainingInsets(@NonNull ViewGroup container) {
    WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(container);
    if (insets == null) {
      return Insets.NONE;
    }

    final Insets bars =
        insets.getInsets(
            WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
    final View root = container.getRootView();
    int[] location = new int[2];
    container.getLocationInWindow(location);

    int left = location[0] + container.getPaddingLeft();
    int top = location[1] + container.getPaddingTop();
    int right = location[0] + container.getWidth() - container.getPaddingRight();
    int bottom = location[1] + container.getHeight() - container.getPaddingBottom();
    return Insets.of(
        Math.max(0, bars.left - left),
        Math.max(0, bars.top - top),
        Math.max(0, bars.right - (root.getWidth() - right)),
        Math.max(0, bars.bottom - (root.getHeight() - bottom)));
  }
}
