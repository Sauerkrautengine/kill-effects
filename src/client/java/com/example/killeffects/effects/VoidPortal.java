package com.example.killeffects.effect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A real nether portal: an obsidian frame rises out of the ground, a portal ignites inside it (with the game's
 * own animated texture), and later everything sinks back into the ground.
 */
public final class VoidPortal implements KillEffect {

    private static final int COLS = 4;
    private static final int ROWS = 5;
    private static final int IGNITE = 30;
    private static final int COLLAPSE = 90;
    private static final int DURATION = 120;
    private static final int EMERGE_TICKS = 8;
    private static final int SINK_TICKS = 10;
    private static final double SINK = 1.3;

    private record Cell(int col, int row) {}

    private static final List<Cell> FRAME = buildFrame();

    private StageBlocks stage;
    private StageBlocks.Piece[] frame;
    private StageBlocks.Piece[] fill;
    private BlockState ground;
    private BlockState portalState;
    private boolean alongZ;

    public String id() { return "void"; }
    public String name() { return "Portal"; }
    public String category() { return "Magical"; }
    public String description() { return "An obsidian frame rises from the ground and ignites into a real portal."; }
    public int duration() { return DURATION; }
    public boolean usesEntities() { return true; }

    private static List<Cell> buildFrame() {
        List<Cell> cells = new ArrayList<>();
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                if (col == 0 || col == COLS - 1 || row == 0 || row == ROWS - 1) cells.add(new Cell(col, row));
            }
        }
        // Bottom to top, and from the outside in, so the frame grows up around the opening
        cells.sort(Comparator.comparingInt(Cell::row).thenComparing(c -> -Math.abs(c.col() - (COLS - 1) / 2.0)));
        return List.copyOf(cells);
    }

    public void tick(ClientLevel world, double x, double y, double z, int age, int limit) {
        if (age == 0) begin(world, x, y, z);
        if (stage == null) return;

        frame(world, x, y, z, age);
        if (age == IGNITE) ignite(world, x, y, z);
        if (age >= IGNITE && age < COLLAPSE) swirl(world, x, y, z, age);
        if (age == COLLAPSE) collapse(world, x, y, z);
    }

    private void begin(ClientLevel world, double x, double y, double z) {
        stop();
        stage = new StageBlocks(world);
        ground = Fx.groundState(world, x, y, z);
        frame = new StageBlocks.Piece[FRAME.size()];
        fill = new StageBlocks.Piece[(COLS - 2) * (ROWS - 2)];

        // The portal faces the player: its plane runs across the line between the player and the effect
        Minecraft mc = Minecraft.getInstance();
        double dx = mc.player == null ? 0 : mc.player.getX() - x;
        double dz = mc.player == null ? 1 : mc.player.getZ() - z;
        alongZ = Math.abs(dx) > Math.abs(dz);
        portalState = Blocks.NETHER_PORTAL.defaultBlockState()
                .setValue(NetherPortalBlock.AXIS, alongZ ? Direction.Axis.Z : Direction.Axis.X);
    }

    private double worldX(double x, int col) {
        return alongZ ? x : x + (col - (COLS - 1) / 2.0);
    }

    private double worldZ(double z, int col) {
        return alongZ ? z + (col - (COLS - 1) / 2.0) : z;
    }

    private void frame(ClientLevel world, double x, double y, double z, int age) {
        RandomSource random = world.getRandom();
        double t = age + 1; // where each block has to be after the next tick

        for (int i = 0; i < frame.length; i++) {
            Cell cell = FRAME.get(i);
            double wx = worldX(x, cell.col()), wz = worldZ(z, cell.col());
            double top = y + cell.row();
            double offset;

            if (age >= COLLAPSE) {
                double sink = (t - COLLAPSE - 2 - i * 0.7) / SINK_TICKS;
                if (sink >= 1.0) {
                    if (frame[i] != null) {
                        Fx.blockParticles(world, ground, wx, y + 0.1, wz, 4, 0.10, 0.10);
                        stage.remove(frame[i]);
                        frame[i] = null;
                    }
                    continue;
                }
                offset = -SINK * Fx.smooth(sink);
            } else {
                double rise = (t - i * 1.6) / EMERGE_TICKS;
                if (rise <= 0.0) continue;
                offset = -SINK * (1.0 - Fx.easeOutCubic(rise));
            }

            if (frame[i] == null) {
                // Every ninth block is crying obsidian, like in real portal frames
                BlockState state = i % 9 == 4 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState();
                frame[i] = stage.spawn(state, wx, top - SINK, wz);
                Fx.blockParticles(world, ground, wx, y + 0.1, wz, 6, 0.12, 0.12);
                if (i % 2 == 0) {
                    Fx.sound(world, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, wx, y, wz, 0.3F, 0.55F + random.nextFloat() * 0.1F);
                }
            }
            stage.moveTo(frame[i], wx, top + offset, wz);
        }
    }

    private void ignite(ClientLevel world, double x, double y, double z) {
        Fx.sound(world, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, x, y + 1, z, 0.8F, 1.0F);
        Fx.sound(world, SoundEvents.PORTAL_TRIGGER, SoundSource.AMBIENT, x, y + 2, z, 0.5F, 1.0F);

        int n = 0;
        for (int row = 1; row < ROWS - 1; row++) {
            for (int col = 1; col < COLS - 1; col++) {
                fill[n++] = stage.spawn(portalState, worldX(x, col), y + row, worldZ(z, col));
            }
        }
        for (int i = 0; i < 10; i++) {
            double u = (world.getRandom().nextDouble() - 0.5) * 1.6;
            world.addParticle(ParticleTypes.FLAME, alongZ ? x : x + u, y + 1.05, alongZ ? z + u : z, 0, 0.03, 0);
        }
    }

    private void swirl(ClientLevel world, double x, double y, double z, int age) {
        RandomSource random = world.getRandom();
        for (int i = 0; i < 4; i++) {
            double u = (random.nextDouble() - 0.5) * (COLS - 2);
            double v = 1.0 + random.nextDouble() * (ROWS - 2);
            double px = alongZ ? x + (random.nextDouble() - 0.5) * 0.4 : x + u;
            double pz = alongZ ? z + u : z + (random.nextDouble() - 0.5) * 0.4;
            world.addParticle(ParticleTypes.PORTAL, px, y + v, pz,
                    (random.nextDouble() - 0.5) * 0.6, (random.nextDouble() - 0.5) * 0.6, (random.nextDouble() - 0.5) * 0.6);
        }
        if (age % 3 == 0) {
            double u = (random.nextDouble() - 0.5) * (COLS - 2);
            world.addParticle(ParticleTypes.REVERSE_PORTAL, alongZ ? x : x + u, y + 1.0 + random.nextDouble() * (ROWS - 2),
                    alongZ ? z + u : z, 0, 0.02, 0);
        }
        if (age == IGNITE + 4 || age == IGNITE + 44) {
            Fx.sound(world, SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, x, y + 2, z, 0.6F, 1.0F);
        }
    }

    private void collapse(ClientLevel world, double x, double y, double z) {
        Fx.sound(world, SoundEvents.ENDERMAN_TELEPORT, SoundSource.AMBIENT, x, y + 2, z, 0.6F, 0.7F);
        for (int i = 0; i < fill.length; i++) {
            if (fill[i] == null) continue;
            for (int k = 0; k < 8; k++) {
                RandomSource random = world.getRandom();
                world.addParticle(ParticleTypes.PORTAL, fill[i].x, fill[i].y + 0.5, fill[i].z,
                        (random.nextDouble() - 0.5) * 1.2, (random.nextDouble() - 0.5) * 1.2, (random.nextDouble() - 0.5) * 1.2);
            }
            stage.remove(fill[i]);
            fill[i] = null;
        }
        Fx.ring(world, ParticleTypes.END_ROD, x, y + 2.0, z, 0.3, 14, 0.12, 0.02, 0.0);
    }

    public void stop() {
        if (stage != null) stage.clear();
        stage = null;
        frame = null;
        fill = null;
    }
}

