package com.example.killeffects.effect;

import com.example.killeffects.config.EffectConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Shared helpers for the block-entity based effects. */
final class Fx {

    private Fx() {}

    static void sound(ClientLevel level, SoundEvent event, SoundSource source, double x, double y, double z,
                      float volume, float pitch) {
        if (EffectConfig.sounds) level.playLocalSound(x, y, z, event, source, volume, pitch, false);
    }

    static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    static double smooth(double t) {
        t = clamp01(t);
        return t * t * (3.0 - 2.0 * t);
    }

    static double easeOutCubic(double t) {
        t = clamp01(t);
        double inv = 1.0 - t;
        return 1.0 - inv * inv * inv;
    }

    /** The block the effect stands on, so dust and debris match the surroundings. */
    static BlockState groundState(ClientLevel level, double x, double y, double z) {
        BlockState state = level.getBlockState(BlockPos.containing(x, y - 0.5, z));
        if (usable(state)) return state;
        return Blocks.STONE.defaultBlockState();
    }

    static boolean usable(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && state.getRenderShape() == RenderShape.MODEL;
    }

    /** Chips of the given block thrown outward in all directions. */
    static void blockParticles(ClientLevel level, BlockState state, double x, double y, double z,
                               int count, double speed, double lift) {
        RandomSource random = level.getRandom();
        BlockParticleOption option = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double s = speed * (0.4 + random.nextDouble() * 0.8);
            level.addParticle(option, x, y, z, Math.cos(angle) * s, lift * (0.5 + random.nextDouble()), Math.sin(angle) * s);
        }
    }

    /** An evenly spaced ring of particles that moves outward. */
    static void ring(ClientLevel level, ParticleOptions particle, double x, double y, double z,
                     double radius, int count, double outward, double lift, double phase) {
        for (int i = 0; i < count; i++) {
            double angle = phase + Math.PI * 2.0 * i / count;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            level.addParticle(particle, x + cos * radius, y, z + sin * radius, cos * outward, lift, sin * outward);
        }
    }
}
