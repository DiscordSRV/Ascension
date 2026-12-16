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

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public class VelocityRequiredLinkingModule extends ProxyRequireLinkingModule<VelocityDiscordSRV> {

    private final VelocityDiscordSRV discordSRV;
    private RegisteredServer lobbyServer;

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
    public void reload() {
        super.reload();
        lobbyServer = discordSRV.proxy().getAllServers().stream()
                .filter(server -> server.getServerInfo().getName().equalsIgnoreCase(config().lobbyServer))
                .findFirst()
                .orElse(null);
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
        if (config().lobbyServer.isBlank()) {
            velocityPlayer.kick(message);
            return;
        }

        if (lobbyServer == null) {
            logger().error("Failed to send player to lobby server " + config().lobbyServer + ": Lobby server is not registered");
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

    @Subscribe
    public void onServerRegistered(RegisteredServer server) {
        if (server.getServerInfo().getName().equalsIgnoreCase(config().lobbyServer)) lobbyServer = server;
    }

    @Subscribe
    public void onServerUnregistered(RegisteredServer server) {
        if (server.getServerInfo().equals(lobbyServer.getServerInfo())) lobbyServer = null;
    }

    @Subscribe
    public EventTask onServerPreConnect(ServerPreConnectEvent event) {
        String targetServer = event.getOriginalServer().getServerInfo().getName();
        boolean initialJoin = event.getPreviousServer() == null;
        VelocityPlayer player = discordSRV.playerProvider().player(event.getPlayer().getUniqueId());

        CompletableFuture<Void> check = getBlockReason(
                event.getPlayer().getUniqueId(),
                event.getPlayer().getUsername(),
                targetServer,
                initialJoin
        ).getFuture().thenAccept((component) -> {
            if (component == null) {
                return;
            }

            RegisteredServer lobby = discordSRV.proxy().getAllServers().stream()
                    .filter(server -> server.getServerInfo().getName().equalsIgnoreCase(config().lobbyServer))
                    .findFirst()
                    .orElse(null);
            if (lobby != null && !lobby.getServerInfo().getName().equalsIgnoreCase(targetServer) // If the target server is not the lobby server,
                    && (currentServerName(player) == null || !Objects.requireNonNull(currentServerName(player)).equalsIgnoreCase(lobby.getServerInfo().getName())) // And the player is not already on the lobby server,
            ) {
                // We send them to the lobby server instead of denying the connection.
                event.setResult(ServerPreConnectEvent.ServerResult.allowed(lobby));
            } else {
                event.setResult(ServerPreConnectEvent.ServerResult.denied());
            }
            if (player != null) {
                player.sendMessage(component);
            }
        });

        return EventTask.resumeWhenComplete(check);
    }
}
