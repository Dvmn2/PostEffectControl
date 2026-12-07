package net.dvmn2.posteffectcontrol.client.api;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Optional parameters of a local layer. A {@code null} component means "use the default of the effect".
 * Values are clamped to their ranges on construction. The player's own limits (maximum intensity, hiding of
 * flashing effects) are applied on top of these values and cannot be overridden.
 *
 * @param intensity     overall intensity 0..1 (default 1; for a pack effect it is multiplied by the effect's
 *                      default intensity)
 * @param color         RGB color 0..0xFFFFFF (default: the effect's own default)
 * @param fadeInMs      fade-in time in milliseconds, 0..{@link #MAX_FADE_MS} (default {@link #DEFAULT_FADE_MS})
 * @param fadeOutMs     fade-out time in milliseconds, 0..{@link #MAX_FADE_MS} (default {@link #DEFAULT_FADE_MS})
 * @param priority      drawing order: lower is drawn first, higher is on top; layers of the server are mixed in
 *                      by the same number
 * @param paramsByIndex shader parameter values p0..p7 by index; other indexes and non-finite values are dropped
 */
public record EffectOptions(
        @Nullable Float intensity,
        @Nullable Integer color,
        @Nullable Integer fadeInMs,
        @Nullable Integer fadeOutMs,
        int priority,
        Map<Integer, Float> paramsByIndex
) {

    public static final int MAX_FADE_MS = 60_000;

    /**
     * Fade time used when none is given, milliseconds.
     */
    public static final int DEFAULT_FADE_MS = 250;
    public static final int PARAM_COUNT = 8;
    private static final int RGB_MASK = 0xFFFFFF;

    public EffectOptions {
        intensity = intensity == null || intensity.isNaN() ? null : Math.max(0f, Math.min(1f, intensity));
        color = color == null ? null : color & RGB_MASK;
        fadeInMs = fadeInMs == null ? null : Math.max(0, Math.min(MAX_FADE_MS, fadeInMs));
        fadeOutMs = fadeOutMs == null ? null : Math.max(0, Math.min(MAX_FADE_MS, fadeOutMs));

        Map<Integer, Float> indexed = new HashMap<>();
        paramsByIndex.forEach((index, value) -> {
            if (index >= 0 && index < PARAM_COUNT && Float.isFinite(value)) {
                indexed.put(index, value);
            }
        });
        paramsByIndex = Map.copyOf(indexed);
    }

    /**
     * Returns options with every value left to defaults.
     */
    public static EffectOptions defaults() {
        return new EffectOptions(null, null, null, null, 0, Map.of());
    }

    /**
     * Returns a copy with the overall intensity set (clamped to 0..1).
     */
    public EffectOptions withIntensity(float value) {
        return new EffectOptions(value, color, fadeInMs, fadeOutMs, priority, paramsByIndex);
    }

    /**
     * Returns a copy with the color set; only the RGB bits are used.
     */
    public EffectOptions withColor(int rgb) {
        return new EffectOptions(intensity, rgb, fadeInMs, fadeOutMs, priority, paramsByIndex);
    }

    /**
     * Returns a copy with the fade-in time set (clamped to 0..{@link #MAX_FADE_MS}).
     */
    public EffectOptions withFadeInMs(int millis) {
        return new EffectOptions(intensity, color, millis, fadeOutMs, priority, paramsByIndex);
    }

    /**
     * Returns a copy with the fade-out time set (clamped to 0..{@link #MAX_FADE_MS}).
     */
    public EffectOptions withFadeOutMs(int millis) {
        return new EffectOptions(intensity, color, fadeInMs, millis, priority, paramsByIndex);
    }

    /**
     * Returns a copy with the drawing priority set.
     */
    public EffectOptions withPriority(int value) {
        return new EffectOptions(intensity, color, fadeInMs, fadeOutMs, value, paramsByIndex);
    }

    /**
     * Returns a copy with one more parameter set by index. An index outside 0..{@link #PARAM_COUNT} - 1 or a
     * non-finite value is dropped.
     */
    public EffectOptions withParam(int index, float value) {
        Map<Integer, Float> copy = new HashMap<>(paramsByIndex);
        copy.put(index, value);
        return new EffectOptions(intensity, color, fadeInMs, fadeOutMs, priority, copy);
    }
}
