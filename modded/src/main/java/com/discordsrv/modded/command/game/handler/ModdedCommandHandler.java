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

package com.discordsrv.modded.command.game.handler;

import com.discordsrv.common.command.game.abstraction.command.GameCommand;
import com.discordsrv.common.command.game.abstraction.handler.ICommandHandler;
import com.discordsrv.common.command.game.abstraction.handler.util.BrigadierUtil;
import com.discordsrv.common.command.game.abstraction.sender.ICommandSender;
import com.discordsrv.common.permission.game.Permission;
import com.discordsrv.modded.ModdedDiscordSRV;
import com.discordsrv.modded.accessor.CommandDispatcherAccessor;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;

//? if minecraft: >=26.4 {
//? if fabric {
import net.fabricmc.fabric.api.permission.v1.*;
//? }
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.arguments.*;
import net.minecraft.commands.suggestions.CustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.server.permissions.*;
//? }

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class ModdedCommandHandler implements ICommandHandler {

    private final ModdedDiscordSRV discordSRV;
    private final Set<GameCommand> commands = new HashSet<>();

    public ModdedCommandHandler(ModdedDiscordSRV discordSRV) {
        this.discordSRV = discordSRV;

        //? if fabric
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerAll());
        //? if neoforge
        //net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent event) -> registerAll());
    }

    //? if minecraft: >=26.4 {
    private ICommandSender getSender(CommandSourceStack source) {
        net.minecraft.world.entity.Entity entity = source.getEntity();
        if (entity instanceof net.minecraft.server.level.ServerPlayer player) {
            return discordSRV.playerProvider().player(player);
        }
        return discordSRV.console();
    }

    private java.util.function.Predicate<CommandSourceStack> getPermissionChecker(Permission permission) {
        int defaultLevel = permission.requiresOpByDefault() ? 4 : 0;
        //? if fabric {
        return PermissionPredicates.require(
                PermissionNode.of(ModdedDiscordSRV.id("discordsrv", permission.permissionNode())),
                PermissionLevel.byId(defaultLevel)
        );
        //? } else {
/*//        return new PermissionProviderCheck<>(new PermissionCheck.Require(DiscordSRVNeoForgePermissionAPI.allPermissions.get(permission).node()));
        // Currently, NeoForge doesn't support 26.4 new permission checks.
        return new PermissionProviderCheck<>(permission.requiresOpByDefault() ? CommandPermissionLevels.LEVEL_OWNERS : PermissionCheck.AlwaysPass.INSTANCE);
        *///? }
    }

    private ArgumentType<?> convertArgumentType(GameCommand command) {
        double min = command.getMinValue();
        double max = command.getMaxValue();
        return switch (command.getArgumentType()) {
            case INTEGER -> IntegerArgument.integer((int) min, (int) max);
            case LONG -> LongArgument.longArg((long) min, (long) max);
            case FLOAT -> FloatArgument.floatArg((float) min, (float) max);
            case DOUBLE -> DoubleArgument.doubleArg(min, max);
            case STRING -> StringArgument.string();
            case STRING_WORD -> StringArgument.word();
            case STRING_GREEDY -> StringArgument.greedyString();
            case BOOLEAN -> BooleanArgument.bool();
            default -> throw new IllegalArgumentException("Not an argument node: " + command.getArgumentType());
        };
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private SuggestionProvider<CommandSourceStack> convertSuggestionProvider(GameCommand command) {
        SuggestionProvider<?> provider = SuggestionProviders.serverOnly((server, context, builder) -> {
            try {
                net.minecraft.world.entity.Entity entity = context.getSource().entity();
                ICommandSender sender = entity instanceof net.minecraft.server.level.ServerPlayer player ? discordSRV.playerProvider().player(player) : discordSRV.console();
                command.getSuggester().suggestValues(sender, BrigadierUtil.getArgumentMapper(context), builder.getRemaining()).forEach(builder::suggest);
            } catch (Throwable t) {
                discordSRV.logger().error("Error while suggesting values for command " + command.getLabel(), t);
            }
            return builder.buildFuture();
        });
        SuggestionProvider<?> wrappedProvider = CustomSuggestion.castOrThrow(provider).cast();
        return (SuggestionProvider) wrappedProvider;
    }
    //? } else {
    /*private ICommandSender getSender(net.minecraft.commands.SharedSuggestionProvider source) {
        if (source instanceof CommandSourceStack) {
            net.minecraft.world.entity.Entity playerEntity = ((CommandSourceStack) source).getEntity();
            if (playerEntity instanceof net.minecraft.server.level.ServerPlayer player) {
                return discordSRV.playerProvider().player(player);
            } else {
                return discordSRV.console();
            }
        }
        return null;
    }

    private Predicate<CommandSourceStack> getPermissionChecker(Permission permission) {
        return source -> {
            ICommandSender commandSender = getSender(source);
            return commandSender != null && commandSender.hasPermission(permission);
        };
    }
    *///? }

    @Override
    public void registerCommand(GameCommand command) {
        commands.add(command);
        //? if minecraft: >=26.4 {
        LiteralCommandNode<CommandSourceStack> node = BrigadierUtil.convertToBrigadier(discordSRV, command, this::getSender, this::getPermissionChecker, this::convertArgumentType, this::convertSuggestionProvider);
        //? } else {
        /*LiteralCommandNode<CommandSourceStack> node = BrigadierUtil.convertToBrigadier(discordSRV, command, this::getSender, this::getPermissionChecker);
        *///? }
        ((CommandDispatcherAccessor) discordSRV.getServer().getCommands()).discordsrv$registerCommand(node, false);
    }

    private void registerAll() {
        ((CommandDispatcherAccessor) discordSRV.getServer().getCommands()).discordsrv$registerCommands(commands.stream().map(command -> {
            //? if minecraft: >=26.4 {
            return BrigadierUtil.convertToBrigadier(discordSRV, command, this::getSender, this::getPermissionChecker, this::convertArgumentType, this::convertSuggestionProvider);
            //?} else {
            /*return BrigadierUtil.convertToBrigadier(discordSRV, command, this::getSender, this::getPermissionChecker);
            *///?}
        }).collect(Collectors.toSet()), true);
    }
}
