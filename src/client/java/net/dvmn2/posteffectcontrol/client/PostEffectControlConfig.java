package net.dvmn2.posteffectcontrol.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.dvmn2.posteffectcontrol.client.util.AtomicFiles;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Player-side settings, stored in {@code config/posteffectcontrol.json}. The server can never override them.
 */
public final class PostEffectControlConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(PostEffectControlClient.MOD_ID);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "posteffectcontrol.json";

    private static @Nullable PostEffectControlConfig instance;

    /**
     * Whether effects are drawn at all.
     */
    public boolean enabled = true;

    /**
     * Ceiling for the intensity of any effect, 0..1.
     */
    public float maxIntensity = 1.0f;

    /**
     * Hide effects marked as flashing (a risk for people with photosensitive epilepsy).
     */
    public boolean reduceFlashing = false;

    /**
     * Whether the server may use effects from the player's resource packs: their list (names and parameters)
     * is reported to the server and they are drawn. On by default; the player can turn it off.
     */
    public boolean allowPackEffects = true;

    /**
     * Returns the config, loading it from disk on first use.
     */
    public static synchronized PostEffectControlConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    /**
     * Writes the current config to disk.
     */
    public static synchronized void save() {
        Path file = path();
        try {
            AtomicFiles.writeAtomically(file, GSON.toJson(get()).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            LOGGER.warn("Could not save {}", file, ex);
        }
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    private static PostEffectControlConfig load() {
        Path file = path();
        if (!Files.isRegularFile(file)) {
            return new PostEffectControlConfig();
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            PostEffectControlConfig loaded = GSON.fromJson(reader, PostEffectControlConfig.class);
            if (loaded == null) {
                return new PostEffectControlConfig();
            }
            loaded.maxIntensity = Float.isFinite(loaded.maxIntensity)
                    ? Math.max(0f, Math.min(1f, loaded.maxIntensity)) : 1f;
            return loaded;
        } catch (IOException | JsonParseException ex) {
            LOGGER.warn("Could not read {}, using defaults", file, ex);
            return new PostEffectControlConfig();
        }
    }
}
