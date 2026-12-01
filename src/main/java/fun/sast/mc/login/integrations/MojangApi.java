package fun.sast.mc.login.integrations;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import javax.net.ssl.HttpsURLConnection;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static fun.sast.mc.login.Sast_login.LOGGER;
import static fun.sast.mc.login.config.Config.gson;

public class MojangApi {
    public static UUID getUuid(String username) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) URI
                .create("https://api.minecraftservices.com/minecraft/profile/lookup/name/" + username)
                .toURL().openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);

        try {
            int response = connection.getResponseCode();
            if (response == HttpURLConnection.HTTP_NO_CONTENT || response == HttpURLConnection.HTTP_NOT_FOUND) {
                LOGGER.debug("Player {} not found", username);
                return null;
            }
            if (response != HttpURLConnection.HTTP_OK) {
                throw new IOException("Unexpected Mojang API response " + response + " for player " + username);
            }
            try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject profile = gson.fromJson(reader, JsonObject.class);
                if (profile == null || !profile.has("id")) {
                    throw new IOException("Mojang API response has no profile ID for " + username);
                }
                String uuid = profile.get("id").getAsString();
                return UUID.fromString(uuid.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
            } catch (JsonParseException | IllegalArgumentException e) {
                throw new IOException("Invalid Mojang API response for player " + username, e);
            }
        } finally {
            connection.disconnect();
        }
    }
}
