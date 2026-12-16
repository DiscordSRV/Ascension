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

import com.discordsrv.common.config.Config;
import com.discordsrv.common.config.configurate.annotation.Constants;
import com.discordsrv.common.config.main.MainConfig;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Comment;

@ConfigSerializable
public class ConnectionConfig implements Config {

    public static final String FILE_NAME = "connections.yaml";

    @Constants({MainConfig.FILE_NAME, "443", "https/wss"})
    public static final String HEADER = """
            DiscordSRV's configuration file for connections to different external services.
            This file is intended to contain connection details to services in order to keep them out of the %1
            and to serve as an easy way to identify and control what external connections are being used.
            
            All domains listed as "Requires a connection to" require port %2 (%3) unless otherwise specified
            
             ABSOLUTELY DO NOT SEND THIS FILE TO ANYONE - IT ONLY CONTAINS SECRETS
            """;

    @Override
    public final String getFileName() {
        return FILE_NAME;
    }

    public BotConfig bot = new BotConfig();

    public StorageConfig storage = new StorageConfig();

    public MinecraftAuthConfig minecraftAuth = new MinecraftAuthConfig();

    public AvatarServiceConfig avatarService = new AvatarServiceConfig();

    public UpdateConfig update = new UpdateConfig();

    @Comment("""
            This section contains configuration options for sending anonymous metrics to FastStats at %1
            We collect anonymous data about your server and plugin/mod usage to help us improve DiscordSRV and make better decisions about future development.
            There's also an optional error tracking feature that will send us crash reports and stack traces to help us fix bugs faster.

            FastStats' privacy policy and terms of service can be found at %2 and %3 respectively.""")
    @Constants.Comment({
            "https://faststats.dev/project/discordsrv-ascension/dashboards/discordsrv-metrics",
            "https://faststats.dev/privacy",
            "https://faststats.dev/tos"
    })
    public MetricsConfig metrics = new MetricsConfig();

    @Comment("Configuration options for the http proxy to use for all HTTP and WS connections. SOCKS is not supported")
    public HttpProxyConfig httpProxy = new HttpProxyConfig();
}
