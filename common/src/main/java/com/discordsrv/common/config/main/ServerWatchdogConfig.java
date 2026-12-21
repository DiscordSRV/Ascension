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

package com.discordsrv.common.config.main;

import com.discordsrv.api.discord.entity.message.SendableDiscordMessage;
import com.discordsrv.api.discord.entity.message.SendableDiscordMessageTemplate;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Comment;

@ConfigSerializable
public class ServerWatchdogConfig extends AbstractServerAlertConfig {

    @Comment("Seconds without server ticks before sending an alert (minimum 10)")
    public int timeoutSeconds = 60;

    @Comment("""
            Placeholders:
            %watchdog_timeout% - Configured timeout in seconds
            %watchdog_elapsed% - Measured seconds without ticks since the last tick or the start of monitoring
            %watchdog_last_tick:'timestamp'% - The time of the last observed tick, if available
            %watchdog_date:'timestamp'% - The time the watchdog triggered""")
    public SendableDiscordMessageTemplate format = new SendableDiscordMessageTemplate(
            SendableDiscordMessage.builder().setContent(
                    ":warning: **Server watchdog triggered:** No server ticks for %watchdog_elapsed% seconds "
                    + "(since %watchdog_last_tick:'timestamp'|text:'the watchdog started monitoring'%)."
            )
    );

    @Override
    public SendableDiscordMessageTemplate format() {
        return format;
    }
}
