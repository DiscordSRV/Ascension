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

package com.discordsrv.modded.mixin;

import com.discordsrv.modded.accessor.CommandDispatcherAccessor;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
public class CommandDispatcherMixin implements CommandDispatcherAccessor {
    //? if minecraft: >=26.4 {
    @Unique
    private static CommandDispatcher<CommandSourceStack> discordsrv$commandDispatcher;

    @Inject(method = "registerVanillaCommands", at = @At("TAIL"))
    private static void captureCommandDispatcher(CommandDispatcher<CommandSourceStack> dispatcher, Commands.CommandSelection commandSelection, CommandBuildContext context, CallbackInfo ci) {
        discordsrv$commandDispatcher = dispatcher;
    }

    public CommandDispatcher<CommandSourceStack> discordsrv$getCommandDispatcher() {
        return discordsrv$commandDispatcher;
    }

    @Override
    public void discordsrv$updateCommandTree() {
        ((CommandAccess) (Object) this).discordSrv$setParseBox(ParseBox.fromFullTree(discordsrv$getCommandDispatcher()));
        ((CommandAccess) (Object) this).discordSrv$setSuggestionBox(SuggestionBox.fromFullTree(discordsrv$getCommandDispatcher()));
    }

    //? } else {
    /*@Override
    public CommandDispatcher<CommandSourceStack> discordsrv$getCommandDispatcher() {
        return ((Commands) (Object) this).getDispatcher();
    }

    @Override
    public void discordsrv$updateCommandTree() {
        // No need to update the command tree for versions below 26.4.
    }
    *///? }
}
