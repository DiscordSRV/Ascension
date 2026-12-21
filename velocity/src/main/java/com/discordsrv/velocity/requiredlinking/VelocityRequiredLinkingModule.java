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

package com.discordsrv.velocity.requiredlinking;

import com.discordsrv.common.abstraction.player.IPlayer;
import com.discordsrv.common.config.main.linking.ProxyRequiredLinkingConfig;
import com.discordsrv.common.feature.linking.requirelinking.ProxyRequireLinkingModule;
import com.discordsrv.velocity.VelocityDiscordSRV;
import com.discordsrv.velocity.player.VelocityPlayer;
import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

public class VelocityRequiredLinkingModule extends ProxyRequireLinkingModule<VelocityDiscordSRV> {

    private final VelocityDiscordSRV discordSRV;
    public VelocityRequiredLinkingModule(VelocityDiscordSRV discordSRV) {
        super(discordSRV);
        this.discordSRV = discordSRV;
    }

    @Override
    public void enable() {
        super.enable();
        discordSRV.proxy().getEventManager().register(discordSRV.plugin(), this);
    }

    @Override
    public void disable() {
        super.disable();
        discordSRV.proxy().getEventManager().unregisterListener(discordSRV.plugin(), this);
    }

    @Override
    public ProxyRequiredLinkingConfig config() {
        return discordSRV.config().requiredLinking;
    }

    @Override
    public VelocityDiscordSRV discordSRV() {
        return discordSRV;
    }

    @Override
    protected void sendToDefaultServer(IPlayer player, Component message) {
        VelocityPlayer velocityPlayer = (VelocityPlayer) player;
        String lobby = config().lobbyServer;
        RegisteredServer lobbyServer = discordSRV.proxy().getAllServers().stream()
                .filter(server -> server.getServerInfo().getName().equalsIgnoreCase(lobby))
                .findFirst()
                .orElse(null);
        if (lobbyServer == null) {
            logger().error("Failed to send player to lobby server " + lobby + ": Lobby server is not registered");
            velocityPlayer.kick(message);
            return;
        }

        velocityPlayer.switchServer(lobbyServer).whenSuccessful((result) -> {
            if (!result.isSuccessful()) {
                logger().error("Failed to send player to lobby server " + (result.getReasonComponent().isEmpty() ? "" : ": " + result.getReasonComponent().get()));
                velocityPlayer.kick(message);
            }
        }).whenFailed(throwable -> {
            logger().error("Failed to send player to lobby server ", throwable);
            velocityPlayer.kick(message);
        });
    }

    @Override
    protected @Nullable String currentServerName(IPlayer player) {
        return ((VelocityPlayer) player).getProxyPlayer().getCurrentServer()
                .map(server -> server.getServerInfo().getName())
                .orElse(null);
    }

    @Subscribe(priority = Short.MIN_VALUE)
    public EventTask onServerPreConnect(ServerPreConnectEvent event) {
        RegisteredServer target = event.getResult().getServer().orElse(null);
        if (target == null) {
            return null;
        }

        boolean initialJoin = event.getPreviousServer() == null;
        return EventTask.resumeWhenComplete(getLinkingBlock(
                event.getPlayer().getUniqueId(),
                event.getPlayer().getUsername(),
                target.getServerInfo().getName(),
                initialJoin
        ).whenSuccessful(block -> {
            if (block == null) {
                return;
            }

            event.setResult(ServerPreConnectEvent.ServerResult.denied());
            if (initialJoin || !block.getRight()) {
                event.getPlayer().disconnect(block.getLeft());
            } else {
                event.getPlayer().sendMessage(block.getLeft());
            }
        }).getFuture());
    }
}
