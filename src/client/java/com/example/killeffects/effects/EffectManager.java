package com.example.killeffects.effect;

import com.example.killeffects.config.EffectConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;

import java.util.List;

public final class EffectManager {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final List<KillEffect> EFFECTS = List.of(new AnvilDrop(), new CardExplosion(), new ThunderStrike(),
            new FireworkCelebration(), new ArcaneBurst(), new ParticleTornado(), new TreasureReveal(),
            new SoulExplosion(), new MeteorStrike(), new VoidPortal());

    private static KillEffect playing;
    private static ClientLevel playingLevel;
    private static int age;
    private static double x, y, z;

    private EffectManager() {}

    public static KillEffect find(String id) {
        return EFFECTS.stream().filter(e -> e.id().equals(id)).findFirst().orElse(EFFECTS.getFirst());
    }

    /** Makes the debug command explain why mesh-render counters can be zero. */
    public static String debugStatus() {
        if (playing == null) return "effect=none";
        return "effect=" + playing.id() + ", mode=" + (playing.usesEntities() ? "client block entities" : "mesh renderer")
                + ", age=" + age + "/" + playing.duration();
    }

    public static void playKillEffect(Minecraft client, int effectIndex, BlockPos position) {
        if (effectIndex < 0 || effectIndex >= EFFECTS.size()) return;
        KillEffect effect = EFFECTS.get(effectIndex);
        if (!EffectConfig.enabled || !EffectConfig.isEffectEnabled(effect.id())) return;
        if (client.player == null || client.level == null) return;

        stopPlaying();
        x = position.getX() + 0.5;
        y = position.getY();
        z = position.getZ() + 0.5;
        playing = effect;
        playingLevel = client.level;
        age = 0;

        if (effect.usesEntities()) {
            // Built from real blocks: the effect plays its own sounds
            VisualEffectRenderer.stop();
        } else {
            VisualEffectRenderer.start(effect.id(), x, y, z, effect.duration());
            if (EffectConfig.sounds) {
                client.level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 0.45F, 1.25F, false);
            }
        }
    }

    public static void tick(Minecraft client) {
        if (playing == null) return;
        if (client.level == null || client.level != playingLevel || !EffectConfig.enabled) {
            stopPlaying();
            return;
        }
        try {
            // Mesh effects get their 3D centerpiece from the renderer; block effects are real entities
            if (!playing.usesEntities()) VisualEffectRenderer.tick();
            playing.tick(client.level, x, y, z, age, EffectConfig.particleLimit);
        } catch (RuntimeException e) {
            LOGGER.warn("[KillEffects] effect '{}' failed and was stopped", playing.id(), e);
            stopPlaying();
            return;
        }
        age++;
        if (age >= playing.duration()) stopPlaying();
    }

    private static void stopPlaying() {
        if (playing != null) {
            try {
                playing.stop();
            } catch (RuntimeException e) {
                LOGGER.warn("[KillEffects] could not clean up effect '{}'", playing.id(), e);
            }
        }
        VisualEffectRenderer.stop();
        playing = null;
        playingLevel = null;
    }
}
