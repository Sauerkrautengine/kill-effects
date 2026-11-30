package com.example.killeffects.effect;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * A rotating funnel of smoke and dust that tears real blocks out of the ground (taken from the surroundings),
 * lifts them into the vortex and finally flings them away.
 */
public final class ParticleTornado implements KillEffect {

    private static final int DURATION = 96;
    private static final int GROW = 16;
    private static final int SHRINK = 18;
    private static final int SCATTER = 14;
    private static final int DEBRIS = 12;
    private static final double HEIGHT = 7.0;
    private static final double GRAVITY = 0.055;

    private static final class Debris {
        StageBlocks.Piece piece;
        BlockState state;
        int delay;
        double angle, spin, height, phase;
        double prevX, prevY, prevZ;
        double vx, vy, vz;
        boolean flying, gone;
    }

    private StageBlocks stage;
    private BlockState ground;
    private List<BlockState> palette = List.of();
    private final Debris[] debris = new Debris[DEBRIS];

    public String id() { return "tornado"; }
    public String name() { return "Tornado"; }
    public String category() { return "Explosive"; }
    public String description() { return "A funnel of smoke rips real blocks out of the ground and flings them away."; }
    public int duration() { return DURATION; }
    public boolean usesEntities() { return true; }

    public void tick(ClientLevel world, double x, double y, double z, int age, int limit) {
        if (age == 0) begin(world, x, y, z);
        if (stage == null) return;

        double s = strength(age);
        double cx = x + Math.sin(age * 0.11) * 0.7 * s;
        double cz = z + Math.cos(age * 0.09) * 0.7 * s;

        funnel(world, cx, cz, y, age, s, limit);
        debris(world, cx, cz, y, age, s);
        sounds(world, x, y, z, age, s);
    }

    private void begin(ClientLevel world, double x, double y, double z) {
        stop();
        RandomSource random = world.getRandom();
        stage = new StageBlocks(world);
        ground = Fx.groundState(world, x, y, z);
        palette = surroundingBlocks(world, x, y, z);

        for (int i = 0; i < DEBRIS; i++) {
            Debris d = new Debris();
            d.state = palette.get(random.nextInt(palette.size()));
            d.delay = 3 + i * 2;
            d.height = 0.12 + 0.80 * ((i * 5 % DEBRIS) + 0.5) / DEBRIS;
            d.angle = random.nextDouble() * Math.PI * 2.0;
            d.spin = 0.40 - 0.18 * d.height + random.nextDouble() * 0.04;
            d.phase = random.nextDouble() * Math.PI * 2.0;
            debris[i] = d;
        }
    }

    /** Blocks around the effect, so the tornado throws up what is really there. */
    private static List<BlockState> surroundingBlocks(ClientLevel world, double x, double y, double z) {
        List<BlockState> found = new ArrayList<>();
        BlockPos origin = BlockPos.containing(x, y - 0.5, z);
        for (int dx = -2; dx <= 2; dx += 2) {
            for (int dz = -2; dz <= 2; dz += 2) {
                BlockState state = world.getBlockState(origin.offset(dx, 0, dz));
                if (Fx.usable(state) && !found.contains(state)) found.add(state);
            }
        }
        if (found.isEmpty()) {
            found.add(Blocks.DIRT.defaultBlockState());
            found.add(Blocks.GRAVEL.defaultBlockState());
        } else if (found.size() < 3) {
            found.add(Blocks.COARSE_DIRT.defaultBlockState());
        }
        return found;
    }

    private static double strength(int age) {
        double in = Fx.smooth(Math.min(1.0, age / (double) GROW));
        double out = Fx.smooth(Math.min(1.0, (DURATION - age) / (double) SHRINK));
        return in * out;
    }

    private static double radiusAt(double fraction) {
        return 0.3 + 2.1 * Math.pow(fraction, 1.3);
    }

    private void funnel(ClientLevel world, double cx, double cz, double y, int age, double s, int limit) {
        if (s <= 0.01) return;
        RandomSource random = world.getRandom();
        double height = HEIGHT * s;
        int count = Mth.clamp(limit / 5, 14, 56);

        for (int i = 0; i < count; i++) {
            double f = Math.pow(random.nextDouble(), 0.85);
            double h = f * height;
            double radius = radiusAt(f) * s * (0.8 + random.nextDouble() * 0.4);
            double angle = age * (0.45 - 0.2 * f) + f * 3.2 + random.nextDouble() * 0.9;
            double lean = Math.sin(age * 0.07 + f * 2.0) * 0.35 * f * s;
            double px = cx + lean + Math.cos(angle) * radius;
            double pz = cz + lean * 0.6 + Math.sin(angle) * radius;
            ParticleOptions type = random.nextInt(4) == 0 ? ParticleTypes.SMOKE : ParticleTypes.CLOUD;
            world.addParticle(type, px, y + h, pz, -Math.sin(angle) * 0.10, 0.03, Math.cos(angle) * 0.10);
        }
        if (age % 2 == 0) {
            Fx.blockParticles(world, ground, cx, y + 0.2, cz, 3, 0.16 * s + 0.04, 0.12);
        }
    }

    private void debris(ClientLevel world, double cx, double cz, double y, int age, double s) {
        RandomSource random = world.getRandom();
        boolean scatterNow = age == DURATION - SCATTER;

        for (Debris d : debris) {
            if (d.gone) continue;

            if (d.piece == null) {
                if (age < d.delay || age >= DURATION - SCATTER) continue;
                // Tears out of the ground next to the funnel
                double a = random.nextDouble() * Math.PI * 2.0;
                d.piece = stage.spawn(d.state, cx + Math.cos(a) * 1.2, y - 0.8, cz + Math.sin(a) * 1.2);
                Fx.blockParticles(world, d.state, d.piece.x, y + 0.1, d.piece.z, 5, 0.12, 0.14);
            }

            StageBlocks.Piece p = d.piece;
            if (scatterNow && !d.flying) {
                d.flying = true;
                d.vx = (p.x - d.prevX) * 1.6;
                d.vy = (p.y - d.prevY) * 1.6 + 0.22;
                d.vz = (p.z - d.prevZ) * 1.6;
            }

            if (d.flying) {
                d.vy -= GRAVITY;
                double ny = p.y + d.vy;
                if (ny < y - 0.2) {
                    Fx.blockParticles(world, d.state, p.x, y + 0.1, p.z, 6, 0.14, 0.12);
                    stage.remove(p);
                    d.gone = true;
                } else {
                    stage.moveTo(p, p.x + d.vx, ny, p.z + d.vz);
                }
                continue;
            }

            // Orbit inside the funnel: wider and slower the higher the block is
            double h = HEIGHT * s * (d.height + 0.045 * Math.sin(age * 0.12 + d.phase));
            double r = (radiusAt(d.height) + 0.7) * s;
            double a = d.angle + age * d.spin;
            double lean = Math.sin(age * 0.07 + d.height * 2.0) * 0.35 * d.height * s;
            d.prevX = p.x;
            d.prevY = p.y;
            d.prevZ = p.z;
            stage.moveTo(p, cx + lean + Math.cos(a) * r, y + 0.5 + h, cz + lean * 0.6 + Math.sin(a) * r);
        }
    }

    private void sounds(ClientLevel world, double x, double y, double z, int age, double s) {
        if (age == 2) Fx.sound(world, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, x, y, z, 0.25F, 0.55F);
        if (age == DURATION - SCATTER) Fx.sound(world, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, x, y, z, 0.3F, 0.85F);
        if (s > 0.3 && age % 14 == 0) Fx.sound(world, SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, x, y + 2, z, 0.35F, 0.5F);
    }

    public void stop() {
        if (stage != null) stage.clear();
        stage = null;
        for (int i = 0; i < DEBRIS; i++) debris[i] = null;
    }
}

