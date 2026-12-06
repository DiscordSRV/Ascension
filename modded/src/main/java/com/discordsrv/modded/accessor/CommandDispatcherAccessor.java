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

package com.discordsrv.modded.accessor;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;

import java.util.Set;

@SuppressWarnings("unchecked")
public interface CommandDispatcherAccessor {

    CommandDispatcher<CommandSourceStack> discordsrv$getCommandDispatcher();
    void discordsrv$updateCommandTree();

    default void discordsrv$registerCommand(LiteralCommandNode<CommandSourceStack> node, boolean force) {
        CommandDispatcher<CommandSourceStack> dispatcher = discordsrv$getCommandDispatcher();
        if (dispatcher.getRoot().getChild(node.getName()) == null || force) {
            dispatcher.getRoot().addChild(node);
        }
        discordsrv$updateCommandTree();
    }

    default void discordsrv$registerCommands(Set<LiteralCommandNode<CommandSourceStack>> nodes, boolean force) {
        CommandDispatcher<CommandSourceStack> dispatcher = discordsrv$getCommandDispatcher();
        for (LiteralCommandNode<CommandSourceStack> node : nodes) {
            if (dispatcher.getRoot().getChild(node.getName()) == null || force) {
                dispatcher.getRoot().addChild(node);
            }
        }
        discordsrv$updateCommandTree();
    }
}
