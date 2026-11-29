//? if < 1.19.2 {
/*package fun.sast.mc.login.mixin;

import fun.sast.mc.login.Sast_login;
import net.minecraft.network.ClientConnection;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerManager.class)
public abstract class PlayerManagerMixin {
    @Inject(method = "onPlayerConnect", at = @At("TAIL"))
    private void sastLogin$onPlayerConnect(ClientConnection connection, ServerPlayerEntity player, CallbackInfo ci) {
        Sast_login.onPlayerJoin(player);
    }
}
*///?}
