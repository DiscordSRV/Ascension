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
import com.discordsrv.api.events.message.post.game.TpsWarningMessagePostEvent;
import com.discordsrv.api.events.message.postprocess.game.TpsWarningMessagePostProcessEvent;
import com.discordsrv.api.events.message.preprocess.game.TpsWarningMessagePreProcessEvent;
import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.abstraction.player.IPlayer;
import com.discordsrv.common.config.main.ServerTpsWarningConfig;
import com.discordsrv.common.feature.servermonitoring.ServerTpsMonitor.TpsAlert;
import com.discordsrv.common.feature.servermonitoring.ServerTpsMonitor.TpsRule;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class ServerTpsWarningModule extends AbstractServerAlertModule<ServerTpsWarningConfig, TpsRule, TpsWarningMessagePreProcessEvent, TpsWarningMessagePostProcessEvent> {

    private ServerTpsMonitor monitor;

    public ServerTpsWarningModule(DiscordSRV discordSRV) {
        super(discordSRV, "SERVER_TPS_WARNING");
    }

    @Override
    protected List<ServerTpsWarningConfig> configs() {
        return discordSRV.config().tpsWarning;
    }

    @Override
    protected TpsRule rule(ServerTpsWarningConfig config) {
        return new TpsRule(config.threshold, Math.max(1, config.durationSeconds));
    }

    @Subscribe(priority = EventPriorities.LAST, ignoreCancelled = false, ignoreProcessed = false)
    public void onTpsWarningMessageReceive(TpsWarningMessagePreProcessEvent event) {
        forwardAlert(event);
    }

    @Override
    protected void start() {
        monitor = new ServerTpsMonitor();
    }

    @Override
    protected void configure(Set<TpsRule> rules) {
        monitor.configure(rules);
    }

    @Override
    protected void tick() {
        for (TpsAlert alert : monitor.tick(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()), Instant.now())) {
            ZonedDateTime observedAt = alert.observedAt().atZone(ZoneId.systemDefault());
            publishAsync(new TpsWarningMessagePreProcessEvent(
                    alertSource(alert.rule()), alert.tps(), alert.rule().threshold(),
                    alert.rule().durationSeconds(), observedAt, alert.elapsed()
            ));
        }
    }

    @Override
    protected void stop() {
        monitor = null;
    }

    @Override
    protected TpsWarningMessagePostProcessEvent createPostProcessEvent(
            TpsWarningMessagePreProcessEvent preEvent,
            IPlayer player,
            List<DiscordGuildMessageChannel> channels,
            SendableDiscordMessage discordMessage
    ) {
        return new TpsWarningMessagePostProcessEvent(preEvent, channels, discordMessage);
    }

    @Override
    protected TpsWarningMessagePostEvent createPostEvent(
            TpsWarningMessagePostProcessEvent preEvent,
            ReceivedDiscordMessageCluster cluster
    ) {
        return new TpsWarningMessagePostEvent(preEvent, cluster);
    }

    @Override
    public void setPlaceholders(
            ServerTpsWarningConfig config,
            TpsWarningMessagePreProcessEvent event,
            SendableDiscordMessage.Formatter formatter
    ) {
        formatter.addPlaceholder("watchdog_tps", String.format(Locale.ROOT, "%.2f", event.getTps()));
        formatter.addPlaceholder("watchdog_tps_threshold", event.getThreshold());
        formatter.addPlaceholder("watchdog_date", event.getTriggeredAt());
        formatter.addPlaceholder("watchdog_elapsed", event.getElapsed().getSeconds());
    }
}
