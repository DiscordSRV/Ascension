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

import com.discordsrv.api.discord.entity.channel.DiscordGuildMessageChannel;
import com.discordsrv.api.discord.entity.message.ReceivedDiscordMessageCluster;
import com.discordsrv.api.discord.entity.message.SendableDiscordMessage;
import com.discordsrv.api.eventbus.EventPriorities;
import com.discordsrv.api.eventbus.Subscribe;
import com.discordsrv.api.events.message.post.game.WatchdogMessagePostEvent;
import com.discordsrv.api.events.message.postprocess.game.WatchdogMessagePostProcessEvent;
import com.discordsrv.api.events.message.preprocess.game.WatchdogMessagePreProcessEvent;
import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.abstraction.player.IPlayer;
import com.discordsrv.common.config.main.ServerWatchdogConfig;
import com.discordsrv.common.feature.servermonitoring.ServerWatchdogMonitor.StallAlert;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class ServerWatchdogModule extends AbstractServerAlertModule<ServerWatchdogConfig, Integer, WatchdogMessagePreProcessEvent, WatchdogMessagePostProcessEvent> {

    private ServerWatchdogMonitor monitor;
    private ScheduledFuture<?> timer;

    public ServerWatchdogModule(DiscordSRV discordSRV) {
        super(discordSRV, "SERVER_WATCHDOG");
    }

    @Override
    protected List<ServerWatchdogConfig> configs() {
        return discordSRV.config().serverWatchdog;
    }

    @Override
    protected Integer rule(ServerWatchdogConfig config) {
        return Math.max(ServerWatchdogMonitor.MIN_STALL_SECONDS, config.timeoutSeconds);
    }

    @Subscribe(priority = EventPriorities.LAST, ignoreCancelled = false, ignoreProcessed = false)
    public void onWatchdogMessageReceive(WatchdogMessagePreProcessEvent event) {
        forwardAlert(event);
    }

    @Override
    protected void start() {
        monitor = new ServerWatchdogMonitor(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()));
        timer = discordSRV.scheduler().runAtFixedRate(this::checkStalls, Duration.ofSeconds(1));
    }

    @Override
    protected void configure(Set<Integer> timeouts) {
        monitor.configure(timeouts);
    }

    @Override
    protected void tick() {
        monitor.tick(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()), Instant.now());
    }

    private synchronized void checkStalls() {
        if (monitor == null) {
            return;
        }
        for (StallAlert alert : monitor.checkStalls(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()))) {
            Instant lastTickAt = alert.lastTickAt();
            publishAsync(new WatchdogMessagePreProcessEvent(
                    alertSource(alert.timeout()), alert.timeout(), ZonedDateTime.now(),
                    lastTickAt != null ? lastTickAt.atZone(ZoneId.systemDefault()) : null, alert.elapsed()
            ));
        }
    }

    @Override
    protected void stop() {
        if (timer != null) {
            timer.cancel(false);
            timer = null;
        }
        monitor = null;
    }

    @Override
    protected WatchdogMessagePostProcessEvent createPostProcessEvent(
            WatchdogMessagePreProcessEvent preEvent,
            IPlayer player,
            List<DiscordGuildMessageChannel> channels,
            SendableDiscordMessage discordMessage
    ) {
        return new WatchdogMessagePostProcessEvent(preEvent, channels, discordMessage);
    }

    @Override
    protected WatchdogMessagePostEvent createPostEvent(
            WatchdogMessagePostProcessEvent preEvent,
            ReceivedDiscordMessageCluster cluster
    ) {
        return new WatchdogMessagePostEvent(preEvent, cluster);
    }

    @Override
    public void setPlaceholders(
            ServerWatchdogConfig config,
            WatchdogMessagePreProcessEvent event,
            SendableDiscordMessage.Formatter formatter
    ) {
        formatter.addPlaceholder("watchdog_timeout", event.getTimeout());
        formatter.addPlaceholder("watchdog_last_tick", event.getLastTickAt());
        formatter.addPlaceholder("watchdog_date", event.getTriggeredAt());
        formatter.addPlaceholder("watchdog_elapsed", event.getElapsed().getSeconds());
    }
}
