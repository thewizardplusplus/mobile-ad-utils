package com.github.thewizardplusplus.mobileadutils;

import com.google.auto.value.AutoValue;

/** Privacy settings supplied before SDK initialization. */
@AutoValue
public abstract class PrivacyOptions {
  /** Returns a builder requiring all three privacy settings. */
  public static Builder builder() {
    return new AutoValue_PrivacyOptions.Builder();
  }

  /** Returns the consent status supplied by the host. */
  public abstract ConsentStatus userConsent();

  /** Returns whether child-user restrictions are enabled. */
  public abstract boolean ageRestricted();

  /** Returns whether the host allows location tracking. */
  public abstract boolean locationTracking();

  /** Builds an immutable snapshot of the host's choices. */
  @AutoValue.Builder
  public abstract static class Builder {
    /** Sets the consent status determined by the host. */
    public final Builder setUserConsent(ConsentStatus consent) {
      return userConsent(Arguments.required(consent, "userConsent"));
    }

    abstract Builder userConsent(ConsentStatus consent);

    /** Sets whether the SDK should apply child-user restrictions. */
    public final Builder setAgeRestricted(boolean restricted) {
      return ageRestricted(restricted);
    }

    abstract Builder ageRestricted(boolean restricted);

    /** Sets whether the SDK may use location tracking. */
    public final Builder setLocationTracking(boolean enabled) {
      return locationTracking(enabled);
    }

    abstract Builder locationTracking(boolean enabled);

    /** Builds a snapshot after all privacy settings have been supplied. */
    public abstract PrivacyOptions build();
  }
}
