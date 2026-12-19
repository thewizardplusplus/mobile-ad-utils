package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Confirms reward eligibility. The application grants and persists the reward. */
@AutoValue
public abstract class RewardEarned extends AdEvent {
  /** Immutable reward details copied from the SDK. */
  @AutoValue
  public abstract static class Reward {
    /** Returns the quantity earned. */
    public abstract int amount();

    /** Returns the configured reward type or currency name. */
    @NonNull
    public abstract String type();

    /** Creates a reward snapshot. */
    @NonNull
    public static Reward create(int amount, @NonNull String type) {
      return new AutoValue_RewardEarned_Reward(amount, Objects.requireNonNull(type, "type"));
    }
  }

  /** Returns the reward confirmed by the SDK. */
  @NonNull
  public abstract Reward reward();

  /** Creates an event for the originating handle. */
  @NonNull
  public static RewardEarned create(@NonNull UUID id, @NonNull Reward reward) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(reward, "reward");
    return new AutoValue_RewardEarned(UUID.randomUUID(), Optional.of(id), Instant.now(), reward);
  }
}
