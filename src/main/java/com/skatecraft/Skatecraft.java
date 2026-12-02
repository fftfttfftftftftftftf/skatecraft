package com.skatecraft;

import com.skatecraft.block.RampBlock;
import com.skatecraft.block.StashBlock;
import com.skatecraft.block.StashBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import com.skatecraft.block.SkateAltarBlock;
import com.skatecraft.block.SkateTrialBlockEntity;
import com.skatecraft.entity.HyperheartEntity;
import com.skatecraft.entity.SkateboardSkelly;
import com.skatecraft.world.SkateParkPiece;
import com.skatecraft.world.SkateParkStructure;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import com.skatecraft.entity.SkateKing;
import com.skatecraft.entity.SkateboardEntity;
import com.skatecraft.entity.SkateboardProjectile;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import com.skatecraft.item.SkateboardItem;
import com.skatecraft.network.BailPayload;
import com.skatecraft.network.RagdollPayload;
import com.skatecraft.network.RamPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public class Skatecraft implements ModInitializer {
    public static final String MOD_ID = "skatecraft";

    public static final TagKey<Block> GRINDABLE = TagKey.create(Registries.BLOCK, id("grindable"));

    public static final ResourceKey<Item> SKATEBOARD_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("skateboard"));
    public static final Item SKATEBOARD_ITEM = Registry.register(BuiltInRegistries.ITEM, SKATEBOARD_ITEM_KEY,
            new SkateboardItem(new Item.Properties().setId(SKATEBOARD_ITEM_KEY).stacksTo(1), SkateboardEntity.TIER_NORMAL));

    public static final ResourceKey<Item> BOSS_KILLER_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("boss_killer_skateboard"));
    public static final Item BOSS_KILLER_ITEM = Registry.register(BuiltInRegistries.ITEM, BOSS_KILLER_ITEM_KEY,
            new SkateboardItem(new Item.Properties().setId(BOSS_KILLER_ITEM_KEY).stacksTo(1)
                    .rarity(Rarity.EPIC).fireResistant(), SkateboardEntity.TIER_BOSS_KILLER));

    /** Fire, explosions, cactus, lightning: none of them can destroy a dropped God-Killer. */
    public static final TagKey<DamageType> GOD_KILLER_IMMUNE = TagKey.create(Registries.DAMAGE_TYPE, id("god_killer_immune"));
    public static final ResourceKey<Item> GOD_KILLER_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("god_killer_skateboard"));
    public static final Item GOD_KILLER_ITEM = Registry.register(BuiltInRegistries.ITEM, GOD_KILLER_ITEM_KEY,
            new SkateboardItem(new Item.Properties().setId(GOD_KILLER_ITEM_KEY)
                    .durability(35)
                    .rarity(Rarity.EPIC)
                    .component(DataComponents.DAMAGE_RESISTANT, new DamageResistant(GOD_KILLER_IMMUNE)), SkateboardEntity.TIER_GOD_KILLER));

    public static final ResourceKey<Item> SKELLY_HEAD_KEY = ResourceKey.create(Registries.ITEM, id("skelly_head"));
    public static final Item SKELLY_HEAD = Registry.register(BuiltInRegistries.ITEM, SKELLY_HEAD_KEY,
            new Item(new Item.Properties().setId(SKELLY_HEAD_KEY).rarity(Rarity.UNCOMMON)));

    /** Dropped only by the Skate King. Required to craft the God-Killer. */
    public static final ResourceKey<Item> KING_CROWN_KEY = ResourceKey.create(Registries.ITEM, id("skate_king_crown"));
    public static final Item KING_CROWN = Registry.register(BuiltInRegistries.ITEM, KING_CROWN_KEY,
            new Item(new Item.Properties().setId(KING_CROWN_KEY).stacksTo(1).rarity(Rarity.EPIC).fireResistant()
                    .component(DataComponents.DAMAGE_RESISTANT, new DamageResistant(GOD_KILLER_IMMUNE))));

    public static final ResourceKey<Item> HYPERHEART_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("hyperheart"));
    public static final Item HYPERHEART_ITEM = Registry.register(BuiltInRegistries.ITEM, HYPERHEART_ITEM_KEY,
            new Item(new Item.Properties().setId(HYPERHEART_ITEM_KEY).stacksTo(16).rarity(Rarity.EPIC).fireResistant()));

    public static final ResourceKey<Block> COMPRESSED_EYE_KEY = ResourceKey.create(Registries.BLOCK, id("compressed_eye_of_ender"));
    public static final Block COMPRESSED_EYE = Registry.register(BuiltInRegistries.BLOCK, COMPRESSED_EYE_KEY,
            new Block(BlockBehaviour.Properties.of()
                    .setId(COMPRESSED_EYE_KEY)
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(3.0f, 9.0f)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 5)
                    .sound(SoundType.AMETHYST)));
    public static final ResourceKey<Item> COMPRESSED_EYE_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("compressed_eye_of_ender"));
    public static final Item COMPRESSED_EYE_ITEM = Registry.register(BuiltInRegistries.ITEM, COMPRESSED_EYE_ITEM_KEY,
            new BlockItem(COMPRESSED_EYE, new Item.Properties().setId(COMPRESSED_EYE_ITEM_KEY).useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));

    public static final ResourceKey<EntityType<?>> SKATEBOARD_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("skateboard"));
    public static final EntityType<SkateboardEntity> SKATEBOARD = Registry.register(BuiltInRegistries.ENTITY_TYPE, SKATEBOARD_KEY,
            EntityType.Builder.<SkateboardEntity>of(SkateboardEntity::new, MobCategory.MISC)
                    .sized(0.6f, 0.25f)
                    .clientTrackingRange(10)
                    .build(SKATEBOARD_KEY));

    public static final ResourceKey<Block> RAMP_KEY = ResourceKey.create(Registries.BLOCK, id("skate_ramp"));
    public static final Block RAMP = Registry.register(BuiltInRegistries.BLOCK, RAMP_KEY,
            new RampBlock(BlockBehaviour.Properties.of()
                    .setId(RAMP_KEY)
                    .mapColor(MapColor.WOOD)
                    .strength(1.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
    public static final ResourceKey<Item> RAMP_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("skate_ramp"));
    public static final Item RAMP_ITEM = Registry.register(BuiltInRegistries.ITEM, RAMP_ITEM_KEY,
            new BlockItem(RAMP, new Item.Properties().setId(RAMP_ITEM_KEY).useBlockDescriptionPrefix()));

    public static final ResourceKey<Block> STASH_KEY = ResourceKey.create(Registries.BLOCK, id("wasted_stash"));
    public static final Block STASH = Registry.register(BuiltInRegistries.BLOCK, STASH_KEY,
            new StashBlock(BlockBehaviour.Properties.of()
                    .setId(STASH_KEY)
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0f, 3600000.0f) // unbreakable, like bedrock
                    .noLootTable()
                    .lightLevel(state -> 7)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));
    public static final BlockEntityType<StashBlockEntity> STASH_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, id("wasted_stash"),
            FabricBlockEntityTypeBuilder.create(StashBlockEntity::new, STASH).build());

    public static final ResourceKey<EntityType<?>> SKATEBOARD_PROJECTILE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("thrown_skateboard"));
    public static final EntityType<SkateboardProjectile> SKATEBOARD_PROJECTILE = Registry.register(BuiltInRegistries.ENTITY_TYPE, SKATEBOARD_PROJECTILE_KEY,
            EntityType.Builder.<SkateboardProjectile>of(SkateboardProjectile::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .noSave()
                    .build(SKATEBOARD_PROJECTILE_KEY));

    public static final ResourceKey<EntityType<?>> SKATE_KING_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("skate_king"));
    public static final EntityType<SkateKing> SKATE_KING = Registry.register(BuiltInRegistries.ENTITY_TYPE, SKATE_KING_KEY,
            EntityType.Builder.<SkateKing>of(SkateKing::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(SKATE_KING_KEY));

    public static final ResourceKey<Item> SKATE_KING_EGG_KEY = ResourceKey.create(Registries.ITEM, id("skate_king_spawn_egg"));
    public static final Item SKATE_KING_EGG = Registry.register(BuiltInRegistries.ITEM, SKATE_KING_EGG_KEY,
            new SpawnEggItem(new Item.Properties().setId(SKATE_KING_EGG_KEY).spawnEgg(SKATE_KING)));

    public static final ResourceKey<EntityType<?>> SKELLY_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("skateboard_skelly"));
    public static final EntityType<SkateboardSkelly> SKELLY = Registry.register(BuiltInRegistries.ENTITY_TYPE, SKELLY_KEY,
            FabricEntityType.Builder.createMob(SkateboardSkelly::new, MobCategory.MONSTER, mob -> mob
                            .spawnRestriction(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules))
                    .sized(0.6f, 1.99f)
                    .clientTrackingRange(8)
                    .build(SKELLY_KEY));
    public static final ResourceKey<Item> SKELLY_EGG_KEY = ResourceKey.create(Registries.ITEM, id("skateboard_skelly_spawn_egg"));
    public static final Item SKELLY_EGG = Registry.register(BuiltInRegistries.ITEM, SKELLY_EGG_KEY,
            new SpawnEggItem(new Item.Properties().setId(SKELLY_EGG_KEY).spawnEgg(SKELLY)));

    public static final ResourceKey<EntityType<?>> HYPERHEART_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("hyperheart"));
    public static final EntityType<HyperheartEntity> HYPERHEART = Registry.register(BuiltInRegistries.ENTITY_TYPE, HYPERHEART_KEY,
            EntityType.Builder.<HyperheartEntity>of(HyperheartEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(HYPERHEART_KEY));

    public static final ResourceKey<Block> SKATE_ALTAR_KEY = ResourceKey.create(Registries.BLOCK, id("skate_altar"));
    public static final Block SKATE_ALTAR = Registry.register(BuiltInRegistries.BLOCK, SKATE_ALTAR_KEY,
            new SkateAltarBlock(BlockBehaviour.Properties.of()
                    .setId(SKATE_ALTAR_KEY)
                    .mapColor(MapColor.METAL)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .lightLevel(state -> 10)
                    .sound(SoundType.METAL)
                    .pushReaction(PushReaction.BLOCK)));
    public static final ResourceKey<Item> SKATE_ALTAR_ITEM_KEY = ResourceKey.create(Registries.ITEM, id("skate_altar"));
    public static final Item SKATE_ALTAR_ITEM = Registry.register(BuiltInRegistries.ITEM, SKATE_ALTAR_ITEM_KEY,
            new BlockItem(SKATE_ALTAR, new Item.Properties().setId(SKATE_ALTAR_ITEM_KEY).useBlockDescriptionPrefix().rarity(Rarity.EPIC)));
    public static final BlockEntityType<SkateTrialBlockEntity> TRIAL_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, id("skate_altar"),
            FabricBlockEntityTypeBuilder.create(SkateTrialBlockEntity::new, SKATE_ALTAR).build());

    public static final StructureType<SkateParkStructure> SKATE_PARK_TYPE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE, id("skate_park"), () -> SkateParkStructure.CODEC);
    public static final StructurePieceType SKATE_PARK_PIECE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE, id("skate_park"), (StructurePieceType.ContextlessType) SkateParkPiece::new);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(SKATEBOARD_ITEM);
            entries.accept(BOSS_KILLER_ITEM);
            entries.accept(GOD_KILLER_ITEM);
            entries.accept(RAMP_ITEM);
            entries.accept(KING_CROWN);
            entries.accept(HYPERHEART_ITEM);
            entries.accept(SKELLY_HEAD);
            entries.accept(SKATE_ALTAR_ITEM);
        });
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> entries.accept(COMPRESSED_EYE_ITEM));

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> {
            entries.accept(SKATE_KING_EGG);
            entries.accept(SKELLY_EGG);
        });
        FabricDefaultAttributeRegistry.register(SKATE_KING, SkateKing.createAttributes());
        FabricDefaultAttributeRegistry.register(SKELLY, SkateboardSkelly.createAttributes());

        // Skateboard Skellies spawn at night across the overworld, a bit rarer than skeletons.
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, SKELLY, 25, 1, 2);

        Paralysis.init();

        // The Skate Altar can never be broken: not by survival players, not by creative players,
        // not by explosions or pistons, and not by the Wither or Ender Dragon (see block tags).
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (!state.is(SKATE_ALTAR)) return true;
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("The Skate Altar is indestructible."), true);
            return false;
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                level.getBlockState(pos).is(SKATE_ALTAR) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);

        ServerTickEvents.END_SERVER_TICK.register(WastedHandler::tick);

        PayloadTypeRegistry.playC2S().register(BailPayload.TYPE, BailPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RamPayload.TYPE, RamPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RagdollPayload.TYPE, RagdollPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BailPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            if (!(player.getVehicle() instanceof SkateboardEntity board)) return;
            float speed = Math.min(Math.max(payload.speed(), 0f), 1.5f);
            Vec3 dir = board.travelDirection();
            player.stopRiding();
            // Ragdoll: fling the rider forward and up like a sack of potatoes, then WASTED.
            player.setDeltaMovement(dir.x * (speed * 2.2 + 0.4), 0.7, dir.z * (speed * 2.2 + 0.4));
            player.hurtMarked = true;
            WastedHandler.start(player);
            board.speed = speed * 0.7f;
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_BIG_FALL, SoundSource.PLAYERS, 1.0f, 0.8f + player.getRandom().nextFloat() * 0.4f);
        });
    }
}
