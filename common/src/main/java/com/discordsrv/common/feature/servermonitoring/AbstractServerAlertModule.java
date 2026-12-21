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

import com.discordsrv.api.events.message.postprocess.game.AbstractGameMessagePostProcessEvent;
import com.discordsrv.api.events.message.preprocess.game.AbstractGameMessagePreProcessEvent;
import com.discordsrv.api.reload.ReloadResult;
import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.config.main.AbstractServerAlertConfig;
import com.discordsrv.common.config.main.channels.base.BaseChannelConfig;
import com.discordsrv.common.core.scheduler.ServerScheduler;
import com.discordsrv.common.feature.messageforwarding.game.AbstractGameMessageModule;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public abstract class AbstractServerAlertModule<
        CONFIG extends AbstractServerAlertConfig,
        RULE,
        PRE extends AbstractGameMessagePreProcessEvent,
        POST extends AbstractGameMessagePostProcessEvent<PRE>
> extends AbstractGameMessageModule<CONFIG, PRE, POST> {

    private List<CONFIG> alerts = List.of();
    private boolean tickRegistered;
    private boolean monitoring;
    private long generation;

    protected AbstractServerAlertModule(DiscordSRV discordSRV, String loggerName) {
        super(discordSRV, loggerName);
    }

    protected abstract List<CONFIG> configs();
    protected abstract RULE rule(CONFIG config);
    protected abstract void configure(Set<RULE> rules);
    protected abstract void tick();
    protected abstract void start();
    protected abstract void stop();

    @Override
    public final boolean isEnabled() {
        return discordSRV.serverType() == DiscordSRV.ServerType.SERVER
                && discordSRV.scheduler() instanceof ServerScheduler
                && configs().stream().anyMatch(CONFIG::enabled);
    }

    @Override
    public final CONFIG mapConfig(BaseChannelConfig channelConfig) {
        // Server alerts have their own destinations. And use AbstractGameMessageModule#forwardToDestination directly.
        return null;
    }

    @Override
    public final void reload(Consumer<ReloadResult> resultConsumer) {
        update(discordSRV.isServerStarted());
    }

    @Override
    public final void serverStarted() {
        update(true);
    }

    private synchronized void update(boolean serverStarted) {
        alerts = configs().stream().filter(CONFIG::enabled).toList();
        if (!serverStarted) {
            return;
        }

        if (!monitoring) {
            if (!tickRegistered) {
                ((ServerScheduler) discordSRV.scheduler()).runAtEndOfEachTick(this::onTick);
                tickRegistered = true;
            }
            start();
            monitoring = true;
        }
        configure(alerts.stream().map(this::rule).collect(Collectors.toSet()));
    }

    private synchronized void onTick() {
        if (monitoring) {
            tick();
        }
    }

    @Override
    public final synchronized void disable() {
        monitoring = false;
        generation++;
        alerts = List.of();
        stop();
    }

    protected final Object alertSource(RULE rule) {
        return new ScheduledAlert(generation, rule);
    }

    protected final void publishAsync(PRE event) {
        discordSRV.scheduler().run(() -> {
            if (!destinationsFor(event).isEmpty()) {
                discordSRV.eventBus().publish(event);
            }
        });
    }

    private synchronized boolean isCurrent(ScheduledAlert alert) {
        return monitoring && alert.generation() == generation;
    }

    protected final void forwardAlert(PRE event) {
        if (checkCancellation(event) || checkProcessor(event)) {
            return;
        }

        discordSRV.scheduler().run(() -> {
            for (CONFIG config : destinationsFor(event)) {
                forwardToDestination(event, null, config, config.destination, config, event.getGameChannel());
            }
        });
        event.markAsProcessed();
    }

    private synchronized List<CONFIG> destinationsFor(PRE event) {
        if (!(event.getTriggeringEvent() instanceof ScheduledAlert alert)) {
            return alerts;
        }
        if (!isCurrent(alert)) {
            return List.of();
        }
        return alerts.stream().filter(config -> rule(config).equals(alert.rule())).toList();
    }

    private record ScheduledAlert(long generation, Object rule) {}
}
