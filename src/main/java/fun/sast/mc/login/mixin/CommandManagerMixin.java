package fun.sast.mc.login.mixin;

//? if >= 26.1 {
/*import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
*///?} else {
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
//?}
import com.mojang.brigadier.ParseResults;
import fun.sast.mc.login.utils.PlayerAuth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if < 1.19.2 {
/*import fun.sast.mc.login.Sast_login;
*///?}

//? if >= 26.1 {
/*@Mixin(Commands.class)
*///?} else {
@Mixin(CommandManager.class)
//?}
public class CommandManagerMixin {
    //? if >= 26.1 {
    /*@Inject(method = "performCommand(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
    private void checkCanUseCommands(ParseResults<CommandSourceStack> parseResults, String command, CallbackInfo ci) {
        if (sastLogin$shouldBlock(parseResults.getContext().getSource().getEntity(), command)) {
            ci.cancel();
        }
    }
    *///?} else if >= 1.20.3 {
    @Inject(method = "execute(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
    private void checkCanUseCommands(ParseResults<ServerCommandSource> parseResults, String command, CallbackInfo ci) {
        if (sastLogin$shouldBlock(parseResults.getContext().getSource().getEntity(), command)) {
            ci.cancel();
        }
    }
    //?} else if >= 1.19.1 {
    /*@Inject(method = "execute(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true)
    private void checkCanUseCommands(ParseResults<ServerCommandSource> parseResults, String command, CallbackInfoReturnable<Integer> cir) {
        if (sastLogin$shouldBlock(parseResults.getContext().getSource().getEntity(), command)) {
            cir.setReturnValue(0);
        }
    }
    *///?} else {
    /*@Inject(method = "execute(Lnet/minecraft/server/command/ServerCommandSource;Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true)
    private void checkCanUseCommands(ServerCommandSource source, String command, CallbackInfoReturnable<Integer> cir) {
        if (sastLogin$shouldBlock(source.getEntity(), command)) {
            cir.setReturnValue(0);
        }
    }
    *///?}

    //? if < 1.19.2 {
    /*@Inject(method = "<init>", at = @At("RETURN"))
    private void registerCommands(CallbackInfo ci) {
        Sast_login.registerCommands(((CommandManager) (Object) this).getDispatcher());
    }
    *///?}

    @Unique
    private boolean sastLogin$shouldBlock(Object entity, String command) {
        if (!(entity instanceof PlayerAuth)) {
            return false;
        }
        PlayerAuth player = (PlayerAuth) entity;
        if (player.sastLogin$isAuthenticated() || command.startsWith("bind ") || command.startsWith("/bind ")) {
            return false;
        }
        player.sastLogin$sendAuthMessage();
        return true;
    }
}
