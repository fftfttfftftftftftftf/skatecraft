package com.skatecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.skatecraft.Skatecraft;
import com.skatecraft.entity.HyperheartEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the Hyperheart as a solid 3D block-heart that beats like a real one:
 * a "lub-dub" pulse that speeds up as it gets hurt, always fully lit so it glows.
 */
public class HyperheartRenderer extends EntityRenderer<HyperheartEntity, HyperheartRenderState> {
    private final ItemModelResolver itemModelResolver;
    private ItemStack stack;

    public HyperheartRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.itemModelResolver = ctx.getItemModelResolver();
        this.shadowRadius = 0.4f;
    }

    @Override
    public HyperheartRenderState createRenderState() {
        return new HyperheartRenderState();
    }

    @Override
    public void extractRenderState(HyperheartEntity heart, HyperheartRenderState state, float partialTick) {
        super.extractRenderState(heart, state, partialTick);
        if (stack == null) stack = new ItemStack(Skatecraft.HYPERHEART_ITEM);
        state.age = heart.tickCount + partialTick;
        state.healthFraction = heart.healthFraction();
        state.isFinal = heart.isFinalHeart();
        itemModelResolver.updateForNonLiving(state.item, stack, ItemDisplayContext.FIXED, heart);
    }

    private static float bump(float phase, float center, float width) {
        float d = (phase - center) / width;
        return (float) Math.exp(-d * d);
    }

    @Override
    public void submit(HyperheartRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // The more damaged it is, the faster it beats.
        float period = 26f * (0.4f + 0.6f * state.healthFraction);
        float phase = (state.age % period) / period;
        float pulse = 0.12f * bump(phase, 0.08f, 0.05f) + 0.08f * bump(phase, 0.28f, 0.05f); // lub... dub
        float base = state.isFinal ? 1.0f : 1.5f; // the final one has to fit inside the 1x1x1 obsidian hollow
        float scale = base * (1f + pulse);

        pose.pushPose();
        pose.translate(0f, 0.5f + Math.sin(state.age * 0.08f) * 0.04f, 0f);
        pose.mulPose(Axis.YP.rotationDegrees(state.age * 1.5f));
        pose.scale(scale, scale, scale);
        state.item.submit(pose, collector, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
