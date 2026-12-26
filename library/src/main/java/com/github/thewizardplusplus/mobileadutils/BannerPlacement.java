package com.github.thewizardplusplus.mobileadutils;

import android.annotation.SuppressLint;
import android.view.Gravity;

/** Physical alignment inside the selected banner container. */
@SuppressLint("RtlHardcoded") // LEFT and RIGHT are physical edges in both layout directions.
public enum BannerPlacement {
  TOP_LEFT(Gravity.TOP | Gravity.LEFT),
  TOP_CENTER(Gravity.TOP | Gravity.CENTER_HORIZONTAL),
  TOP_RIGHT(Gravity.TOP | Gravity.RIGHT),
  BOTTOM_LEFT(Gravity.BOTTOM | Gravity.LEFT),
  BOTTOM_CENTER(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL),
  BOTTOM_RIGHT(Gravity.BOTTOM | Gravity.RIGHT);

  final int gravity;

  BannerPlacement(int gravity) {
    this.gravity = gravity;
  }
}
