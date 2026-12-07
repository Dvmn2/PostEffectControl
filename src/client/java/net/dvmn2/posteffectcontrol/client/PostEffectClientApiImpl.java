package net.dvmn2.posteffectcontrol.client;

import net.dvmn2.posteffectcontrol.client.api.ApplyResult;
import net.dvmn2.posteffectcontrol.client.api.EffectOptions;
import net.dvmn2.posteffectcontrol.client.api.LayerInfo;
import net.dvmn2.posteffectcontrol.client.api.PostEffectClientApi;
import net.dvmn2.posteffectcontrol.client.api.PostEffectClientEvents;
import net.dvmn2.posteffectcontrol.client.shader.PackEffects;
import net.dvmn2.posteffectcontrol.client.state.ActiveEffects;
import net.dvmn2.posteffectcontrol.client.state.EffectInstance;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Implementation of {@link PostEffectClientApi}. It validates arguments and delegates to
 * {@link ActiveEffects}. Client thread only; other threads get an {@link IllegalStateException}.
 */
final class PostEffectClientApiImpl implements PostEffectClientApi {

    private static final String KEY_PREFIX = "api:";
    private static final char KEY_SEPARATOR = ':';

    @Override
    public ApplyResult apply(String owner, String name, String effect, long durationMillis, EffectOptions options) {
        MinecraftClient client = requireClientThread();
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(effect, "effect");
        Objects.requireNonNull(options, "options");
        if (!OWNER_PATTERN.matcher(owner).matches()) {
            return ApplyResult.INVALID_OWNER;
        }
        if (!NAME_PATTERN.matcher(name).matches()) {
            return ApplyResult.INVALID_NAME;
        }
        ApplyResult result = ActiveEffects.applyLocal(client, key(owner, name), effect.toLowerCase(Locale.ROOT),
                durationMillis, options);
        if (result == ApplyResult.OK) {
            notifyChanged();
        }
        return result;
    }

    @Override
    public boolean remove(String owner, String name) {
        requireClientThread();
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(name, "name");
        if (!isValid(owner, name) || !ActiveEffects.removeLocal(key(owner, name))) {
            return false;
        }
        notifyChanged();
        return true;
    }

    @Override
    public int clear(String owner) {
        requireClientThread();
        Objects.requireNonNull(owner, "owner");
        if (!OWNER_PATTERN.matcher(owner).matches()) {
            return 0;
        }
        int removed = ActiveEffects.removeLocalByPrefix(KEY_PREFIX + owner + KEY_SEPARATOR);
        if (removed > 0) {
            notifyChanged();
        }
        return removed;
    }

    @Override
    public boolean has(String owner, String name) {
        requireClientThread();
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(name, "name");
        return isValid(owner, name) && ActiveEffects.hasLocal(key(owner, name));
    }

    @Override
    public List<LayerInfo> getLayers() {
        requireClientThread();
        List<LayerInfo> layers = new ArrayList<>();
        for (EffectInstance fx : ActiveEffects.getSnapshot()) {
            layers.add(new LayerInfo(fx.getKey(), fx.getEffectId(),
                    fx.isLocal() ? LayerInfo.Source.LOCAL : LayerInfo.Source.SERVER, fx.isCustom(),
                    fx.getPriority(), fx.getIntensity(), fx.getColor(), fx.isFlashing(), fx.isOverHud(),
                    fx.isRemoved()));
        }
        return List.copyOf(layers);
    }

    @Override
    public List<String> getBuiltInEffects() {
        return ActiveEffects.BUILTIN_EFFECTS;
    }

    @Override
    public List<String> getPackEffects() {
        MinecraftClient client = requireClientThread();
        if (!PostEffectControlConfig.get().allowPackEffects) {
            return List.of();
        }
        return List.copyOf(PackEffects.getAll(client).keySet());
    }

    @Override
    public boolean isEnabled() {
        requireClientThread();
        return PostEffectControlConfig.get().enabled;
    }

    @Override
    public float getMaxIntensity() {
        requireClientThread();
        return PostEffectControlConfig.get().maxIntensity;
    }

    @Override
    public boolean isReduceFlashing() {
        requireClientThread();
        return PostEffectControlConfig.get().reduceFlashing;
    }

    @Override
    public boolean isPackEffectsAllowed() {
        requireClientThread();
        return PostEffectControlConfig.get().allowPackEffects;
    }

    private static boolean isValid(String owner, String name) {
        return OWNER_PATTERN.matcher(owner).matches() && NAME_PATTERN.matcher(name).matches();
    }

    private static String key(String owner, String name) {
        return KEY_PREFIX + owner + KEY_SEPARATOR + name;
    }

    private static void notifyChanged() {
        PostEffectClientEvents.LAYERS_CHANGED.invoker().onLayersChanged();
    }

    private static MinecraftClient requireClientThread() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!client.isOnThread()) {
            throw new IllegalStateException("PostEffectClientApi must be called from the client thread");
        }
        return client;
    }
}
