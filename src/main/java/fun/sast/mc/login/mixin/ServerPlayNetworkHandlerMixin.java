package fun.sast.mc.login.mixin;

import fun.sast.mc.login.utils.PlayerAuth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >= 26.1 {
/*import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
*///?} else {
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
//? if < 1.14.4 || 1.15 || 1.15.1 {
/*import net.minecraft.server.network.packet.ChatMessageC2SPacket;
import net.minecraft.server.network.packet.PlayerMoveC2SPacket;
import net.minecraft.server.network.packet.SpectatorTeleportC2SPacket;
*///?} else {
import net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.SpectatorTeleportC2SPacket;
//?}
//?}

//? if >= 26.1 {
/*@Mixin(ServerGamePacketListenerImpl.class)
*///?} else {
@Mixin(ServerPlayNetworkHandler.class)
//?}
public abstract class ServerPlayNetworkHandlerMixin {
    @Shadow
    //? if >= 26.1 {
    /*public ServerPlayer player;
    *///?} else {
    public ServerPlayerEntity player;
    //?}

    @Unique
    private long sastLogin$lastPositionCorrection;

    //? if >= 26.1 {
    /*@Inject(method = "handleChat", at = @At("HEAD"), cancellable = true)
    private void onPlayerChat(ServerboundChatPacket packet, CallbackInfo ci) {
    *///?} else {
    //? if >= 1.16 && < 1.18 {
    /*@Inject(method = "onGameMessage", at = @At("HEAD"), cancellable = true)
    *///?} else {
    @Inject(method = "onChatMessage", at = @At("HEAD"), cancellable = true)
    //?}
    private void onPlayerChat(ChatMessageC2SPacket packet, CallbackInfo ci) {
    //?}
        //? if < 1.19 {
        /*if (packet.getChatMessage().trim().startsWith("/")) {
            return; // Older clients send commands through their chat packet.
        }
        *///?}
        sastLogin$blockUnauthenticated(ci);
    }

    @Inject(
            //? if >= 26.1 {
            /*method = "handleMovePlayer",
            *///?} else {
            method = "onPlayerMove",
            //?}
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    //? if >= 26.1 {
                    /*target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"
                    *///?} else if < 1.19.4 {
                    /*target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/server/world/ServerWorld;)V"
                    *///?} else {
                    target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/server/world/ServerWorld;)V"
                    //?}
            ),
            cancellable = true
    )
    //? if >= 26.1 {
    /*private void onPlayerMove(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
    *///?} else {
    private void onPlayerMove(PlayerMoveC2SPacket packet, CallbackInfo ci) {
    //?}
        PlayerAuth auth = (PlayerAuth) player;
        if (auth.sastLogin$isAuthenticated()) {
            return;
        }
        long now = System.nanoTime();
        if (sastLogin$lastPositionCorrection == 0 || now - sastLogin$lastPositionCorrection >= 20_000_000) {
            auth.sastLogin$sendAuthMessage();
            //? if >= 26.1 {
            /*player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            *///?} else if >= 1.17 {
            player.networkHandler.requestTeleport(player.getX(), player.getY(), player.getZ(), player.getYaw(), player.getPitch());
            //?} else if >= 1.15 {
            /*player.networkHandler.requestTeleport(player.getX(), player.getY(), player.getZ(), player.yaw, player.pitch);
            *///?} else {
            /*player.networkHandler.requestTeleport(player.x, player.y, player.z, player.yaw, player.pitch);
            *///?}
            sastLogin$lastPositionCorrection = now;
        }
        ci.cancel();
    }

    //? if >= 26.1 {
    /*@Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
    private void onSpectatorTeleport(ServerboundTeleportToEntityPacket packet, CallbackInfo ci) {
    *///?} else {
    @Inject(method = "onSpectatorTeleport", at = @At("HEAD"), cancellable = true)
    private void onSpectatorTeleport(SpectatorTeleportC2SPacket packet, CallbackInfo ci) {
    //?}
        sastLogin$blockUnauthenticated(ci);
    }

    @Unique
    private void sastLogin$blockUnauthenticated(CallbackInfo ci) {
        PlayerAuth auth = (PlayerAuth) player;
        if (!auth.sastLogin$isAuthenticated()) {
            auth.sastLogin$sendAuthMessage();
            ci.cancel();
        }
    }
}
