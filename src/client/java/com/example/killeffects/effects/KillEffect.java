package com.example.killeffects.effect;

import net.minecraft.client.multiplayer.ClientLevel;

public interface KillEffect {
    String id();
    String name();
    String category();
    String description();
    int duration();
    void tick(ClientLevel world, double x, double y, double z, int age, int particleLimit);

    /** True for effects built from real block entities (rendered by the game itself) instead of the mesh renderer. */
    default boolean usesEntities() { return false; }

    /** Removes everything the effect put into the world. Safe to call more than once. */
    default void stop() { }
}
