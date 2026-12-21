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

package com.discordsrv.common.feature.linking.requirelinking;

import com.discordsrv.api.eventbus.Subscribe;
import com.discordsrv.api.events.lifecycle.DiscordSRVReadyEvent;
import com.discordsrv.api.task.Task;
import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.abstraction.player.IPlayer;
import com.discordsrv.common.config.main.linking.ProxyRequiredLinkingConfig;
import com.discordsrv.common.feature.linking.requirelinking.requirement.parser.ParsedRequirements;
import net.kyori.adventure.text.Component;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.MustBeInvokedByOverriders;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public abstract class ProxyRequireLinkingModule<T extends DiscordSRV> extends RequiredLinkingModule<T> {

    private final List<ParsedRequirements> additionalRequirements = new CopyOnWriteArrayList<>();
    private final Map<String, List<ParsedRequirements>> serverAdditionalRequirements = new ConcurrentHashMap<>();

    public ProxyRequireLinkingModule(T discordSRV) {
        super(discordSRV);
    }

    @Override
    public List<ParsedRequirements> getAllActiveRequirements() {
        List<ParsedRequirements> requirements = new ArrayList<>(additionalRequirements);
        for (List<ParsedRequirements> serverRequirements : serverAdditionalRequirements.values()) {
            requirements.addAll(serverRequirements);
        }
        return requirements;
    }

    @MustBeInvokedByOverriders
    @Override
    public void reload() {
        synchronized (additionalRequirements) {
            additionalRequirements.clear();
            additionalRequirements.addAll(compile(config().proxyRequirements.additionalRequirements));

            serverAdditionalRequirements.clear();
            config().serverRequirements.forEach((server, requirements) ->
                    serverAdditionalRequirements.put(server, compile(requirements.additionalRequirements)));
        }
    }

    @Subscribe
    public void onDiscordSRVReady(DiscordSRVReadyEvent ignored) {
        // Check players that may have gotten on the server before the module initialized
        for (IPlayer player : discordSRV.playerProvider().allPlayers()) {
            recheck(player);
        }
    }

    @Override
    public abstract ProxyRequiredLinkingConfig config();

    //TODO: Update bypass command to support proxy target server requirements. Instead of just the proxy requirements.
    // Should probably be done later after command coordination is done.
    @Override
    public boolean isBypassingLinkingByConfig(UUID playerUUID) {
        return config().proxyRequirements.bypassUUIDs.contains(playerUUID.toString());
    }

    /**
     * Checks the proxy and target server's linking requirements for a connection or recheck.
     *
     * @return a task yielding {@code null} when access is allowed, or a pair with the denial
     *         message and {@code true} for a server target block.
     *         A boolean value of {@code false} indicates a proxy block, and they should be kicked instead.
     */
    protected Task<Pair<Component, Boolean>> getLinkingBlock(
            UUID playerUUID,
            String playerName,
            @Nullable String targetServer,
            boolean initialJoin
    ) {
        try {
            ProxyRequiredLinkingConfig config = config();
            List<ParsedRequirements> proxyRequirements;
            List<ParsedRequirements> targetRequirements = List.of();
            synchronized (additionalRequirements) {
                proxyRequirements = new ArrayList<>(additionalRequirements);
                for (Map.Entry<String, ProxyRequiredLinkingConfig.TargetRequirementConfig> entry : config.serverRequirements.entrySet()) {
                    if (entry.getKey().equalsIgnoreCase(targetServer)) {
                        if (!entry.getValue().bypassUUIDs.contains(playerUUID.toString())) {
                            targetRequirements = serverAdditionalRequirements.getOrDefault(entry.getKey(), List.of());
                        }
                        break;
                    }
                }
            }

            return getLinkingBlock(config.proxyRequirements, proxyRequirements, targetRequirements, playerUUID, playerName, initialJoin)
                    .mapException(throwable -> Pair.of(verificationFailed(playerName, throwable), false));
        } catch (RuntimeException exception) {
            return Task.completed(Pair.of(verificationFailed(playerName, exception), false));
        }
    }

    protected Component verificationFailed(String playerName, Throwable throwable) {
        logger().error("Failed to check linking requirements for " + playerName, throwable);
        return Component.text("Unable to verify linking requirements. Please try again later.");
    }

    @Override
    public void recheck(IPlayer player) {
        String server = currentServerName(player);
        getLinkingBlock(player.uniqueId(), player.username(), server, false).whenSuccessful(block -> {
            if (block == null || (block.getRight() && !Objects.equals(server, currentServerName(player)))) {
                return;
            }

            String lobby = config().lobbyServer;
            if (block.getRight() && !lobby.isBlank() && !lobby.equalsIgnoreCase(server)) {
                sendToDefaultServer(player, block.getLeft());
            } else {
                player.kick(block.getLeft());
            }
        });
    }

    protected abstract @Nullable String currentServerName(IPlayer player);

    protected abstract void sendToDefaultServer(IPlayer player, Component message);
}
