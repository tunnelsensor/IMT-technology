package com.senne.imttech.scanner;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.InputDeviceBlock;
import com.senne.imttech.logic.InputLight;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Wat Minecraft moet kennen van de vinger- en oogscanner en hun nagemaakte afdruk en oog (hoofdstuk 144). */
public final class ScannerRegistry {
    private ScannerRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ImtTech.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ImtTech.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion()
                .lightLevel(state -> state.getValue(InputDeviceBlock.LIGHT) == InputLight.OFF ? 0 : 4);
    }

    public static final DeferredBlock<ScannerBlock> FINGERPRINT_SCANNER = BLOCKS.registerBlock("fingerprint_scanner",
            p -> new ScannerBlock(p, false), props());
    public static final DeferredBlock<ScannerBlock> EYE_SCANNER = BLOCKS.registerBlock("eye_scanner",
            p -> new ScannerBlock(p, true), props());

    public static final DeferredBlock<MotionSensorBlock> MOTION_SENSOR = BLOCKS.registerBlock("motion_sensor",
            MotionSensorBlock::new, props());

    private static DeferredItem<BlockItem> blockItem(String name, DeferredBlock<? extends net.minecraft.world.level.block.Block> block) {
        return ITEMS.registerItem(name, properties -> new BlockItem(block.get(), properties) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                tooltip.add(Component.translatable("tooltip.imttech." + name).withStyle(ChatFormatting.GRAY));
            }
        }, new Item.Properties());
    }

    public static final DeferredItem<BlockItem> FINGERPRINT_SCANNER_ITEM = blockItem("fingerprint_scanner", FINGERPRINT_SCANNER);
    public static final DeferredItem<BlockItem> EYE_SCANNER_ITEM = blockItem("eye_scanner", EYE_SCANNER);
    public static final DeferredItem<BlockItem> MOTION_SENSOR_ITEM = blockItem("motion_sensor", MOTION_SENSOR);
    public static final DeferredItem<ScanCopyItem> FINGERPRINT_COPY = ITEMS.registerItem("fingerprint_copy",
            p -> new ScanCopyItem(p, false), new Item.Properties());
    public static final DeferredItem<ScanCopyItem> EYE_COPY = ITEMS.registerItem("eye_copy",
            p -> new ScanCopyItem(p, true), new Item.Properties());

    public static final DeferredItem<CardSkimmerItem> CARD_SKIMMER = ITEMS.registerItem("card_skimmer",
            CardSkimmerItem::new, new Item.Properties());

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
