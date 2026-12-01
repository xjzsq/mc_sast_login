package fun.sast.mc.login.utils;

import com.google.common.io.Files;
import net.minecraft.server.MinecraftServer;
//? if >= 26.1 {
/*import net.minecraft.world.level.storage.LevelResource;
*///?} else if >= 1.16 {
import net.minecraft.util.WorldSavePath;
//?} else {
/*import net.minecraft.world.dimension.DimensionType;
*///?}

import java.io.File;
import java.io.IOException;
import java.util.UUID;

import static fun.sast.mc.login.Sast_login.LOGGER;
import static fun.sast.mc.login.utils.MinecraftCompat.offlineUuid;

public class PlayerDataMigration {
    public static boolean canMigrate(MinecraftServer server, String offlineUsername) {
        UUID offlineUuid = offlineUuid(offlineUsername);
        // 检查玩家数据文件是否存在
        File playerDataDir = playerDataDir(server);
        File playerDataFile = new File(playerDataDir, offlineUuid + ".dat");
        return playerDataFile.exists();
    }
    public static boolean migrate(MinecraftServer server, UUID onlineUuid, String offlineUsername) {
        UUID offlineUuid = offlineUuid(offlineUsername);

        File playerDataDir = playerDataDir(server);
        //? if >= 26.1 {
        /*File advancementsDir = server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).toFile();
        File statsDir = server.getWorldPath(LevelResource.PLAYER_STATS_DIR).toFile();
        *///?} else if >= 1.16 {
        File advancementsDir = server.getSavePath(WorldSavePath.ADVANCEMENTS).toFile();
        File statsDir = server.getSavePath(WorldSavePath.STATS).toFile();
        //?} else {
        /*File advancementsDir = worldDirectory(server, "advancements");
        File statsDir = worldDirectory(server, "stats");
        *///?}

        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);

        boolean dataMoved = moveFiles(playerDataDir, offlineUuid.toString(), onlineUuid.toString(), ".dat", "player data", timestamp);
        boolean advancementsMoved = moveFiles(advancementsDir, offlineUuid.toString(), onlineUuid.toString(), ".json", "advancements", timestamp);
        boolean statsMoved = moveFiles(statsDir, offlineUuid.toString(), onlineUuid.toString(), ".json", "stats", timestamp);
        return dataMoved || advancementsMoved || statsMoved;
    }

    private static File playerDataDir(MinecraftServer server) {
        //? if >= 26.1 {
        /*return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).toFile();
        *///?} else if >= 1.16 {
        return server.getSavePath(WorldSavePath.PLAYERDATA).toFile();
        //?} else {
        /*return worldDirectory(server, "playerdata");
        *///?}
    }

    //? if < 1.16 {
    /*private static File worldDirectory(MinecraftServer server, String directory) {
        return new File(server.getWorld(DimensionType.OVERWORLD).getSaveHandler().getWorldDir(), directory);
    }
    *///?}

    public static boolean moveFiles(File parent, String fromUuid, String toUuid, String extName, String kind, String timestamp) {
        File fromFile = new File(parent, fromUuid + extName);
        File toFile = new File(parent, toUuid + extName);
        try {
            if (!fromFile.exists()) {
                LOGGER.info("No offline {} found for {}", kind, fromUuid);
                return false; // 离线数据文件不存在，无法迁移
            }
            if (toFile.exists()) {
                File backupFile = new File(parent, toUuid + "_backup" + timestamp + extName);
                Files.copy(toFile.toPath().toFile(), backupFile);
                LOGGER.info("Backed up existing online {} for {} to {}", kind, toUuid, backupFile.getName());
            }
            Files.copy(fromFile.toPath().toFile(), toFile.toPath().toFile());
            LOGGER.info("Successfully migrated {} from {} to {}", kind, fromUuid, toUuid);
            // 移动离线数据到 _offline_backup
            File backupFromFile = new File(parent, fromUuid + "_offline_backup" + timestamp + extName);
            LOGGER.info("Moving original offline {} for {} to {}", kind, fromUuid, backupFromFile.getName());
            Files.move(fromFile.toPath().toFile(), backupFromFile);
            return true;
        } catch (IOException e) {
            LOGGER.error("Failed to migrate {} from {} to {}: {}", kind, fromUuid, toUuid, e.getMessage());
            return false;
        }
    }
}
