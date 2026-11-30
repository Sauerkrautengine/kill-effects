package com.example.killeffects.effect;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Puts real block entities on the client's stage. The game renders them itself, so models, textures, lighting,
 * shadows and animated textures (the portal!) are the real thing. They exist on this client only: the server
 * never hears about them, and they are scripted, so no physics or collisions are involved.
 */
public final class StageBlocks {

    /** A block somewhere in the world that the effect moves by hand. */
    static final class Piece {
        private final FallingBlockEntity entity;
        double x, y, z;

        private Piece(FallingBlockEntity entity, double x, double y, double z) {
            this.entity = entity;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private static final Set<Integer> FAKE_IDS = ConcurrentHashMap.newKeySet();
    /** Far outside the world: the factory below tries to clear this position, which then does nothing. */
    private static final BlockPos NOWHERE = new BlockPos(0, -100000, 0);

    private final ClientLevel level;
    private final List<Piece> pieces = new ArrayList<>();

    StageBlocks(ClientLevel level) {
        this.level = level;
    }

    /** True for entities created here, so clicks on them can be ignored instead of being sent to the server. */
    public static boolean isFake(Entity entity) {
        return FAKE_IDS.contains(entity.getId());
    }

    Piece spawn(BlockState state, double x, double y, double z) {
        FallingBlockEntity entity = FallingBlockEntity.fall(level, NOWHERE, state);
        entity.setNoGravity(true);
        entity.noPhysics = true;
        entity.setPos(x, y, z);
        entity.setOldPosAndRot();
        level.addEntity(entity);
        FAKE_IDS.add(entity.getId());
        Piece piece = new Piece(entity, x, y, z);
        pieces.add(piece);
        return piece;
    }

    /** Moves the block to the target by the end of the next game tick (the game interpolates between ticks). */
    void moveTo(Piece piece, double x, double y, double z) {
        piece.entity.setDeltaMovement(x - piece.x, y - piece.y, z - piece.z);
        piece.x = x;
        piece.y = y;
        piece.z = z;
    }

    void remove(Piece piece) {
        if (piece == null) return;
        FAKE_IDS.remove(piece.entity.getId());
        piece.entity.discard();
        pieces.remove(piece);
    }

    void clear() {
        for (Piece piece : pieces) {
            FAKE_IDS.remove(piece.entity.getId());
            piece.entity.discard();
        }
        pieces.clear();
    }
}
