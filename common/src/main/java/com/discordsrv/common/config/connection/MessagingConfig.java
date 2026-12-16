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

package com.discordsrv.common.config.connection;

import com.discordsrv.common.core.messaging.MessagingBackend;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Comment;

@ConfigSerializable
public class MessagingConfig {

    @Comment("""
            Enables cross-server messaging. The elected command owner registers Discord commands, and the node selected by a command handles it.
            Configure this on every node using the same messaging transport.""")
    public boolean enabled = false;

    @Comment("""
            The messaging transport to use. All servers in a network must use the same backend.
            REDIS uses Redis Pub/Sub and can be used with separate SQL databases.
            SQL polls the messaging table and requires all servers to share the same SQL database and SQL table prefix.
            For multiple Discord bots, isolate each bot's network with a different Redis channel or SQL table prefix.""")
    public MessagingBackend backend = MessagingBackend.REDIS;

    @Comment("""
            A unique identifier within this bot's messaging network. Use this value as a message recipient; it must be 128 characters or fewer.
            When every server is a backend, the alphabetically first live server ID is elected to register Discord commands.
            Also exposed as the %messaging_server_id% placeholder. Could be useful for making chat logs into server-specific thread.
            """)
    public String serverId = "";

    @Comment("Redis connection options for cross-server messages.")
    public Redis redis = new Redis();

    @ConfigSerializable
    public static class Redis {

        public String host = "localhost";
        public int port = 6379;
        public String username = "";
        public String password = "";
        public int database = 0;
        public boolean ssl = false;

        @Comment("The Redis Pub/Sub channel shared by all DiscordSRV servers in this network.")
        public String channel = "discordsrv:messaging";
    }
}
