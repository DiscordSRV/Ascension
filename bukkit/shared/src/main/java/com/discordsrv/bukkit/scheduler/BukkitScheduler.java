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

package com.discordsrv.bukkit.scheduler;

import com.discordsrv.api.task.Task;
import com.discordsrv.bukkit.BukkitDiscordSRV;
import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.core.scheduler.ServerScheduler;
import com.discordsrv.common.core.scheduler.StandardScheduler;
import com.discordsrv.common.util.TaskUtil;
import com.discordsrv.common.util.function.CheckedRunnable;
import com.discordsrv.common.util.function.CheckedSupplier;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;

import java.util.function.BiConsumer;

public class BukkitScheduler extends StandardScheduler implements ServerScheduler {

    protected final BukkitDiscordSRV discordSRV;

    public BukkitScheduler(BukkitDiscordSRV discordSRV) {
        super(discordSRV);
        this.discordSRV = discordSRV;
    }

    protected void checkDisable(Runnable task, BiConsumer<Server, Plugin> runNormal) {
        // Can't run tasks when disabling, so we'll push those to the bootstrap to run after disable
        if (!discordSRV.plugin().isEnabled() && discordSRV.status() == DiscordSRV.Status.SHUTTING_DOWN) {
            discordSRV.bootstrap().mainThreadTasksForDisable().add(task);
            return;
        }

        runNormal.accept(discordSRV.server(), discordSRV.plugin());
    }

    @Override
    public void runOnMainThread(@NotNull Runnable task) {
        checkDisable(task, (server, plugin) -> server.getScheduler().runTask(plugin, task));
    }

    @Override
    public void runOnMainThreadLaterInTicks(@NotNull Runnable task, int ticks) {
        checkDisable(task, (server, plugin) -> server.getScheduler().runTaskLater(plugin, task, ticks));
    }

    @Override
    public void runOnMainThreadAtFixedRateInTicks(@NotNull Runnable task, int initialTicks, int rateTicks) {
        checkDisable(task, (server, plugin) -> server.getScheduler().runTaskTimer(plugin, task, initialTicks, rateTicks));
    }

    @Override
    public void runAtEndOfEachTick(@NotNull Runnable task) {
        Class<? extends Event> tickEndEvent;
        try {
            tickEndEvent = Class.forName("com.destroystokyo.paper.event.server.ServerTickEndEvent").asSubclass(Event.class);
        } catch (ClassNotFoundException ignored) {
            ServerScheduler.super.runAtEndOfEachTick(task);
            return;
        }

        Listener listener = new Listener() {};
        discordSRV.server().getPluginManager().registerEvent(
                tickEndEvent, listener, EventPriority.MONITOR, (registered, event) -> task.run(), discordSRV.plugin()
        );
    }

    @Override
    public boolean isServerThread() {
        return discordSRV.server().isPrimaryThread();
    }

    public void runOnMainThread(CommandSender sender, Runnable task) {
        runOnMainThread(task);
    }

    @CheckReturnValue
    public Task<Void> executeOnMainThread(CommandSender sender, CheckedRunnable runnable) {
        return TaskUtil.runAsync(runnable, task -> runOnMainThread(sender, task));
    }

    @CheckReturnValue
    public <T> Task<T> supplyOnMainThread(CommandSender sender, CheckedSupplier<T> supplier) {
        return TaskUtil.supplyAsync(supplier, task -> runOnMainThread(sender, task));
    }
}
