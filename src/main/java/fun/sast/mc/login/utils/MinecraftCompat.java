package fun.sast.mc.login.utils;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

//? if >= 26.1 {
/*import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
*///?} else {
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameMode;
//? if < 1.14.3 {
/*import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
*///?} else if < 1.16 {
/*import net.minecraft.text.Text;
import net.minecraft.text.LiteralText;
*///?} else {
import net.minecraft.text.MutableText;
//? if < 1.19 {
/*import net.minecraft.text.LiteralText;
*///?} else {
import net.minecraft.text.Text;
//?}
//?}
//?}

public final class MinecraftCompat {
    private MinecraftCompat() {
    }

    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    //? if >= 26.1 {
    /*public static Component text(String message) {
        return Component.literal(message);
    }
    *///?} else if < 1.14.3 {
    /*public static Component text(String message) {
        return new TextComponent(message);
    }
    *///?} else if < 1.16 {
    /*public static Text text(String message) {
        return new LiteralText(message);
    }
    *///?} else {
    public static MutableText text(String message) {
        //? if < 1.19 {
        /*return new LiteralText(message);
        *///?} else {
        return Text.literal(message);
        //?}
    }
    //?}

    //? if >= 26.1 {
    /*public static void setSpectator(ServerPlayer player) {
        player.setGameMode(GameType.SPECTATOR);
    }

    public static void setSurvival(ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
    }

    public static void feedback(CommandSourceStack source, String message) {
        source.sendSuccess(() -> text(message), false);
    }

    public static void error(CommandSourceStack source, String message) {
        source.sendFailure(text(message));
    }
    *///?} else {
    public static void setSpectator(ServerPlayerEntity player) {
        setGameMode(player, GameMode.SPECTATOR);
    }

    public static void setSurvival(ServerPlayerEntity player) {
        setGameMode(player, GameMode.SURVIVAL);
    }

    private static void setGameMode(ServerPlayerEntity player, GameMode mode) {
        //? if < 1.17 {
        /*player.setGameMode(mode);
        *///?} else {
        player.changeGameMode(mode);
        //?}
    }

    public static void feedback(ServerCommandSource source, String message) {
        //? if < 1.20 {
        /*source.sendFeedback(text(message), false);
        *///?} else {
        source.sendFeedback(() -> text(message), false);
        //?}
    }

    public static void error(ServerCommandSource source, String message) {
        source.sendError(text(message));
    }
    //?}
}
