/*
 * This file is part of DiscordSRV, licensed under the GPLv3 License
 * Copyright (c) 2016-2026 Austin "Scarsz" Shapiro, Henri "Vankka" Schubin and DiscordSRV contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.discordsrv.common.feature.servermonitoring;

import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Detects gaps between server ticks and reports each configured timeout once per stall.
 */
public final class ServerWatchdogMonitor {

    static final int MIN_STALL_SECONDS = 10;

    private long lastTickMillis;
    private Instant lastTickAt;
    private Set<Integer> timeouts = Set.of();
    private final Set<Integer> reportedTimeouts = new HashSet<>();

    /**
     * Starts monitoring before the first tick is observed.
     *
     * @param nowMillis current time in milliseconds
     */
    public ServerWatchdogMonitor(long nowMillis) {
        lastTickMillis = nowMillis;
    }

    /**
     * Replaces the configured timeouts. Any timeout already reported during the current stall
     * remains reported until the next tick.
     *
     * @param timeouts the active stall thresholds in seconds
     */
    public void configure(Set<Integer> timeouts) {
        this.timeouts = Set.copyOf(timeouts);
    }

    /**
     * Records a tick and rearms all stall thresholds.
     *
     * @param nowMillis current time in milliseconds
     * @param observedAt wall-clock time of the tick, used for alert timestamps
     */
    public void tick(long nowMillis, Instant observedAt) {
        lastTickMillis = nowMillis;
        lastTickAt = observedAt;
        reportedTimeouts.clear();
    }

    /**
     * Checks for timeouts and marks the returned thresholds as reported for the current stall.
     *
     * @param nowMillis current time in milliseconds
     * @return alerts for thresholds newly reached since the last tick or the start of monitoring
     */
    public List<StallAlert> checkStalls(long nowMillis) {
        Duration elapsed = Duration.ofMillis(nowMillis - lastTickMillis);
        List<StallAlert> alerts = new ArrayList<>();
        for (int timeout : timeouts) {
            if (elapsed.getSeconds() >= timeout && reportedTimeouts.add(timeout)) {
                alerts.add(new StallAlert(timeout, elapsed, lastTickAt));
            }
        }
        return alerts;
    }

    /**
     * A stall detected for a configured timeout.
     *
     * @param timeout the threshold that triggered this alert, in seconds
     * @param elapsed time since the last tick or the start of monitoring
     * @param lastTickAt wall-clock time of the last observed tick, or {@code null} before the first tick
     */
    public record StallAlert(int timeout, Duration elapsed, @Nullable Instant lastTickAt) {}
}
