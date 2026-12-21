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
import com.discordsrv.common.core.scheduler.ServerScheduler;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Comment;

@ConfigSerializable
public class ServerTpsWarningConfig extends AbstractServerAlertConfig {

    @Comment("Warn when measured ticks per second stay below this value (greater than 0 and at most 20)")
    public double threshold = 15;

    @Comment("How many seconds TPS must stay below the threshold before warning (minimum 1)")
    public int durationSeconds = 30;

    @Comment("""
            Placeholders:
            %watchdog_tps% - Measured ticks per second
            %watchdog_tps_threshold% - Configured TPS threshold
            %watchdog_elapsed% - Measured seconds below the threshold
            %watchdog_date:'timestamp'% - The time the warning triggered""")
    public SendableDiscordMessageTemplate format = new SendableDiscordMessageTemplate(
            SendableDiscordMessage.builder().setContent(
                    ":warning: **Low server TPS:** TPS is %watchdog_tps% and has been below "
                    + "%watchdog_tps_threshold% for %watchdog_elapsed% seconds."
            )
    );

    @Override
    public boolean enabled() {
        return enabled && threshold > 0 && threshold <= ServerScheduler.TICKS_PER_SECOND;
    }

    @Override
    public SendableDiscordMessageTemplate format() {
        return format;
    }
}
