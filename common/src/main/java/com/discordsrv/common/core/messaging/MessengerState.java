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

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/**
 * Per-messenger state for subscriptions, heartbeat discovery, and command-owner election.
 */
public final class MessengerState {

    /** Active handlers registered for incoming message types. */
    final List<Messenger.SubscriptionEntry> messageSubscriptions = new CopyOnWriteArrayList<>();

    /** Latest heartbeat advertised by each remote server. */
    final ConcurrentHashMap<String, RemoteHeartbeat> remoteHeartbeats = new ConcurrentHashMap<>();

    /** Scheduled presence heartbeat for this server. */
    Future<?> heartbeatTask;

    /** Scheduled command-owner election refresh. */
    Future<?> commandOwnerTask;

    /** Listeners notified when this server gains or loses command ownership. */
    final List<Consumer<Boolean>> commandOwnerListeners = new CopyOnWriteArrayList<>();

    /** Local messaging initialization time for delaying initial election. */
    volatile long messagingStartedAt;

    /** Last time this server successfully published its own heartbeat. */
    volatile long lastHeartbeatSent;

    /** Last time this server received its own heartbeat back through the transport. */
    volatile long lastHeartbeatReceived;

    /** Whether the missing heartbeat echo has already been reported. */
    volatile boolean heartbeatEchoWarningLogged;

    /** Whether this server currently owns Discord command registration. */
    volatile boolean commandOwner;

    /** Latest heartbeat state advertised by a remote server. */
    record RemoteHeartbeat(boolean proxy, long lastSeen, long startedAt) {}
}
