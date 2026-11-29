//? if < 1.19.2 {
/*package fun.sast.mc.login.mixin;

import fun.sast.mc.login.Sast_login;
import net.minecraft.server.dedicated.MinecraftDedicatedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftDedicatedServer.class)
public abstract class DedicatedServerMixin {
    @Inject(method = "setupServer", at = @At("RETURN"))
    private void sastLogin$onServerStarted(CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) {
            Sast_login.startCallback((MinecraftDedicatedServer) (Object) this);
        }
    }

    @Inject(method = "shutdown", at = @At("HEAD"))
    private void sastLogin$onServerStopping(CallbackInfo ci) {
        Sast_login.stopCallback();
    }
}
*///?}
