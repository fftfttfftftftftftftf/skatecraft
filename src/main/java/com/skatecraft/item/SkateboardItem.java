package com.skatecraft.item;

import com.skatecraft.Skatecraft;
import com.skatecraft.entity.SkateboardEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SkateboardItem extends Item {
    private final int tier;

    /** @param tier SkateboardEntity.TIER_NORMAL / TIER_BOSS_KILLER / TIER_GOD_KILLER */
    public SkateboardItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (level instanceof ServerLevel serverLevel) {
            Vec3 at = ctx.getClickLocation();
            ItemStack held = ctx.getItemInHand();
            SkateboardEntity board = new SkateboardEntity(Skatecraft.SKATEBOARD, level);
            board.setTier(tier);
            board.setBoardStack(held);
            board.snapTo(at.x, at.y, at.z, player != null ? player.getYRot() : 0f, 0f);
            if (!level.noCollision(board, board.getBoundingBox())) return InteractionResult.FAIL;
            serverLevel.addFreshEntity(board);
            held.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }
}
