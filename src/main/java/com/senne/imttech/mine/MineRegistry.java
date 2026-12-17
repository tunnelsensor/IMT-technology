package com.senne.imttech.mine;

import com.senne.imttech.ImtTech;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Wat Minecraft moet kennen van de Proximity Mine (hoofdstuk 144): blok, item en binnenkant. */
public final class MineRegistry {
    private MineRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ImtTech.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ImtTech.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ImtTech.MODID);

    public static final DeferredBlock<ProximityMineBlock> PROXIMITY_MINE = BLOCKS.registerBlock("proximity_mine",
            ProximityMineBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(0.5f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .noCollission());

    public static final DeferredItem<BlockItem> PROXIMITY_MINE_ITEM = ITEMS.registerItem("proximity_mine",
            properties -> new BlockItem(PROXIMITY_MINE.get(), properties) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.imttech.proximity_mine").withStyle(ChatFormatting.GRAY));
                }
            }, new Item.Properties());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProximityMineBlockEntity>> PROXIMITY_MINE_ENTITY =
            BLOCK_ENTITIES.register("proximity_mine",
                    () -> new BlockEntityType<>(ProximityMineBlockEntity::new, Set.of(PROXIMITY_MINE.get()), null));

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
