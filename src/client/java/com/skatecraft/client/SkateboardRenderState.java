package com.skatecraft.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;

public class SkateboardRenderState extends EntityRenderState {
    public final ItemStackRenderState item = new ItemStackRenderState();
    public float yaw;
    public float roll;
    public float pitch;
    public float trickYaw;
    public float hop;
}
