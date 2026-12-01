package fun.sast.mc.login.commands;

import com.mojang.brigadier.CommandDispatcher;
import fun.sast.mc.login.utils.PlayerDataMigration;
import net.minecraft.server.MinecraftServer;
//? if >= 26.1 {
/*import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
*///?} else {
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;
//?}

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.string;
import static fun.sast.mc.login.utils.PremiumChecker.isPremium;
import static fun.sast.mc.login.utils.MinecraftCompat.error;
import static fun.sast.mc.login.utils.MinecraftCompat.feedback;
import static fun.sast.mc.login.utils.MinecraftCompat.text;

public class MigrateCommand {
    //? if >= 26.1 {
    /*public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
    *///?} else {
    public static void registerCommand(CommandDispatcher<ServerCommandSource> dispatcher) {
    //?}
        // 使用 /migrate <offline_username> 进行账号迁移
        dispatcher.register(literal("migrate")
                .then(argument("offline_username", string())
                        .executes(ctx -> {
                            try {
                                return migrate(ctx.getSource(), getString(ctx, "offline_username"));
                            } catch (IOException e) {
                                throw new RuntimeException(e);
                            }
                        }
                ))
                .executes(ctx -> {
                    feedback(ctx.getSource(), "Usage: /migrate <offline_username>");
                    return 0;
                }));
    }

    //? if >= 26.1 {
    /*private static int migrate(CommandSourceStack source, String offlineUsername) throws IOException {
        ServerPlayer player = source.getPlayer();
    *///?} else {
    private static int migrate(ServerCommandSource source, String offlineUsername) throws IOException {
        ServerPlayerEntity player = source.getEntity() instanceof ServerPlayerEntity
                ? (ServerPlayerEntity) source.getEntity()
                : null;
    //?}
        if (player == null) {
            error(source, "Command must be run by a player");
            return 0;
        }
        if (!isPremium(player)) {
            error(source, "仅限已验证的正版用户使用此命令");
            return 0;
        }

        //? if < 1.17.1 {
        /*MinecraftServer server = source.getMinecraftServer();
        *///?} else {
        MinecraftServer server = source.getServer();
        //?}

        if (!PlayerDataMigration.canMigrate(server, offlineUsername)) {
            error(source, "离线用户名 " + offlineUsername + " 不存在或没有可迁移的数据");
            return 0;
        }

        try {
            String kickReason = "正在进行账号迁移，请稍作等待后重新登录...";
            //? if >= 26.1 {
            /*player.connection.disconnect(text(kickReason));
            *///?} else {
            player.networkHandler.disconnect(text(kickReason));
            //?}
        } catch (Exception e) {
            feedback(source, "Failed to disconnect player: " + e.getMessage());
        }

        feedback(source, "Migrating data from offline username: " + offlineUsername
                + " to current account: " + player.getName().getString());

        //? if >= 26.1 {
        /*UUID onlineUuid = player.getUUID();
        *///?} else {
        UUID onlineUuid = player.getUuid();
        //?}
        final AtomicBoolean stillOnline = new AtomicBoolean(true);

        new Thread(() -> {
            final int MAX_WAIT_MS = 10_000; // 最大等待 10 秒
            final int POLL_INTERVAL_MS = 200; // 每 200ms 检查一次
            long start = System.currentTimeMillis();
            boolean observedOnline = true;
            while (System.currentTimeMillis() - start < MAX_WAIT_MS) {
                final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                final AtomicBoolean isOnlineNow = new AtomicBoolean(true);
                server.execute(() -> {
                    try {
                        //? if >= 26.1 {
                        /*isOnlineNow.set(server.getPlayerList().getPlayer(onlineUuid) != null);
                        *///?} else {
                        isOnlineNow.set(server.getPlayerManager().getPlayer(onlineUuid) != null);
                        //?}
                    } finally {
                        latch.countDown();
                    }
                });
                try {
                    // 等待主线程完成检查（最多等 1 秒）
                    latch.await(1, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }

                if (!isOnlineNow.get()) {
                    // 确认玩家已被移除，等额外几 tick 确保保存完成（例如 1 秒）
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                    observedOnline = false;
                    break;
                }

                // 仍然在线，短暂等待后重试
                try {
                    Thread.sleep(POLL_INTERVAL_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            stillOnline.set(observedOnline);
            server.execute(() -> {
                if (stillOnline.get()) {
                    error(source, "Player is still online after waiting. Account migration canceled.");
                    return;
                }
                try {
                    PlayerDataMigration.migrate(server, onlineUuid, offlineUsername);
                    feedback(source, "Account migration for username: " + offlineUsername);
                } catch (Exception e) {
                    error(source, "Account migration failed due to an error: " + e.getMessage());
                }
            });
        }, "sast-login-migrate-waiter-" + onlineUuid.toString()).start();

        return 1;
    }
}
