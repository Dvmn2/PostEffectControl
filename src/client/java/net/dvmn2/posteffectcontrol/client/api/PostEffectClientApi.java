package net.dvmn2.posteffectcontrol.client.api;

import java.util.List;
import java.util.regex.Pattern;

/**
 * API of PostEffectControl for other client mods. Obtain it with:
 * <pre>{@code
 * PostEffectClientApi api = PostEffectControlClient.getApi();
 * }</pre>
 * Every method must be called from the client thread; any other thread causes an
 * {@link IllegalStateException}. Arguments must not be null.
 * <p>
 * Local layers added through this API are drawn by the same renderer as the layers of the server, so every
 * safety setting of the player applies to them: {@code /pe off}, the maximum intensity, the hiding of flashing
 * effects and the ban on pack effects. The API cannot change these settings. Local layers are never reported to the server, are cleared when the player leaves a server,
 * and are not saved. An error of a local effect while drawing is reported to the server like any other
 * effect error.
 */
public interface PostEffectClientApi {

    /**
     * Duration meaning "never expires" (any negative value).
     */
    long DURATION_INFINITE = -1L;

    /**
     * Longest finite duration (31 days); longer values are clamped.
     */
    long MAX_DURATION_MILLIS = 31L * 24L * 60L * 60L * 1000L;

    /**
     * Largest number of local layers active at once.
     */
    int MAX_LOCAL_LAYERS = 32;

    /**
     * Valid owner: lowercase letters, digits, '_', '.', '-', 1 to 32 characters. Use your mod id.
     */
    Pattern OWNER_PATTERN = Pattern.compile("[a-z0-9_.-]{1,32}");

    /**
     * Valid layer name: lowercase letters, digits, '_', '.', '-', 1 to 48 characters.
     */
    Pattern NAME_PATTERN = Pattern.compile("[a-z0-9_.-]{1,48}");

    /**
     * Adds a local layer, or updates the layer with the same owner and name.
     *
     * @param owner          the calling mod, see {@link #OWNER_PATTERN}
     * @param name           layer name, unique within the owner, see {@link #NAME_PATTERN}
     * @param effect         built-in effect name (see {@link #getBuiltInEffects()}) or a resource pack effect id
     *                       {@code namespace:path}; case is ignored
     * @param durationMillis duration in milliseconds, or {@link #DURATION_INFINITE} (any negative value);
     *                       clamped to {@link #MAX_DURATION_MILLIS}; zero is rejected
     * @param options        optional parameters
     * @return {@link ApplyResult#OK} when added, otherwise the reason why not
     * @throws IllegalStateException when not called from the client thread
     */
    ApplyResult apply(String owner, String name, String effect, long durationMillis, EffectOptions options);

    /**
     * Adds a local layer with default options.
     *
     * @see #apply(String, String, String, long, EffectOptions)
     */
    default ApplyResult apply(String owner, String name, String effect, long durationMillis) {
        return apply(owner, name, effect, durationMillis, EffectOptions.defaults());
    }

    /**
     * Removes a local layer; it fades out with its fade-out time.
     *
     * @param owner the calling mod
     * @param name  layer name
     * @return true when an active layer was removed, false when there was none (or the arguments are invalid)
     * @throws IllegalStateException when not called from the client thread
     */
    boolean remove(String owner, String name);

    /**
     * Removes every local layer of the owner.
     *
     * @param owner the calling mod
     * @return number of layers removed
     * @throws IllegalStateException when not called from the client thread
     */
    int clear(String owner);

    /**
     * Whether the owner has an active local layer with this name.
     *
     * @throws IllegalStateException when not called from the client thread
     */
    boolean has(String owner, String name);

    /**
     * Returns the layers on the screen (from the server and local) in drawing order, including layers that
     * are fading out.
     *
     * @return an immutable list
     * @throws IllegalStateException when not called from the client thread
     */
    List<LayerInfo> getLayers();

    /**
     * Returns the names of the built-in effects.
     *
     * @return an immutable list
     */
    List<String> getBuiltInEffects();

    /**
     * Returns the ids of the effects found in the player's resource packs. The list is empty while the player
     * has pack effects turned off.
     *
     * @return an immutable list
     * @throws IllegalStateException when not called from the client thread
     */
    List<String> getPackEffects();

    /**
     * Whether the player has effects switched on ({@code /pe on}). While it is false nothing is drawn.
     *
     * @throws IllegalStateException when not called from the client thread
     */
    boolean isEnabled();

    /**
     * Returns the player's ceiling for the intensity of any effect, 0..1.
     *
     * @throws IllegalStateException when not called from the client thread
     */
    float getMaxIntensity();

    /**
     * Whether the player hides flashing effects.
     *
     * @throws IllegalStateException when not called from the client thread
     */
    boolean isReduceFlashing();

    /**
     * Whether the player allows effects from resource packs.
     *
     * @throws IllegalStateException when not called from the client thread
     */
    boolean isPackEffectsAllowed();
}
