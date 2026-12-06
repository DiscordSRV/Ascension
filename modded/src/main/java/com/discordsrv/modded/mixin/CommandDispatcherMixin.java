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
    *///? }
}
