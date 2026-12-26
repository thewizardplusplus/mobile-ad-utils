package com.github.thewizardplusplus.mobileadutils;

import android.view.ViewGroup;
import androidx.annotation.NonNull;
import com.google.auto.value.AutoValue;
import java.util.Optional;

/** Layout settings for a sticky banner. */
@AutoValue
public abstract class BannerOptions {
  /** Starts a new banner configuration. */
  @NonNull
  public static Builder builder() {
    return new AutoValue_BannerOptions.Builder();
  }

  /** Returns the requested width. */
  @NonNull
  public abstract BannerWidth width();

  /** Returns the alignment within the host. */
  @NonNull
  public abstract BannerPlacement placement();

  /** Returns the explicit host, if supplied. */
  @NonNull
  public abstract Optional<ViewGroup> container();

  /** Configures a banner before creation. */
  @AutoValue.Builder
  public abstract static class Builder {
    /** Selects the required width. */
    @NonNull
    public abstract Builder setWidth(@NonNull BannerWidth width);

    /** Selects the required alignment. */
    @NonNull
    public abstract Builder setPlacement(@NonNull BannerPlacement placement);

    /** Overrides the resumed activity's content container. */
    @NonNull
    public abstract Builder setContainer(@NonNull ViewGroup container);

    /** Snapshots the settings. */
    @NonNull
    public abstract BannerOptions build();
  }
}
