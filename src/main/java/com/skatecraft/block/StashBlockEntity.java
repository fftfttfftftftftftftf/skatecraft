package com.skatecraft.block;

import com.skatecraft.Skatecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;
import java.util.UUID;

/** Holds a WASTED player's items. Only the owner can open it; it vanishes once emptied. */
public class StashBlockEntity extends BaseContainerBlockEntity {
    public static final int SIZE = 54;
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private UUID owner;
    private String ownerName = "";

    public StashBlockEntity(BlockPos pos, BlockState state) {
        super(Skatecraft.STASH_BLOCK_ENTITY, pos, state);
    }

    public void fill(Player player, List<ItemStack> stacks) {
        owner = player.getUUID();
        ownerName = player.getName().getString();
        int slot = 0;
        for (ItemStack stack : stacks) {
            if (slot >= SIZE) break;
            items.set(slot++, stack);
        }
        setChanged();
    }

    public boolean canOpen(Player player) {
        return owner == null || owner.equals(player.getUUID()) || player.getAbilities().instabuild;
    }

    public String ownerName() {
        return ownerName;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        // Once the last item is taken out, remove the stash (on the next tick, not mid-click).
        if (level != null && !level.isClientSide() && isEmpty()) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal(ownerName.isEmpty() ? "Wasted Stash" : ownerName + "'s Wasted Stash");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.sixRows(id, inventory, this);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        ownerName = input.getStringOr("OwnerName", "");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        if (owner != null) output.store("Owner", UUIDUtil.CODEC, owner);
        output.putString("OwnerName", ownerName);
    }
}
