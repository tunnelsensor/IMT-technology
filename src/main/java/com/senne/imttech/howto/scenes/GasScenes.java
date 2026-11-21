package com.senne.imttech.howto.scenes;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.gas.GasRegistry;
import com.senne.imttech.guns.Gear;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.registry.ModSounds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Hoofdstuk 160: de Poison Grenade en het gasmasker (een kamer vol gas, wie erin staat zonder masker krijgt gif, met een masker
 * loop je erdoor, de filter), en granaten uit een dispenser (een vlieger boven je uitgeschakelde laserbrug krijgt een EMP op
 * zijn kop). Hoe het echt werkt staat in LEESMIJ ("Gifgas: de Poison Grenade en het gasmasker").
 */
public final class GasScenes {
    private GasScenes() {}

    /** De kleur van het gas (zoals PoisonGas.RGB). */
    static final int GAS_GREEN = 0x9CC94A;

    /** Een gasmasker als uitrusting (op plek Gear.MASK van zijn rijtje, zie SceneLife). */
    static List<ItemStack> wearingMask() {
        List<ItemStack> worn = new ArrayList<>();
        for (int i = 0; i < Gear.MASK; i++) {
            worn.add(ItemStack.EMPTY);
        }
        worn.add(new ItemStack(GasRegistry.GAS_MASK.get()));
        return worn;
    }

    static BlockState door(boolean open, DoubleBlockHalf half) {
        return Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, open).setValue(DoorBlock.HALF, half);
    }

    // ================================================================ De Poison Grenade en het gasmasker

    /**
     * Een kamer met een glazen dak en een open deur, met een indringer erin. Jij gooit een Poison Grenade naar binnen en doet
     * de deur dicht: het gas vult de kamer. Zonder masker krijgt hij gif; met een gasmasker loopt hij erdoor. Dan de filter.
     */
    public static List<HowToScene> poisonGas() {
        HowToSceneBuilder s = new HowToSceneBuilder("poison_gas", "Poison grenade and gas mask").plate(8, 6).height(4);
        Vec3 you = new Vec3(1.6, 1.0, 5.3);
        BlockPos doorLow = new BlockPos(4, 1, 4);
        BlockPos doorHigh = new BlockPos(4, 2, 4);
        s.idle(6);
        // De kamer: muren van twee hoog (x 2 tot 7, z 0 tot 4), een glazen dak (glas houdt gas tegen, en zo kijk je erin).
        Map<BlockPos, BlockState> room = new LinkedHashMap<>();
        for (int y = 1; y <= 2; y++) {
            for (int x = 2; x <= 7; x++) {
                room.put(new BlockPos(x, y, 0), Blocks.STONE_BRICKS.defaultBlockState());
                room.put(new BlockPos(x, y, 4), Blocks.STONE_BRICKS.defaultBlockState());
            }
            for (int z = 1; z <= 3; z++) {
                room.put(new BlockPos(2, y, z), Blocks.STONE_BRICKS.defaultBlockState());
                room.put(new BlockPos(7, y, z), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        room.put(doorLow, door(true, DoubleBlockHalf.LOWER));
        room.put(doorHigh, door(true, DoubleBlockHalf.UPPER));
        s.place(room, HowToSceneBuilder.DROP);
        s.idle(6);
        s.place(HowToSceneBuilder.box(new BlockPos(2, 3, 0), new BlockPos(7, 3, 4), pos -> Blocks.GLASS.defaultBlockState()),
                HowToSceneBuilder.DROP);
        s.idle(8);
        Vec3 them = new Vec3(5.6, 1.0, 1.8);
        float themAim = RobotScenes.yawTo(them, new Vec3(4.5, 1.0, 4.0));
        s.stranger("them", "Intruder", HowToSceneBuilder.UNTIL_END, 0, themAim, Map.of(), them);
        s.idle(10);

        s.chapter("Poison gas");
        Vec3 inside = new Vec3(4.5, 1.0, 2.4);
        float aim = RobotScenes.yawTo(you, new Vec3(4.5, 1.0, 4.4));
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, aim,
                Map.of(EquipmentSlot.MAINHAND, new ItemStack(GasRegistry.POISON_GRENADE.get(), 4)), you);
        s.idle(8);
        int fuse = Math.round(ImtConfig.Weapons.POISON_FUSE_SECONDS * 20);
        int flight = 20;
        CompoundTag data = new CompoundTag();
        data.putInt("SmokeColor", -1);
        s.actor("poison", GasRegistry.POISON_GRENADE_ENTITY.get(), 400, flight, 0.0f, data,
                GrenadeScenes.then(GrenadeScenes.arc(WeaponScenes.muzzle(you, aim), new Vec3(4.5, 1.3, 5.0), 0.6),
                        new Vec3(4.5, 1.1, 3.6), inside));
        s.sound(SoundEvents.SNOWBALL_THROW, 0.4f, 0.7f);
        s.idle(flight + 2);
        // Deur dicht: het gas blijft binnen.
        s.change(doorLow, door(false, DoubleBlockHalf.LOWER));
        s.change(doorHigh, door(false, DoubleBlockHalf.UPPER));
        s.sound(SoundEvents.WOODEN_DOOR_CLOSE, 0.5f, 1.0f);
        s.idle(Math.max(1, fuse - flight - 2));
        s.sound(ModSounds.SMOKE_GRENADE_HISS.get(), 0.5f, 0.75f);
        // Tot het eind van het hoofdstuk over het masker (dan loopt hij er nog met zijn masker doorheen).
        s.smoke(450, inside.add(0, 0.5, 0), 4.0f, GAS_GREEN);
        s.text(150, new Vec3(5.0, 3.4, 2.0), Side.RIGHT,
                "After %s seconds a *Poison Grenade* hisses and fills the room with poison gas, for %s seconds. Like smoke it"
                        + " doesn't go through walls, glass or a closed door; a small closed room fills up completely.",
                HowToSceneBuilder.number(ImtConfig.Weapons.POISON_FUSE_SECONDS),
                HowToSceneBuilder.number(ImtConfig.Weapons.GAS_SECONDS));
        s.idle(155);

        s.chapter("It can kill");
        s.text(130, them.add(0, 2.2, 0), Side.RIGHT,
                "Whoever breathes it without a gas mask is poisoned: %s damage a second, through any armor, and it can kill."
                        + " It hits you and your friends too. Robots, drones and undead mobs don't breathe.",
                HowToSceneBuilder.number(ImtConfig.Weapons.GAS_DAMAGE));
        s.idle(135);

        s.chapter("Gas mask");
        s.person("them", strangerData(), HowToSceneBuilder.UNTIL_END, 40, themAim, Map.of(), wearingMask(), them,
                new Vec3(4.6, 1.0, 1.6));
        s.idle(10);
        s.text(140, new Vec3(4.6, 3.4, 1.6), Side.RIGHT,
                "A *Gas Mask* keeps the gas out. It has its own slot next to your helmet (right-click puts it on), so your"
                        + " glasses and a helmet still fit.");
        s.idle(145);

        s.chapter("The filter");
        s.item(150, new Vec3(1.0, 2.4, 2.0), new ItemStack(GasRegistry.GAS_MASK.get()), 0.9f);
        s.item(150, new Vec3(1.0, 1.4, 2.0), new ItemStack(GasRegistry.GAS_FILTER.get()), 0.7f);
        s.text(145, new Vec3(1.0, 3.2, 2.0), Side.LEFT,
                "The filter only runs down while you're in the gas: %s seconds. Then it's used up: put in a new *Gas Mask"
                        + " Filter* (click it onto the mask, or right-click it while you wear the mask).",
                HowToSceneBuilder.number(ImtConfig.Weapons.GAS_FILTER_SECONDS));
        s.idle(150);
        return List.of(s.build());
    }

    /** Een vreemde met een gewone skin (zoals HowToSceneBuilder.stranger). */
    private static CompoundTag strangerData() {
        CompoundTag data = new CompoundTag();
        data.putString("Profile", "Intruder");
        return data;
    }

    // ================================================================ Granaten uit een dispenser

    /**
     * Een balk met een dispenser die naar beneden kijkt en een I.M.T-relais erop. Een indringer vliegt eronder met het harnas;
     * het relais gaat aan, de dispenser laat een EMP Grenade vallen, en na de lont valt het harnas uit: hij valt. Daarna: het
     * werkt met elke granaat.
     */
    public static List<HowToScene> dispenser() {
        HowToSceneBuilder s = new HowToSceneBuilder("grenade_dispenser", "Grenades from a dispenser").plate(7, 5).height(5);
        BlockPos dispenser = new BlockPos(3, 4, 2);
        BlockPos relay = new BlockPos(3, 5, 2);
        s.idle(6);
        // Twee pilaren en een balk ertussen, met in het midden de dispenser (naar beneden) en het relais erbovenop.
        Map<BlockPos, BlockState> frame = new LinkedHashMap<>();
        for (int y = 1; y <= 3; y++) {
            frame.put(new BlockPos(1, y, 2), Blocks.STONE_BRICKS.defaultBlockState());
            frame.put(new BlockPos(5, y, 2), Blocks.STONE_BRICKS.defaultBlockState());
        }
        for (int x = 1; x <= 5; x++) {
            frame.put(new BlockPos(x, 4, 2), Blocks.STONE_BRICKS.defaultBlockState());
        }
        frame.put(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.DOWN));
        s.place(frame, HowToSceneBuilder.DROP);
        s.idle(6);
        s.place(relay, InteriorScenes.relay(false));
        s.idle(8);
        Vec3 flier = new Vec3(3.4, 2.3, 2.9);
        float flierYaw = RobotScenes.yawTo(flier, new Vec3(0.0, 2.3, 2.9));
        CompoundTag flying = SuitScenes.flying(0.7f);
        flying.putString("Profile", "Intruder");
        s.person("them", flying, HowToSceneBuilder.UNTIL_END, 50, flierYaw, SuitScenes.suit(false), List.of(),
                new Vec3(6.2, 2.3, 2.9), flier);
        s.idle(50);

        s.chapter("A grenade trap");
        s.text(130, HowToSceneBuilder.top(relay).add(0, 0.6, 0), Side.LEFT,
                "Every grenade also fires from a *dispenser*. Give it a redstone signal and it throws one, with the same fuse as"
                        + " by hand; pointing down, it just drops it.");
        s.idle(135);
        s.change(relay, InteriorScenes.relay(true));
        s.sound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.5f, 1.2f);
        s.sound(SoundEvents.DISPENSER_LAUNCH, 0.5f, 1.0f);
        int fuse = Math.round(ImtConfig.Weapons.ROLLING_FUSE_SECONDS * 20);
        Vec3 out = new Vec3(3.5, 3.1, 2.5);
        Vec3 floor = new Vec3(3.6, 1.0, 2.4);
        GrenadeScenes.lob(s, "emp", ModEntities.ROLLING_EMP_GRENADE.get(), new CompoundTag(), 10, fuse, out,
                new Vec3(3.5, 2.0, 2.45), floor);
        s.change(relay, InteriorScenes.relay(false));
        s.pulse(18, floor.add(0, 0.4, 0), (float) ImtConfig.Weapons.EMP_RADIUS, GrenadeScenes.EMP_BLUE);
        s.sound(ModSounds.EMP_BLAST.get(), 0.5f, 1.0f);
        // Zijn harnas valt uit: geen vlammen meer, en hij valt naar beneden.
        s.person("them", strangerData(), HowToSceneBuilder.UNTIL_END, 8, flierYaw, SuitScenes.suit(false), List.of(),
                flier, new Vec3(3.4, 1.0, 2.9));
        s.idle(10);
        s.text(140, flier.add(0, 1.6, 0), Side.RIGHT,
                "Like here: an intruder flies over your switched-off laser bridge. An *I.M.T relay* next to the dispenser drops"
                        + " an *EMP Grenade*, his Tech Suit cuts out for %s seconds, and down he goes.",
                HowToSceneBuilder.number(ImtConfig.Weapons.EMP_SECONDS));
        s.idle(145);

        s.chapter("Any grenade");
        Item[] shown = {ModItems.EMP_GRENADE.get(), ModItems.FRAG_GRENADE.get(), ModItems.SMOKE_GRENADE.get(),
                ModItems.FLASHBANG.get(), GasRegistry.POISON_GRENADE.get()};
        // Het rijtje links van het midden, de tekst rechts ervan (anders verdwijnt het rechterstuk van het rijtje achter de tekst).
        for (int i = 0; i < shown.length; i++) {
            s.item(120, new Vec3(0.5 + i * 0.75, 1.6, 4.4), new ItemStack(shown[i]), 0.7f);
        }
        s.text(115, new Vec3(3.9, 2.6, 4.4), Side.RIGHT,
                "It works with every grenade (the sticky ones too): a frag, smoke, a flashbang, or a *Poison Grenade* to fill a"
                        + " room with gas. A relay switched by your glasses, a diagram or a Relay Emitter fires it.");
        s.idle(120);
        return List.of(s.build());
    }
}
