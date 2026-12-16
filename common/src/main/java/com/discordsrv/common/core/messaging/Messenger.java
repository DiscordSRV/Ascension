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

package com.discordsrv.common.core.messaging;

import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.core.logging.NamedLogger;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.jetbrains.annotations.Blocking;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

@Blocking
public interface Messenger {

    /** Recipient ID used to send a message to every node on the messaging network. */
    String BROADCAST_RECIPIENT = "*";

    /** Message type used to advertise a node's role and startup time. */
    String HEARTBEAT_TYPE = "discordsrv:heartbeat";

    /** Message type used to request immediate heartbeat replies from other nodes. */
    String DISCOVERY_TYPE = "discordsrv:discovery";

    /** Delay between periodic presence heartbeats. */
    Duration HEARTBEAT_INTERVAL = Duration.ofSeconds(15);

    /** Shared timeout for heartbeat-echo warnings and non-proxy election settling. */
    Duration HEARTBEAT_EXPIRY = Duration.ofSeconds(45);

    /** Time without receiving this node's own heartbeat before logging a receive-path error. */
    Duration HEARTBEAT_ECHO_TIMEOUT = HEARTBEAT_EXPIRY;

    /** Time without a heartbeat before a node is excluded from command-owner eligibility. */
    Duration COMMAND_OWNER_HEARTBEAT_EXPIRY = HEARTBEAT_INTERVAL;

    /** Minimum startup delay before a network with no proxy elects its command owner. */
    Duration COMMAND_OWNER_ELECTION_SETTLE = HEARTBEAT_EXPIRY;

    /** Minimum proxy uptime before it is eligible to own commands, allowing peers to announce themselves. */
    Duration PROXY_COMMAND_OWNER_ELECTION_SETTLE = HEARTBEAT_INTERVAL;

    DiscordSRV discordSRV();

    NamedLogger logger();

    MessengerState messengerState();

    void publishMessage(@NotNull MessagingMessage message);

    default @NotNull String serverId() {
        return discordSRV().connectionConfig().messaging.serverId;
    }

    default void initializeMessenger() {
        MessengerState state = messengerState();
        if (state.heartbeatTask != null) {
            throw new IllegalStateException("Messenger is already initialized");
        }
        state.messagingStartedAt = System.currentTimeMillis();
        sendHeartbeat();
        sendDiscoveryRequest();
        state.heartbeatTask = discordSRV().scheduler().runAtFixedRate(
                this::sendHeartbeat,
                HEARTBEAT_INTERVAL,
                HEARTBEAT_INTERVAL
        );
        state.commandOwnerTask = discordSRV().scheduler().runAtFixedRate(
                this::refreshCommandOwner,
                Duration.ofSeconds(1),
                Duration.ofSeconds(1)
        );
    }

    default @NotNull MessagingMessage send(@NotNull String recipient, @NotNull String type, @NotNull String payload) {
        if (recipient.length() > 128 || type.length() > 128) {
            throw new IllegalArgumentException("Messaging recipient and type must not exceed 128 characters");
        }

        MessagingMessage message = new MessagingMessage(
                UUID.randomUUID(),
                serverId(),
                recipient,
                type,
                payload,
                System.currentTimeMillis()
        );
        publishMessage(message);
        return message;
    }

    /**
     * Receives messages addressed to this server or broadcast messages of the given type.
     * Handlers are called asynchronously.
     */
    default @NotNull MessageSubscription subscribe(@NotNull String type, @NotNull MessageHandler handler) {
        if (type.length() > 128) {
            throw new IllegalArgumentException("Messaging type must not exceed 128 characters");
        }

        SubscriptionEntry entry = new SubscriptionEntry(type, handler);
        messengerState().messageSubscriptions.add(entry);
        return () -> messengerState().messageSubscriptions.remove(entry);
    }

    default void receive(@NotNull MessagingMessage message) {
        MessengerState state = messengerState();
        if (DISCOVERY_TYPE.equals(message.type())) {
            if (BROADCAST_RECIPIENT.equals(message.recipient())
                    && !serverId().equals(message.source())
                    && !message.source().isBlank()) {
                sendHeartbeat(message.source());
                logger().debug("Responded to server discovery request from " + message.source());
            }
            return;
        }

        if (HEARTBEAT_TYPE.equals(message.type())) {
            if ((BROADCAST_RECIPIENT.equals(message.recipient()) || serverId().equals(message.recipient()))
                    && serverId().equals(message.source())) {
                state.lastHeartbeatReceived = System.currentTimeMillis();
                if (state.heartbeatEchoWarningLogged) {
                    state.heartbeatEchoWarningLogged = false;
                    logger().info("This server is receiving its own messaging heartbeat again");
                }
                return;
            }

            if ((BROADCAST_RECIPIENT.equals(message.recipient()) || serverId().equals(message.recipient()))
                    && !message.source().isBlank()) {
                ServerHeartbeat heartbeat = deserializeHeartbeat(message);
                if (heartbeat == null) {
                    return;
                }
                state.remoteHeartbeats.put(message.source(), new MessengerState.RemoteHeartbeat(
                        heartbeat.proxy(), System.currentTimeMillis(), heartbeat.startedAt() > 0 ? heartbeat.startedAt() : System.currentTimeMillis()
                ));

                refreshCommandOwner();
                logger().trace("Received " + (heartbeat.proxy() ? "proxy" : "non-proxy") + " heartbeat from " + message.source());
            }
            return;
        }

        if (!BROADCAST_RECIPIENT.equals(message.recipient()) && !serverId().equals(message.recipient())) {
            return;
        }
        for (SubscriptionEntry subscription : state.messageSubscriptions) {
            if (subscription.type().equals(message.type())) {
                try {
                    subscription.handler().onMessage(message);
                } catch (RuntimeException e) {
                    logger().error("A messaging handler failed for message type " + message.type(), e);
                }
            }
        }
    }

    /** Returns the IDs of all currently live nodes on this messaging network, including this node. */
    default @NotNull Set<String> messagingServers() {
        MessengerState state = messengerState();
        long cutoff = System.currentTimeMillis() - COMMAND_OWNER_HEARTBEAT_EXPIRY.toMillis();
        state.remoteHeartbeats.entrySet().removeIf(entry -> entry.getValue().lastSeen() < cutoff);

        Set<String> servers = state.remoteHeartbeats.entrySet().stream()
                .filter(entry -> entry.getValue().lastSeen() >= cutoff)
                .map(java.util.Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toSet());

        servers.add(serverId());
        return Set.copyOf(servers);
    }

    default boolean isCommandOwner() {
        return serverId().equals(commandOwnerId());
    }

    default @NotNull String commandOwnerId() {
        long now = System.currentTimeMillis();
        long ownerCutoff = now - COMMAND_OWNER_HEARTBEAT_EXPIRY.toMillis();
        long proxyElectionCutoff = now - PROXY_COMMAND_OWNER_ELECTION_SETTLE.toMillis();
        Stream<String> proxyIds = messengerState().remoteHeartbeats.entrySet().stream()
                .filter(entry -> entry.getValue().proxy()
                        && entry.getValue().lastSeen() >= ownerCutoff
                        && entry.getValue().startedAt() <= proxyElectionCutoff)
                .map(java.util.Map.Entry::getKey);
        if (discordSRV().serverType() == DiscordSRV.ServerType.PROXY
                && messengerState().lastHeartbeatSent >= ownerCutoff
                && messengerState().messagingStartedAt <= proxyElectionCutoff) {
            proxyIds = Stream.concat(proxyIds, Stream.of(serverId()));
        }

        String proxyOwner = proxyIds.min((first, second) -> {
            long firstStarted = heartbeatStartedAt(first);
            long secondStarted = heartbeatStartedAt(second);
            int startOrder = Long.compare(firstStarted, secondStarted);
            return startOrder == 0 ? first.compareTo(second) : startOrder;
        }).orElse(null);
        if (proxyOwner != null) {
            return proxyOwner;
        }

        if (discordSRV().serverType() != DiscordSRV.ServerType.SERVER || now - messengerState().messagingStartedAt < COMMAND_OWNER_ELECTION_SETTLE.toMillis()) return "";
        Stream<String> backendIds = messengerState().remoteHeartbeats.entrySet().stream()
                                .filter(entry -> !entry.getValue().proxy() && entry.getValue().lastSeen() >= ownerCutoff)
                                .map(java.util.Map.Entry::getKey);
        if (messengerState().lastHeartbeatSent >= ownerCutoff) {
            backendIds = Stream.concat(Stream.of(serverId()), backendIds);
        }

        return backendIds
                .min((first, second) -> {
                    int startedOrder = Long.compare(heartbeatStartedAt(first), heartbeatStartedAt(second));
                    return startedOrder == 0 ? first.compareTo(second) : startedOrder;
                })
                .orElse("");
    }

    private long heartbeatStartedAt(String nodeId) {
        MessengerState.RemoteHeartbeat heartbeat = messengerState().remoteHeartbeats.get(nodeId);
        return heartbeat != null ? heartbeat.startedAt()
                : (nodeId.equals(serverId()) ? messengerState().messagingStartedAt : Long.MAX_VALUE);
    }

    default @NotNull MessageSubscription subscribeCommandOwnerChanges(@NotNull Consumer<Boolean> listener) {
        messengerState().commandOwnerListeners.add(listener);
        return () -> messengerState().commandOwnerListeners.remove(listener);
    }

    private void refreshCommandOwner() {
        checkHeartbeatEcho(messengerState());
        boolean owner = serverId().equals(commandOwnerId());
        if (messengerState().commandOwner != owner) {
            messengerState().commandOwner = owner;
            logger().info(owner
                    ? "This server was elected command owner for the messaging network"
                    : "This server is no longer command owner for the messaging network");
            for (Consumer<Boolean> listener : messengerState().commandOwnerListeners) {
                try {
                    listener.accept(owner);
                } catch (RuntimeException e) {
                    logger().error("A command-owner listener failed", e);
                }
            }
        }
    }

    private void checkHeartbeatEcho(MessengerState state) {
        long now = System.currentTimeMillis();
        if (state.lastHeartbeatSent > state.lastHeartbeatReceived
                && now - state.lastHeartbeatSent >= HEARTBEAT_ECHO_TIMEOUT.toMillis()
                && !state.heartbeatEchoWarningLogged) {
            state.heartbeatEchoWarningLogged = true;
            logger().error("This server is publishing messaging heartbeats but has not received its own heartbeat back; check the messaging receive connection and network configuration");
        }
    }

    default void closeMessenger() {
        MessengerState state = messengerState();
        if (state.heartbeatTask != null) {
            state.heartbeatTask.cancel(false);
            state.heartbeatTask = null;
        }
        if (state.commandOwnerTask != null) {
            state.commandOwnerTask.cancel(false);
            state.commandOwnerTask = null;
        }
        state.commandOwner = false;
        state.commandOwnerListeners.clear();
        state.remoteHeartbeats.clear();
        state.messageSubscriptions.clear();
    }

    private void sendHeartbeat() {
        sendHeartbeat(BROADCAST_RECIPIENT);
    }

    private void sendHeartbeat(String recipient) {
        try {
            boolean proxy = discordSRV().serverType() == DiscordSRV.ServerType.PROXY;
            String payload = discordSRV().json().writeValueAsString(new ServerHeartbeat(proxy, messengerState().messagingStartedAt));
            send(recipient, HEARTBEAT_TYPE, payload);
            if (BROADCAST_RECIPIENT.equals(recipient)) {
                messengerState().lastHeartbeatSent = System.currentTimeMillis();
                logger().trace("Published " + (proxy ? "proxy" : "non-proxy") + " heartbeat over messaging");
            } else {
                logger().trace("Sent " + (proxy ? "proxy" : "non-proxy") + " heartbeat to " + recipient);
            }
        } catch (RuntimeException e) {
            logger().error("Failed to publish server presence over messaging", e);
        } catch (JsonProcessingException e) {
            logger().error("Failed to serialize server heartbeat", e);
        }
    }

    private void sendDiscoveryRequest() {
        try {
            send(BROADCAST_RECIPIENT, DISCOVERY_TYPE, "");
            logger().debug("Requested the current server list over messaging");
        } catch (RuntimeException e) {
            logger().error("Failed to request the current server list over messaging", e);
        }
    }

    private @Nullable ServerHeartbeat deserializeHeartbeat(MessagingMessage message) {
        try {
            return discordSRV().json().readValue(message.payload(), ServerHeartbeat.class);
        } catch (Exception e) {
            logger().error("Failed to deserialize server heartbeat from " + message.source(), e);
            return null;
        }
    }

    record SubscriptionEntry(String type, MessageHandler handler) {}

    record ServerHeartbeat(boolean proxy, long startedAt) {}
}
