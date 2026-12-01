package fun.sast.mc.login.utils;

//? if >= 26.1 {
/*import net.minecraft.server.level.ServerPlayer;
*///?} else {
import net.minecraft.server.network.ServerPlayerEntity;
//?}

import java.io.IOException;
import java.util.UUID;

import static fun.sast.mc.login.integrations.MojangApi.getUuid;
import static fun.sast.mc.login.utils.MinecraftCompat.offlineUuid;

public class PremiumChecker {
    //? if >= 26.1 {
    /*public static boolean isPremium(ServerPlayer player) throws IOException {
        String username = player.getGameProfile().name();
        UUID uuid = player.getUUID();
    *///?} else {
    public static boolean isPremium(ServerPlayerEntity player) throws IOException {
        //? if < 1.21.9 {
        /*String username = player.getGameProfile().getName();
        *///?} else {
        String username = player.getGameProfile().name();
        //?}
        UUID uuid = player.getUuid();
    //?}
        return !uuid.equals(offlineUuid(username)) && uuid.equals(getUuid(username));
    }
}
