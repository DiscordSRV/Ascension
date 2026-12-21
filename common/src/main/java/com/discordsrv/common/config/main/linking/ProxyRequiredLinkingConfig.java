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

package com.discordsrv.common.config.main.linking;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Comment;

import java.util.HashMap;
import java.util.Map;

@ConfigSerializable
public class ProxyRequiredLinkingConfig extends RequiredLinkingConfig {

    public TargetRequirementConfig proxyRequirements = new TargetRequirementConfig();

    public Map<String, TargetRequirementConfig> serverRequirements = new HashMap<>() {{
        put("example", new TargetRequirementConfig());
    }};

    @Comment("The server to send players to if a recheck finds they no longer meet their current server's linking requirements.\n" +
            "If this is left blank, players who fail a recheck will be kicked. Players who fail proxy requirements are always kicked.")
    public String lobbyServer = "";

    @ConfigSerializable
    public static class TargetRequirementConfig extends RequirementsConfig {}
}
