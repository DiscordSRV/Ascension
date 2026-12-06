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
import com.discordsrv.bungee.player.BungeePlayer;
import com.discordsrv.common.abstraction.player.IPlayer;
import com.discordsrv.common.config.main.linking.ProxyRequiredLinkingConfig;
import com.discordsrv.common.feature.linking.requirelinking.ProxyRequireLinkingModule;
import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.ServerSwitchEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;
import org.jetbrains.annotations.Nullable;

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

    @EventHandler
    public void onServerSwitch(ServerSwitchEvent event) {
        try {
            BungeePlayer player = discordSRV.playerProvider().player(event.getPlayer());
            String targetServer = event.getPlayer().getServer().getInfo().getName();
            checkRequirements(player, targetServer, event.getFrom() == null);
        } catch (Throwable throwable) {
            logger().error("Failed to check required linking after a Bungee server switch", throwable);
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
