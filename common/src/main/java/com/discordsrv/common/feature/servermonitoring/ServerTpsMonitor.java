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

import com.discordsrv.common.core.scheduler.ServerScheduler;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Measures TPS over successive 20-tick samples and reports each rule once per low-TPS period.
 * A healthy sample rearms its rule. A gap of at least the minimum watchdog timeout starts a new sample.
 * Callers serialize configuration changes and ticks.
 */
public final class ServerTpsMonitor {

    private static final long STALL_GAP_MILLIS = Duration.ofSeconds(ServerWatchdogMonitor.MIN_STALL_SECONDS).toMillis();

    private long lastTickMillis;
    private long sampleStart;
    private int sampleTicks;
    private boolean sampling;

    private Set<TpsRule> tpsRules = Set.of();
    private final Map<TpsRule, Long> lowSince = new HashMap<>();
    private final Set<TpsRule> reportedTps = new HashSet<>();

    /**
     * Replaces the active rules while preserving the warning state of rules that are still configured.
     *
     * @param tpsRules the active rules
     */
    public void configure(Set<TpsRule> tpsRules) {
        this.tpsRules = Set.copyOf(tpsRules);
        lowSince.keySet().retainAll(tpsRules);
        reportedTps.retainAll(tpsRules);
        if (tpsRules.isEmpty()) {
            sampling = false;
        }
    }

    /**
     * Records a tick and evaluates the rules when a sample completes. Time below a threshold is
     * measured from the end of its first low sample.
     *
     * @param now monotonic time in milliseconds, using the same clock for every tick
     * @param observedAt wall-clock time of the tick, used for alert timestamps
     * @return the alerts triggered by this sample
     */
    public List<TpsAlert> tick(long now, Instant observedAt) {
        if (sampling && now - lastTickMillis >= STALL_GAP_MILLIS) {
            sampling = false;
            lowSince.clear();
            reportedTps.clear();
        }
        lastTickMillis = now;

        if (tpsRules.isEmpty()) {
            return List.of();
        }
        if (!sampling) {
            sampling = true;
            sampleStart = now;
            sampleTicks = 0;
            return List.of();
        }
        if (++sampleTicks < ServerScheduler.TICKS_PER_SECOND) {
            return List.of();
        }

        double tps = Math.min(ServerScheduler.TICKS_PER_SECOND, sampleTicks * 1_000.0 / (now - sampleStart));
        sampleStart = now;
        sampleTicks = 0;

        List<TpsAlert> alerts = new ArrayList<>();
        for (TpsRule rule : tpsRules) {
            if (tps >= rule.threshold()) {
                lowSince.remove(rule);
                reportedTps.remove(rule);
                continue;
            }

            long elapsed = now - lowSince.computeIfAbsent(rule, ignored -> now);
            if (elapsed >= Duration.ofSeconds(rule.durationSeconds()).toMillis() && reportedTps.add(rule)) {
                alerts.add(new TpsAlert(rule, tps, Duration.ofMillis(elapsed), observedAt));
            }
        }
        return alerts;
    }

    /**
     * A sustained low-TPS threshold.
     *
     * @param threshold the TPS below which a sample counts as low
     * @param durationSeconds the minimum time that sampled TPS must stay low
     */
    public record TpsRule(double threshold, int durationSeconds) {}

    /**
     * A warning produced when a rule has been met.
     *
     * @param rule the rule that triggered
     * @param tps TPS measured in the triggering sample
     * @param elapsed measured time below the threshold
     * @param observedAt wall-clock time of the tick that completed the triggering sample
     */
    public record TpsAlert(TpsRule rule, double tps, Duration elapsed, Instant observedAt) {}
}
