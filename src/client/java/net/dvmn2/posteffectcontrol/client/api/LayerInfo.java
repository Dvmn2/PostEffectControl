package net.dvmn2.posteffectcontrol.client.api;

/**
 * Read-only snapshot of one layer on the player's screen.
 *
 * @param key       layer key; local layers are {@code api:<owner>:<name>}
 * @param effect    short name of a built-in effect or {@code namespace:path} of a resource pack effect
 * @param source    who created the layer
 * @param custom    whether the effect comes from a resource pack
 * @param priority  drawing order: lower is drawn first
 * @param intensity requested intensity 0..1, before the fade and before the player's maximum
 * @param color     RGB color 0..0xFFFFFF
 * @param flashing  whether the effect flashes (decided by the player's own files, never by the sender)
 * @param overHud   whether the effect is drawn over the HUD
 * @param removed   whether the layer was removed and is fading out
 */
public record LayerInfo(String key, String effect, Source source, boolean custom, int priority, float intensity,
                        int color, boolean flashing, boolean overHud, boolean removed) {

    /**
     * Origin of a layer.
     */
    public enum Source {
        /**
         * Sent by the server plugin.
         */
        SERVER,

        /**
         * Added through {@link PostEffectClientApi}.
         */
        LOCAL
    }
}
