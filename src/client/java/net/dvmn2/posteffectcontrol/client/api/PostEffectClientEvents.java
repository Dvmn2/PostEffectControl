package net.dvmn2.posteffectcontrol.client.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Events of the client API. Listeners run on the client thread.
 */
public final class PostEffectClientEvents {

    private static final Logger LOGGER = LoggerFactory.getLogger(PostEffectClientEvents.class);

    /**
     * Fired after the set of layers changed: a message from the server was applied, a local layer was added,
     * updated or removed, or all layers were cleared on disconnect. It is not fired when a layer merely
     * finishes fading out; read {@link PostEffectClientApi#getLayers()} for the current state.
     * A listener that throws is logged once and does not stop the others.
     */
    public static final Event<LayersChanged> LAYERS_CHANGED = EventFactory.createArrayBacked(
            LayersChanged.class, listeners -> () -> {
                for (LayersChanged listener : listeners) {
                    try {
                        listener.onLayersChanged();
                    } catch (RuntimeException ex) {
                        reportListenerFailure(ex);
                    }
                }
            });

    private static boolean failureReported;

    private PostEffectClientEvents() {
    }

    private static void reportListenerFailure(RuntimeException ex) {
        if (failureReported) {
            return;
        }
        failureReported = true;
        LOGGER.warn("A layers-changed listener failed; further failures are not logged", ex);
    }

    /**
     * Listener of {@link #LAYERS_CHANGED}.
     */
    @FunctionalInterface
    public interface LayersChanged {

        /**
         * Called after the set of layers changed.
         */
        void onLayersChanged();
    }
}
