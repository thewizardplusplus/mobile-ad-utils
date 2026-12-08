package com.github.thewizardplusplus.mobileadutils;

import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;

/** Privacy settings supplied before SDK initialization. */
@AutoValue
public abstract class PrivacyOptions {
  /** Returns a builder requiring all three privacy settings. */
  @NonNull
  public static Builder builder() {
    return new AutoValue_PrivacyOptions.Builder();
  }

  /** Returns the consent status supplied by the host. */
  @NonNull
  public abstract ConsentStatus userConsent();

  /** Returns whether child-user restrictions are enabled. */
  public abstract boolean ageRestricted();

  /** Returns whether the host allows location tracking. */
  public abstract boolean locationTracking();

  /** Builds an immutable snapshot of the host's choices. */
  @AutoValue.Builder
  public abstract static class Builder {
    /** Sets the consent status determined by the host. */
    @NonNull
    public abstract Builder setUserConsent(@NonNull ConsentStatus consent);

    /** Sets whether the SDK should apply child-user restrictions. */
    @NonNull
    public abstract Builder setAgeRestricted(boolean restricted);

    /** Sets whether the SDK may use location tracking. */
    @NonNull
    public abstract Builder setLocationTracking(boolean enabled);

    /** Builds a snapshot after all privacy settings have been supplied. */
    @NonNull
    public abstract PrivacyOptions build();
  }
}
