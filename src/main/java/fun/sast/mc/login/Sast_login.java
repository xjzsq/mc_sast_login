package fun.sast.mc.login;

import com.google.gson.JsonParseException;
import com.mojang.brigadier.CommandDispatcher;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import fun.sast.mc.login.commands.BindCommand;
import fun.sast.mc.login.commands.MigrateCommand;
import fun.sast.mc.login.utils.PlayerAuth;
import fun.sast.mc.login.utils.PlayersInfo;
import fun.sast.mc.login.utils.User;
import net.fabricmc.api.ModInitializer;
//? if >= 1.19.2 {
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
//?}
import net.minecraft.server.MinecraftServer;
//? if >= 26.1 {
/*import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandSourceStack;
*///?} else {
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
//?}
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static fun.sast.mc.login.config.Config.gson;
import static fun.sast.mc.login.utils.MinecraftCompat.setSpectator;
import static fun.sast.mc.login.utils.MinecraftCompat.setSurvival;
import static fun.sast.mc.login.utils.PremiumChecker.isPremium;

public class Sast_login implements ModInitializer {
    public static final String MOD_ID = "sast_login";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);
    private static HttpServer callbackServer;

    @Override
    public void onInitialize() {
        PlayersInfo.initialize();

        //? if >= 1.19.2 {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onPlayerJoin(handler.getPlayer()));
        ServerLifecycleEvents.SERVER_STARTED.register(Sast_login::startCallback);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stopCallback());
        //?}
    }

    //? if >= 26.1 {
    /*public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
    *///?} else {
    public static void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher) {
    //?}
        BindCommand.registerCommand(dispatcher);
        MigrateCommand.registerCommand(dispatcher);
    }

    //? if >= 26.1 {
    /*public static void onPlayerJoin(ServerPlayer player) {
        User existing = PlayersInfo.get(player.getUUID());
    *///?} else {
    public static void onPlayerJoin(ServerPlayerEntity player) {
        User existing = PlayersInfo.get(player.getUuid());
    //?}
        PlayerAuth auth = (PlayerAuth) player;
        if (existing == null) {
            setSpectator(player);
            auth.sastLogin$sendAuthMessage();
        } else {
            setSurvival(player);
            auth.sastLogin$setAuthenticated(true);
        }
    }

    public static void startCallback(MinecraftServer server) {
        String host = System.getProperty("sast_login.http.host", "127.0.0.1");
        int port = Integer.parseInt(System.getProperty("sast_login.http.port", "8004"));
        try {
            callbackServer = HttpServer.create(new InetSocketAddress(host, port), 0);
            callbackServer.createContext("/", exchange -> handleCallback(server, exchange));
            callbackServer.start();
            LOGGER.info("SAST login HTTP callback listening on {}:{}", host, callbackServer.getAddress().getPort());
        } catch (IOException e) {
            throw new IllegalStateException("Could not start the SAST login HTTP callback", e);
        }
    }

    public static void stopCallback() {
        if (callbackServer != null) {
            callbackServer.stop(0);
            callbackServer = null;
        }
    }

    private static void handleCallback(MinecraftServer server, HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "POST");
                respond(exchange, 405, "method not allowed");
                return;
            }

            User user;
            try (InputStreamReader reader = new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8)) {
                user = gson.fromJson(reader, User.class);
            } catch (JsonParseException e) {
                respond(exchange, 400, "invalid request");
                return;
            }
            if (user == null || user.getUuid() == null || (user.getSast_id() == null && user.getFeishu_id() == null)) {
                respond(exchange, 400, "invalid request");
                return;
            }

            try {
                boolean online = CompletableFuture.supplyAsync(() -> authenticateOnlinePlayer(server, user), server).get();
                if (online) {
                    respond(exchange, 200, "ok");
                } else {
                    respond(exchange, 400, "player not online");
                }
            } catch (ExecutionException e) {
                LOGGER.error("SAST login HTTP callback failed", e.getCause());
                respond(exchange, 500, "authentication failed");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                respond(exchange, 503, "server is stopping");
            }
        } finally {
            exchange.close();
        }
    }

    private static boolean authenticateOnlinePlayer(MinecraftServer server, User user) {
        //? if >= 26.1 {
        /*ServerPlayer player = server.getPlayerList().getPlayer(user.getUuid());
        *///?} else {
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(user.getUuid());
        //?}
        if (player == null) {
            return false;
        }
        try {
            completeAuth(player, user);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot verify the player's Minecraft profile", e);
        }
        return true;
    }

    //? if >= 26.1 {
    /*public static void completeAuth(ServerPlayer player, User user) throws IOException {
    *///?} else {
    public static void completeAuth(ServerPlayerEntity player, User user) throws IOException {
    //?}
        boolean premium = isPremium(player);
        if (premium && !PlayersInfo.exist(user.getUuid())) {
            PlayersInfo.put(user.getUuid(), user);
            LOGGER.info("User {} created", user.getUuid());
        }
        setSurvival(player);
        PlayerAuth auth = (PlayerAuth) player;
        if (premium) {
            auth.sastLogin$sendPremiumAuthOKMessage();
        } else {
            auth.sastLogin$sendAuthOKMessage();
        }
        auth.sastLogin$setAuthenticated(true);
    }

    private static void respond(HttpExchange exchange, int status, String response) throws IOException {
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream body = exchange.getResponseBody()) {
            body.write(bytes);
        }
    }
}
