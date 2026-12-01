package fun.sast.mc.login.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 26.1 {
/*import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
*///?} else {
import net.minecraft.server.network.ServerLoginNetworkHandler;
//? if < 1.14.4 || 1.15 || 1.15.1 {
/*import net.minecraft.server.network.packet.LoginHelloC2SPacket;
*///?} else {
import net.minecraft.network.packet.c2s.login.LoginHelloC2SPacket;
//?}
//?}

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import static fun.sast.mc.login.Sast_login.LOGGER;
import static fun.sast.mc.login.integrations.MojangApi.getUuid;

//? if >= 26.1 {
/*@Mixin(ServerLoginPacketListenerImpl.class)
*///?} else {
@Mixin(ServerLoginNetworkHandler.class)
//?}
public abstract class ServerLoginNetworkHandlerMixin {
    @Unique
    private static final Pattern SAST_LOGIN_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{1,16}$");

    //? if >= 26.1 {
    /*@ModifyExpressionValue(method = "handleHello", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;usesAuthentication()Z"))
    private boolean useOnlineAuthentication(boolean onlineMode, ServerboundHelloPacket packet) {
    *///?} else {
    @ModifyExpressionValue(method = "onHello", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;isOnlineMode()Z"))
    private boolean useOnlineAuthentication(boolean onlineMode, LoginHelloC2SPacket packet) {
    //?}
        if (!onlineMode) {
            return false;
        }
        //? if < 1.19 {
        /*String username = packet.getProfile().getName();
        *///?} else {
        String username = packet.name();
        //?}
        if (!SAST_LOGIN_USERNAME.matcher(username).matches()) {
            return false;
        }
        try {
            UUID onlineUuid = getUuid(username);
            if (onlineUuid == null) {
                return false;
            }

            // Client-provided UUIDs only select the login flow. Mojang verifies the session.
            //? if < 1.19.1 {
            /*return true;
            *///?} else if < 1.20.2 {
            /*return packet.profileId().filter(onlineUuid::equals).isPresent();
            *///?} else {
            return onlineUuid.equals(packet.profileId());
            //?}
        } catch (IOException e) {
            LOGGER.warn("Unable to look up Mojang account for {}", username, e);
            return true;
        }
    }
}
