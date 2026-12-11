package com.github.thewizardplusplus.mobileadutils;

import android.location.Location;
import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Immutable snapshot of targeting supplied by the host. */
@AutoValue
public abstract class AdTargeting {
  /** Starts an empty targeting builder. */
  @NonNull
  public static Builder builder() {
    return new AutoValue_AdTargeting.Builder();
  }

  /** Returns the optional age. */
  @NonNull
  public abstract Optional<Integer> age();

  /** Returns the optional gender. */
  @NonNull
  public abstract Optional<Gender> gender();

  /** Returns the optional contextQuery. */
  @NonNull
  public abstract Optional<String> contextQuery();

  /** Returns the optional contextTags. */
  @NonNull
  public abstract Optional<List<String>> contextTags();

  /** Returns the optional location. */
  @NonNull
  public Optional<Location> location() {
    return storedLocation().map(Location::new);
  }

  @NonNull
  abstract Optional<Location> storedLocation();

  /** Collects optional targeting values. */
  @AutoValue.Builder
  public abstract static class Builder {
    /** Sets the optional age. */
    @NonNull
    public abstract Builder setAge(@NonNull Integer value);

    /** Sets the optional gender. */
    @NonNull
    public abstract Builder setGender(@NonNull Gender value);

    /** Sets the optional contextQuery. */
    @NonNull
    public abstract Builder setContextQuery(@NonNull String value);

    /** Sets the optional contextTags. */
    @NonNull
    public Builder setContextTags(@NonNull List<String> value) {
      Objects.requireNonNull(value, "value");
      return setContextTags(Optional.of(Collections.unmodifiableList(new ArrayList<>(value))));
    }

    @NonNull
    abstract Builder setContextTags(@NonNull Optional<List<String>> value);

    /** Sets the optional location. */
    @NonNull
    public Builder setLocation(@NonNull Location value) {
      Objects.requireNonNull(value, "value");
      return setStoredLocation(new Location(value));
    }

    @NonNull
    abstract Builder setStoredLocation(@NonNull Location value);

    /** Builds the targeting snapshot. */
    @NonNull
    public abstract AdTargeting build();
  }
}
