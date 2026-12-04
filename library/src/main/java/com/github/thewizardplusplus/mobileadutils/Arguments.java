package com.github.thewizardplusplus.mobileadutils;

/** Validates required public API arguments. */
final class Arguments {
  private Arguments() {}

  static <T> T required(T value, String name) {
    if (value == null) {
      throw new IllegalArgumentException(name + " is required");
    }
    return value;
  }
}
