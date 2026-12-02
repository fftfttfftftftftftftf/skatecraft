package com.skatecraft.client;

import com.skatecraft.entity.SkateboardSkelly;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.skeleton.SkeletonModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.resources.Identifier;

/** Uses the normal skeleton body and skin; it holds its skateboard in its hand. */
public class SkateboardSkellyRenderer extends HumanoidMobRenderer<SkateboardSkelly, SkeletonRenderState, SkeletonModel<SkeletonRenderState>> {
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/skeleton/skeleton.png");

    public SkateboardSkellyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SkeletonModel<>(ctx.bakeLayer(ModelLayers.SKELETON)), 0.5f);
    }

    @Override
    public SkeletonRenderState createRenderState() {
        return new SkeletonRenderState();
    }

    @Override
    public void extractRenderState(SkateboardSkelly skelly, SkeletonRenderState state, float partialTick) {
        super.extractRenderState(skelly, state, partialTick);
        state.isAggressive = skelly.isCharging();
        // Crouch low while charging, like riding the board.
        state.isCrouching = skelly.isCharging();
    }

    @Override
    public Identifier getTextureLocation(SkeletonRenderState state) {
        return TEXTURE;
    }
}
