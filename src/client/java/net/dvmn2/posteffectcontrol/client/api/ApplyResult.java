package net.dvmn2.posteffectcontrol.client.api;

/**
 * Outcome of {@link PostEffectClientApi#apply}.
 */
public enum ApplyResult {

    /**
     * The local layer was added or updated.
     */
    OK,

    /**
     * The owner does not match {@link PostEffectClientApi#OWNER_PATTERN}.
     */
    INVALID_OWNER,

    /**
     * The layer name does not match {@link PostEffectClientApi#NAME_PATTERN}.
     */
    INVALID_NAME,

    /**
     * The duration is zero (use a positive value or {@link PostEffectClientApi#DURATION_INFINITE}).
     */
    INVALID_DURATION,

    /**
     * No such built-in effect, or the resource pack effect is not installed.
     */
    UNKNOWN_EFFECT,

    /**
     * The effect comes from a resource pack, but the player turned pack effects off.
     */
    PACK_EFFECTS_DISABLED,

    /**
     * {@link PostEffectClientApi#MAX_LOCAL_LAYERS} local layers are already active (or still fading out).
     */
    TOO_MANY_LAYERS
}
