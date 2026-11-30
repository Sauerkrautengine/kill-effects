package com.example.killeffects.mixin;

import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Sets the rendered block state on a client-only falling-block display entity. */
@Mixin(FallingBlockEntity.class)
public interface FallingBlockEntityAccessor {
    @Accessor("blockState")
    void killeffects$setBlockState(BlockState state);
}
