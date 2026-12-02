package com.skatecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.skatecraft.Skatecraft;
import com.skatecraft.entity.SkateboardEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the board using its 3D item model, rotated for flips, grabs and spins. */
public class SkateboardRenderer extends EntityRenderer<SkateboardEntity, SkateboardRenderState> {
    private final ItemModelResolver itemModelResolver;
    private ItemStack stack;
    private ItemStack bossKillerStack;
    private ItemStack godKillerStack;

    public SkateboardRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.itemModelResolver = ctx.getItemModelResolver();
        this.shadowRadius = 0.35f;
    }

    @Override
    public SkateboardRenderState createRenderState() {
        return new SkateboardRenderState();
    }

    @Override
    public void extractRenderState(SkateboardEntity board, SkateboardRenderState state, float partialTick) {
        super.extractRenderState(board, state, partialTick);
        if (stack == null) {
            stack = new ItemStack(Skatecraft.SKATEBOARD_ITEM);
            bossKillerStack = new ItemStack(Skatecraft.BOSS_KILLER_ITEM);
            godKillerStack = new ItemStack(Skatecraft.GOD_KILLER_ITEM);
        }
        state.yaw = Mth.rotLerp(partialTick, board.yRotO, board.getYRot()) + Mth.lerp(partialTick, board.spinO, board.spin);
        float[] angles = board.trickAngles(partialTick);
        state.roll = angles[0];
        state.pitch = angles[1];
        state.trickYaw = angles[2];
        // Lift the board a bit while flipping so it doesn't clip into the ground.
        state.hop = (angles[0] != 0 || angles[1] != 0) ? 0.25f : 0f;
        ItemStack shown = board.isGodKiller() ? godKillerStack : board.isBossKiller() ? bossKillerStack : stack;
        itemModelResolver.updateForNonLiving(state.item, shown, ItemDisplayContext.FIXED, board);
    }

    @Override
    public void submit(SkateboardRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0f, state.hop, 0f);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw));
        // Trick rotations happen around the middle of the deck.
        pose.translate(0f, 0.15f, 0f);
        pose.mulPose(Axis.YP.rotationDegrees(state.trickYaw));
        pose.mulPose(Axis.ZP.rotationDegrees(state.roll));
        pose.mulPose(Axis.XP.rotationDegrees(state.pitch));
        pose.translate(0f, -0.15f + 0.5f, 0f);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
