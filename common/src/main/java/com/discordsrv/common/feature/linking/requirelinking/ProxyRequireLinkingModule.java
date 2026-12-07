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
import com.discordsrv.api.events.linking.AccountLinkedEvent;
import com.discordsrv.api.task.Task;
import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.abstraction.player.IPlayer;
import com.discordsrv.common.config.main.linking.ProxyRequiredLinkingConfig;
import com.discordsrv.common.feature.linking.requirelinking.requirement.parser.ParsedRequirements;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.MustBeInvokedByOverriders;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
    public void onDiscordSRVReady(DiscordSRVReadyEvent even) {
        // Check players that may have gotten on the server before the module initialized
        for (IPlayer player : discordSRV.playerProvider().allPlayers()) {
            recheck(player);
        }
    }

    @Override
    public abstract ProxyRequiredLinkingConfig config();

    //TODO: Update bypass command to support proxy target server requirements. Instead of just the proxy requirements. Maybe split bypass command for Server and Proxy?
    @Override
    public boolean isBypassingLinkingByConfig(UUID playerUUID) {
        return config().proxyRequirements.bypassUUIDs.contains(playerUUID.toString());
    }

    protected Task<Component> getBlockReason(
            UUID playerUUID,
            String playerName,
            @Nullable String targetServer,
            boolean initialJoin
    ) {
        List<ParsedRequirements> proxyRequirements;
        synchronized (this.additionalRequirements) {
            proxyRequirements = new ArrayList<>(this.additionalRequirements);
        }
        List<List<ParsedRequirements>> requirementGroups = new ArrayList<>();
        requirementGroups.add(proxyRequirements);

        Map.Entry<String, ProxyRequiredLinkingConfig.TargetRequirementConfig> serverRequirements = config().serverRequirements.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(targetServer))
                .findFirst()
                .orElse(null);
        if (serverRequirements != null && !serverRequirements.getValue().bypassUUIDs.contains(playerUUID.toString())) {
            requirementGroups.add(serverAdditionalRequirements.getOrDefault(serverRequirements.getKey(), List.of()));
        }

        return getBlockReasonForRequirementGroups(
                config().proxyRequirements,
                requirementGroups,
                playerUUID,
                playerName,
                initialJoin
        );
    }

    @Override
    public void recheck(IPlayer player) {
        checkRequirements(player, currentServerName(player), false);
    }

    protected abstract @Nullable String currentServerName(IPlayer player);

    protected abstract void sendToDefaultServer(IPlayer player, Component message);

    protected void checkRequirements(IPlayer player, @Nullable String targetServer, boolean initialJoin) {
        getBlockReason(player.uniqueId(), player.username(), targetServer, initialJoin)
                .whenComplete((component, throwable) -> {
                    if (throwable != null) {
                        logger().error("Failed to check linking requirements for " + player, throwable);
                        player.kick(Component.text("Unable to verify linking requirements. Please try again later."));
                    } else if (component != null) {
                        handleBlock(player, component);
                    }
                });
    }

    protected void handleBlock(IPlayer player, Component component) {
        if (component == null) {
            return;
        }

        if (!config().lobbyServer.isBlank() && !config().lobbyServer.equalsIgnoreCase(currentServerName(player))) sendToDefaultServer(player, component);
        else player.kick(component);
    }

    @Subscribe
    public void onAccountLinked(AccountLinkedEvent event) {
        IPlayer player = discordSRV.playerProvider().player(event.getPlayerUUID());
        if (player == null) {
            return;
        }

        recheck(player);
    }
}
