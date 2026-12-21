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

package com.discordsrv.bungee.requiredlinking;

import com.discordsrv.bungee.BungeeDiscordSRV;
import com.discordsrv.bungee.component.util.BungeeComponentUtil;
import com.discordsrv.bungee.player.BungeePlayer;
import com.discordsrv.common.abstraction.player.IPlayer;
import com.discordsrv.common.config.main.linking.ProxyRequiredLinkingConfig;
import com.discordsrv.common.feature.linking.requirelinking.ProxyRequireLinkingModule;
import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.ServerConnectEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class BungeeRequiredLinkingModule extends ProxyRequireLinkingModule<BungeeDiscordSRV> implements Listener {

    private final BungeeDiscordSRV discordSRV;

    public BungeeRequiredLinkingModule(BungeeDiscordSRV discordSRV) {
        super(discordSRV);
        this.discordSRV = discordSRV;
    }

    @Override
    public ProxyRequiredLinkingConfig config() {
        return discordSRV.config().requiredLinking;
    }

    @Override
    public void enable() {
        super.enable();
        discordSRV.proxy().getPluginManager().registerListener(discordSRV.plugin(), this);
    }

    @Override
    public void disable() {
        discordSRV.proxy().getPluginManager().unregisterListener(this);
        super.disable();
    }

    @EventHandler(priority = Byte.MAX_VALUE)
    public void onServerConnect(ServerConnectEvent event) {
        if (event.isCancelled()) {
            return;
        }

        ProxiedPlayer player = event.getPlayer();
        boolean initialJoin = player.getServer() == null;
        try {
            // BungeeCord reads the cancellation state as soon as the listener returns.
            Pair<Component, Boolean> block = getLinkingBlock(player.getUniqueId(), player.getName(), event.getTarget().getName(), initialJoin)
                    .get(5, TimeUnit.SECONDS);
            if (block == null) {
                return;
            }

            event.setCancelled(true);
            BaseComponent message = BungeeComponentUtil.toBungee(block.getLeft());
            if (initialJoin || !block.getRight()) {
                player.disconnect(message);
            } else {
                player.sendMessage(message);
            }
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            event.setCancelled(true);
            player.disconnect(BungeeComponentUtil.toBungee(verificationFailed(player.getName(), exception)));
        }
    }

    @Override
    protected @Nullable String currentServerName(IPlayer player) {
        Server server = ((BungeePlayer) player).getProxyPlayer().getServer();
        return server == null ? null : server.getInfo().getName();
    }

    @Override
    protected void sendToDefaultServer(IPlayer player, Component message) {
        BungeePlayer bungeePlayer = (BungeePlayer) player;
        ServerInfo server = discordSRV.proxy().getServers().values().stream()
                .filter(candidate -> candidate.getName().equalsIgnoreCase(config().lobbyServer))
                .findFirst()
                .orElse(null);
        if (server == null) {
            logger().error("Cannot find lobby server for " + config().lobbyServer);
            bungeePlayer.kick(message);
            return;
        }

        try {
            bungeePlayer.getProxyPlayer().connect(server, (connected, throwable) -> {
                if (throwable != null) {
                    logger().error("Failed to send player to lobby server " + config().lobbyServer, throwable);
                    bungeePlayer.kick(message);
                } else if (!Boolean.TRUE.equals(connected)) {
                    logger().error("Failed to send player to lobby server " + config().lobbyServer);
                    bungeePlayer.kick(message);
                }
            });
        } catch (Throwable throwable) {
            logger().error("Failed to send player to lobby server " + config().lobbyServer, throwable);
            bungeePlayer.kick(message);
        }
    }
}
