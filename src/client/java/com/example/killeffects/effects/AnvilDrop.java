package com.example.killeffects.effect;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A real anvil falls out of the sky, lands with a shockwave of the ground it hits, and crumbles. */
public final class AnvilDrop implements KillEffect {

    private static final double GRAVITY = 0.055;
    private static final int SETTLE_TICKS = 22;

    private StageBlocks stage;
    private StageBlocks.Piece anvil;
    private BlockState anvilState;
    private BlockState ground;
    private double startHeight;
    private int impactTick;

    public String id() { return "anvil"; }
    public String name() { return "Anvil Drop"; }
    public String category() { return "Classic"; }
    public String description() { return "A real anvil drops from the sky, hits the ground hard and crumbles."; }
    public int duration() { return 72; }
    public boolean usesEntities() { return true; }

    public void tick(ClientLevel world, double x, double y, double z, int age, int limit) {
        if (age == 0) begin(world, x, y, z);
        if (stage == null) return;

        if (age < impactTick) {
            fall(world, x, y, z, age);
        } else if (age == impactTick) {
            impact(world, x, y, z, limit);
        } else if (age < impactTick + SETTLE_TICKS) {
            settle(world, x, y, z, age - impactTick);
        } else if (age == impactTick + SETTLE_TICKS) {
            crumble(world, x, y, z, limit);
        }
    }

    private void begin(ClientLevel world, double x, double y, double z) {
        stop();
        RandomSource random = world.getRandom();
        stage = new StageBlocks(world);
        ground = Fx.groundState(world, x, y, z);

        double roll = random.nextDouble();
        BlockState base = roll < 0.65 ? Blocks.ANVIL.defaultBlockState()
                : roll < 0.9 ? Blocks.CHIPPED_ANVIL.defaultBlockState() : Blocks.DAMAGED_ANVIL.defaultBlockState();
        anvilState = base.setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(random.nextInt(4)));

        startHeight = Mth.clamp(clearHeight(world, x, y, z, 18), 6.0, 18.0);
        impactTick = (int) Math.ceil(Math.sqrt(2.0 * startHeight / GRAVITY));
        anvil = stage.spawn(anvilState, x, y + startHeight, z);
    }

    /** Free blocks above the spot, so the anvil does not start inside a ceiling when there is room. */
    private static double clearHeight(ClientLevel world, double x, double y, double z, int max) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int free = 0;
        for (int i = 1; i <= max; i++) {
            pos.set(Mth.floor(x), Mth.floor(y) + i, Mth.floor(z));
            if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) break;
            free = i;
        }
        return free;
    }

    private void fall(ClientLevel world, double x, double y, double z, int age) {
        // Position the anvil must have after the next tick: s = H - g/2 * t^2
        double t = age + 1;
        double height = Math.max(0.0, startHeight - 0.5 * GRAVITY * t * t);
        stage.moveTo(anvil, x, y + height, z);

        // Air torn off the falling iron, plus a few sparks once it is fast
        double top = anvil.y + 1.0;
        RandomSource random = world.getRandom();
        for (int i = 0; i < 2; i++) {
            world.addParticle(ParticleTypes.CLOUD, x + (random.nextDouble() - 0.5) * 0.7, top, z + (random.nextDouble() - 0.5) * 0.7,
                    0, 0.02, 0);
        }
        if (age % 3 == 0 && age > impactTick / 2) {
            world.addParticle(ParticleTypes.CRIT, x + (random.nextDouble() - 0.5) * 0.8, anvil.y + 0.3,
                    z + (random.nextDouble() - 0.5) * 0.8, 0, 0.05, 0);
        }
    }

    private void impact(ClientLevel world, double x, double y, double z, int limit) {
        Fx.sound(world, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, x, y, z, 1.4F, 0.78F);
        Fx.blockParticles(world, ground, x, y + 0.15, z, Mth.clamp(limit / 3, 14, 60), 0.30, 0.22);
        Fx.ring(world, ParticleTypes.CLOUD, x, y + 0.12, z, 0.9, 28, 0.22, 0.02, 0.0);
        Fx.ring(world, ParticleTypes.CRIT, x, y + 0.2, z, 0.6, 16, 0.25, 0.10, 0.1);
        Fx.ring(world, ParticleTypes.POOF, x, y + 0.3, z, 0.4, 10, 0.12, 0.05, 0.4);
    }

    private void settle(ClientLevel world, double x, double y, double z, int k) {
        // Dust keeps rolling outward from under the anvil
        if (k <= 14 && k % 2 == 0) {
            Fx.ring(world, ParticleTypes.CLOUD, x, y + 0.08, z, 0.9 + k * 0.28, 10, 0.03, 0.0, k);
        }
    }

    private void crumble(ClientLevel world, double x, double y, double z, int limit) {
        Fx.sound(world, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, x, y, z, 0.9F, 1.05F);
        Fx.blockParticles(world, anvilState, x, y + 0.5, z, Mth.clamp(limit / 4, 14, 44), 0.18, 0.2);
        stage.remove(anvil);
        anvil = null;
    }

    public void stop() {
        if (stage != null) stage.clear();
        stage = null;
        anvil = null;
    }
}

