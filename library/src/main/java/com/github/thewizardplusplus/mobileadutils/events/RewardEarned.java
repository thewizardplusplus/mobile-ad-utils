package com.github.thewizardplusplus.mobileadutils.events;

import androidx.annotation.NonNull;
import com.github.thewizardplusplus.mobileadutils.AdEvent;
import com.github.thewizardplusplus.mobileadutils.Reward;
import com.google.auto.value.AutoValue;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Confirms reward eligibility. The application grants and persists the reward. */
@AutoValue
public abstract class RewardEarned extends AdEvent {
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
