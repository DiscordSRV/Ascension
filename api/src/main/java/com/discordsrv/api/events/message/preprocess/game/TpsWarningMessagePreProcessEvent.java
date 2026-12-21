/*
 * This file is part of the DiscordSRV API, licensed under the MIT License
 * Copyright (c) 2016-2026 Austin "Scarsz" Shapiro, Henri "Vankka" Schubin and DiscordSRV contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.discordsrv.api.events.message.preprocess.game;

import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.time.ZonedDateTime;

/**
 * A sustained low TPS warning was received and will be processed by DiscordSRV.
 * Integrations can publish this event to forward a warning to configured TPS warning destinations.
 * <p>
 * Order of events:
 * <ul>
 * <li>{@link com.discordsrv.api.events.message.preprocess.game.TpsWarningMessagePreProcessEvent} (this event)</li>
 * <li>{@link com.discordsrv.api.events.message.postprocess.game.TpsWarningMessagePostProcessEvent}</li>
 * <li>{@link com.discordsrv.api.events.message.post.game.TpsWarningMessagePostEvent}</li>
 * </ul>
 */
public class TpsWarningMessagePreProcessEvent extends AbstractGameMessagePreProcessEvent {

    private final double tps;
    private final double threshold;
    private final int durationSeconds;
    private final ZonedDateTime triggeredAt;
    private final Duration elapsed;

    public TpsWarningMessagePreProcessEvent(
            @Nullable Object triggeringEvent,
            double tps,
            double threshold,
            int durationSeconds,
            ZonedDateTime triggeredAt,
            Duration elapsed
    ) {
        super(triggeringEvent, false, null, null);
        this.tps = tps;
        this.threshold = threshold;
        this.durationSeconds = durationSeconds;
        this.triggeredAt = triggeredAt;
        this.elapsed = elapsed;
    }

    /** The measured ticks per second when the warning triggered. */
    public double getTps() {
        return tps;
    }

    /** The threshold in ticks per second. */
    public double getThreshold() {
        return threshold;
    }

    /** The configured minimum duration below the threshold, in seconds. */
    public int getDurationSeconds() {
        return durationSeconds;
    }

    public ZonedDateTime getTriggeredAt() {
        return triggeredAt;
    }

    /** The measured time below the threshold. */
    public Duration getElapsed() {
        return elapsed;
    }
}
