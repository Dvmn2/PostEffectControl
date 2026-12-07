package net.dvmn2.posteffectcontrol.client.state;

import net.dvmn2.posteffectcontrol.client.PostEffectControlClient;
import net.dvmn2.posteffectcontrol.client.PostEffectControlConfig;
import net.dvmn2.posteffectcontrol.client.api.ApplyResult;
import net.dvmn2.posteffectcontrol.client.api.EffectOptions;
import net.dvmn2.posteffectcontrol.client.api.PostEffectClientApi;
import net.dvmn2.posteffectcontrol.client.network.SyncPayload;
import net.dvmn2.posteffectcontrol.client.shader.PackEffects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * State of the active layers: the layers of the server and the local layers added through the client API.
 * Client thread only.
 * <p>
 * Drawing order is ascending priority (with equal priority, the order of layers in the message); fading-out
 * removed layers go after new layers of the same priority; local layers go after the layers of the server.
 * The two sets are kept apart because a message from the server replaces its whole set.
 */
public final class ActiveEffects {

    private static final Pattern BUILTIN_ID = Pattern.compile("[a-z0-9_]{1,24}");

    /**
     * Built-in effects that flash. The client decides this itself: a server cannot present a flashing effect
     * as a safe one.
     */
    private static final Set<String> BUILTIN_FLASHING = Set.of("glitch");

    /**
     * Names of the built-in effects; they must match the files under {@code post_effect/fx}.
     */
    public static final List<String> BUILTIN_EFFECTS = List.of("blur", "chromatic", "crt", "freeze", "glitch",
            "grayscale", "heartbeat", "invert", "pixelate", "sepia", "vignette", "wobble");

    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final float SEED_RANGE = 100f;
    private static final int RGB_MASK = 0xFFFFFF;

    private static final Random RANDOM = new Random();
    private static final Comparator<EffectInstance> BY_PRIORITY = Comparator.comparingInt(fx -> fx.priority);
    private static final Map<String, EffectInstance> MAP = new LinkedHashMap<>();
    private static final Map<String, EffectInstance> LOCAL = new LinkedHashMap<>();

    private ActiveEffects() {
    }

    /**
     * Replaces the layer set with the one from the server.
     */
    public static void apply(MinecraftClient client, SyncPayload payload) {
        long now = System.nanoTime();
        boolean allowPack = PostEffectControlConfig.get().allowPackEffects;
        Map<String, EffectInstance> next = new LinkedHashMap<>();
        for (SyncPayload.Layer layer : payload.layers()) {
            EffectInstance fx = buildInstance(client, layer, now, allowPack, MAP);
            if (fx != null) {
                next.put(layer.key(), fx);
            }
        }
        // Layers the server removed: dropped when they already ended, otherwise they fade out smoothly.
        for (Map.Entry<String, EffectInstance> entry : MAP.entrySet()) {
            if (next.containsKey(entry.getKey())) {
                continue;
            }
            EffectInstance old = entry.getValue();
            if (old.isFinished(now)) {
                continue;
            }
            if (old.removedNanos == 0L) {
                old.removedNanos = now;
            }
            next.put(entry.getKey(), old);
        }
        // The sort is stable: with equal priority the message order is kept.
        List<EffectInstance> ordered = new ArrayList<>(next.values());
        ordered.sort(BY_PRIORITY);
        MAP.clear();
        for (EffectInstance fx : ordered) {
            MAP.put(fx.key, fx);
        }
    }

    /**
     * Adds or updates a local layer. The caller has validated the key.
     *
     * @param durationMillis negative means "never expires"; zero is rejected
     */
    public static ApplyResult applyLocal(MinecraftClient client, String key, String effect, long durationMillis,
                                         EffectOptions options) {
        if (durationMillis == 0L) {
            return ApplyResult.INVALID_DURATION;
        }
        if (effect.indexOf(':') >= 0) {
            if (!PostEffectControlConfig.get().allowPackEffects) {
                return ApplyResult.PACK_EFFECTS_DISABLED;
            }
            if (PackEffects.find(client, effect) == null) {
                return ApplyResult.UNKNOWN_EFFECT;
            }
        } else if (!BUILTIN_EFFECTS.contains(effect)) {
            return ApplyResult.UNKNOWN_EFFECT;
        }
        long now = System.nanoTime();
        LOCAL.values().removeIf(fx -> fx.isFinished(now));
        if (!LOCAL.containsKey(key) && LOCAL.size() >= PostEffectClientApi.MAX_LOCAL_LAYERS) {
            return ApplyResult.TOO_MANY_LAYERS;
        }

        float[] params = new float[SyncPayload.PARAM_COUNT];
        Arrays.fill(params, Float.NaN);
        options.paramsByIndex().forEach((index, value) -> params[index] = value);
        boolean infinite = durationMillis < 0L;
        SyncPayload.Layer layer = new SyncPayload.Layer(key, effect, options.priority(),
                options.intensity() == null ? 1f : options.intensity(),
                options.color() == null ? -1 : options.color(),
                params, infinite, infinite ? 0L : durationMillis,
                options.fadeInMs() == null ? EffectOptions.DEFAULT_FADE_MS : options.fadeInMs(),
                options.fadeOutMs() == null ? EffectOptions.DEFAULT_FADE_MS : options.fadeOutMs());
        // The effect was checked above, so a failure is never recorded (and never reported to the server).
        EffectInstance fx = buildInstance(client, layer, now, true, LOCAL);
        if (fx == null) {
            return ApplyResult.UNKNOWN_EFFECT;
        }
        fx.local = true;
        LOCAL.put(key, fx);
        return ApplyResult.OK;
    }

    /**
     * Removes a local layer (it fades out). Returns false when no such active layer exists.
     */
    public static boolean removeLocal(String key) {
        EffectInstance fx = LOCAL.get(key);
        long now = System.nanoTime();
        if (fx == null || fx.removedNanos != 0L || fx.isFinished(now)) {
            return false;
        }
        fx.removedNanos = now;
        return true;
    }

    /**
     * Removes every local layer whose key starts with the prefix; returns how many were removed.
     */
    public static int removeLocalByPrefix(String prefix) {
        int removed = 0;
        for (String key : new ArrayList<>(LOCAL.keySet())) {
            if (key.startsWith(prefix) && removeLocal(key)) {
                removed++;
            }
        }
        return removed;
    }

    /**
     * Whether an active (not removed, not finished) local layer has this key.
     */
    public static boolean hasLocal(String key) {
        EffectInstance fx = LOCAL.get(key);
        return fx != null && fx.removedNanos == 0L && !fx.isFinished(System.nanoTime());
    }

    /**
     * Returns the number of active local layers (without fading-out removed ones).
     */
    public static int getLocalCount() {
        long now = System.nanoTime();
        int count = 0;
        for (EffectInstance fx : LOCAL.values()) {
            if (fx.removedNanos == 0L && !fx.isFinished(now)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns a copy for rendering and drops layers that have faded out.
     */
    public static List<EffectInstance> getSnapshot() {
        long now = System.nanoTime();
        MAP.values().removeIf(fx -> fx.isFinished(now));
        LOCAL.values().removeIf(fx -> fx.isFinished(now));
        List<EffectInstance> all = new ArrayList<>(MAP.values());
        if (!LOCAL.isEmpty()) {
            all.addAll(LOCAL.values());
            all.sort(BY_PRIORITY);
        }
        return all;
    }

    /**
     * Returns the layers assigned by the server (without fading-out removed ones).
     */
    public static int getAssignedCount() {
        int count = 0;
        for (EffectInstance fx : MAP.values()) {
            if (fx.removedNanos == 0L) {
                count++;
            }
        }
        return count;
    }

    public static boolean isEmpty() {
        return MAP.isEmpty() && LOCAL.isEmpty();
    }

    /**
     * Drops every layer, the server's and the local ones.
     */
    public static void clear() {
        MAP.clear();
        LOCAL.clear();
    }

    private static @Nullable EffectInstance buildInstance(MinecraftClient client, SyncPayload.Layer layer,
                                                          long now, boolean allowPack,
                                                          Map<String, EffectInstance> existing) {
        String effect = layer.effect();
        boolean custom = effect.indexOf(':') >= 0;
        Identifier pipeline;
        PackEffects.Meta meta = null;
        if (custom) {
            if (!allowPack) {
                return null;
            }
            meta = PackEffects.find(client, effect);
            if (meta == null) {
                EffectFailures.fail(effect, "not found in client resources (resource pack is missing?)");
                return null;
            }
            pipeline = meta.id();
        } else {
            // The id goes into an Identifier and a shader path: only checked values are accepted.
            if (!BUILTIN_ID.matcher(effect).matches()) {
                return null;
            }
            pipeline = Identifier.of(PostEffectControlClient.MOD_ID, "fx/" + effect);
        }

        EffectInstance fx = existing.get(layer.key());
        if (fx == null || !fx.effectId.equals(effect)) {
            fx = new EffectInstance(layer.key(), now, RANDOM.nextFloat() * SEED_RANGE);
        }
        fx.effectId = effect;
        fx.pipeline = pipeline;
        fx.custom = custom;
        fx.priority = layer.priority();
        fill(fx, layer, meta, now);
        return fx;
    }

    /**
     * Copies the values of a layer into the instance; for a pack effect the defaults come from its description.
     */
    private static void fill(EffectInstance fx, SyncPayload.Layer layer, @Nullable PackEffects.Meta meta,
                             long now) {
        String effect = layer.effect();
        float intensity = clamp01(layer.intensity());
        if (meta != null) {
            intensity = clamp01(intensity * meta.defaultIntensity());
        }
        fx.intensity = intensity;
        fx.color = layer.color() < 0 ? (meta != null ? meta.defaultColor() : RGB_MASK) : layer.color() & RGB_MASK;
        float[] params = layer.params();
        for (int i = 0; i < fx.params.length; i++) {
            float value = params[i];
            if (!Float.isFinite(value)) {
                value = meta != null ? meta.defaultParam(i) : 0f;
            }
            fx.params[i] = value;
        }
        fx.flashing = meta != null ? meta.flashing() : BUILTIN_FLASHING.contains(effect);
        fx.overHud = meta != null && meta.overHud();
        fx.fadeInMs = Math.max(0, Math.min(layer.fadeInMs(), EffectOptions.MAX_FADE_MS));
        fx.fadeOutMs = Math.max(0, Math.min(layer.fadeOutMs(), EffectOptions.MAX_FADE_MS));
        long remaining = Math.max(0L, Math.min(layer.remainingMs(), PostEffectClientApi.MAX_DURATION_MILLIS));
        fx.endNanos = layer.infinite() ? EffectInstance.NEVER : now + remaining * NANOS_PER_MILLI;
        fx.removedNanos = 0L;
    }

    private static float clamp01(float value) {
        return Float.isFinite(value) ? Math.max(0f, Math.min(1f, value)) : 0f;
    }
}
