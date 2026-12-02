package com.skatecraft.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;

public class HyperheartRenderState extends EntityRenderState {
    public final ItemStackRenderState item = new ItemStackRenderState();
    public float age;
    public float healthFraction = 1f;
    public boolean isFinal;
}
