package com.senne.imttech.howto.scenes;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.crystal.Blood;
import com.senne.imttech.crystal.CrystalCradleBlockEntity;
import com.senne.imttech.crystal.CrystalRegistry;
import com.senne.imttech.crystal.FocusLaserBlock;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.registry.ModBlocks;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Hoofdstuk 164: de e-chest hack. De machine (een Crystal Cradle met een Soul Crystal en aan elke kant een Focus Laser op
 * stroom), opladen, een Blood Drop erin, en dan de twee uitkomsten: onstabiel (zet hem uit of hij ontploft) of de Soul Link
 * (tien seconden ben je die speler: zijn ender chest, zijn kern). Hoe het echt werkt staat in LEESMIJ ("De e-chest hack").
 */
public final class CrystalScenes {
    private CrystalScenes() {}

    /** Een fake nummer voor de bloeddruppel in de scène (van niemand echt). */
    private static final UUID LOTTE = UUID.nameUUIDFromBytes("howto-lotte".getBytes());

    /** Wat de cradle tekent in deze fase (zoals CrystalCradleBlockEntity.getUpdateTag het naar jouw spel stuurt); een vol kristal. */
    private static CompoundTag cradle(boolean crystal, CrystalCradleBlockEntity.Phase phase, int progress, boolean beams) {
        return cradle(crystal, phase, progress, beams, 1.0f);
    }

    /** Hetzelfde, met een kristal dat zo vol is (0 tot 1). */
    private static CompoundTag cradle(boolean crystal, CrystalCradleBlockEntity.Phase phase, int progress, boolean beams, float full) {
        CompoundTag tag = new CompoundTag();
        if (crystal) {
            CompoundTag item = new CompoundTag();
            item.putString("id", "imttech:soul_crystal");
            item.putInt("count", 1);
            if (full < 1) {
                CompoundTag components = new CompoundTag();
                components.putInt("imttech:crystal_energy", Math.round(full * com.senne.imttech.crystal.SoulCrystalItem.capacity()));
                item.put("components", components);
            }
            tag.put("Crystal", item);
        }
        tag.putBoolean("On", phase != CrystalCradleBlockEntity.Phase.IDLE);
        tag.putInt("Phase", phase.ordinal());
        tag.putInt("Progress", progress);
        tag.putIntArray("Lasers", new int[]{2, 2, 2, 2});
        tag.putBoolean("Beams", beams);
        return tag;
    }

    private static BlockState laser(Direction lens, boolean lit) {
        return CrystalRegistry.FOCUS_LASER.get().defaultBlockState().setValue(FocusLaserBlock.FACING, lens)
                .setValue(FocusLaserBlock.LIT, lit);
    }

    public static List<HowToScene> echestHack() {
        HowToSceneBuilder s = new HowToSceneBuilder("echest_hack", "The e-chest hack").plate(7, 7).height(4);
        BlockPos center = new BlockPos(3, 1, 3);
        Map<BlockPos, Direction> lasers = new LinkedHashMap<>();
        lasers.put(center.north(2), Direction.SOUTH);
        lasers.put(center.east(2), Direction.WEST);
        lasers.put(center.south(2), Direction.NORTH);
        lasers.put(center.west(2), Direction.EAST);
        Vec3 crystalAt = new Vec3(3.5, 2.3, 3.5);
        s.idle(6);
        s.place(center, CrystalRegistry.CRYSTAL_CRADLE.get().defaultBlockState());
        s.idle(8);

        s.chapter("The machine");
        Map<BlockPos, BlockState> ring = new LinkedHashMap<>();
        lasers.forEach((pos, lens) -> ring.put(pos, laser(lens, false)));
        s.place(ring, HowToSceneBuilder.DROP);
        // Een generator achter de westelijke laser (er direct tegenaan is aangesloten); de rest hangt aan een kabel.
        s.place(center.west(3), ModBlocks.HEAT_GENERATOR.get().defaultBlockState());
        s.idle(8);
        s.text(140, HowToSceneBuilder.top(center).add(0, 0.6, 0), Side.RIGHT,
                "The *Crystal Cradle* with a *Focus Laser* on every side: up to %s blocks away, its lens to the cradle, each"
                        + " on power (%s FE a tick each while it runs).",
                HowToSceneBuilder.number(ImtConfig.Crystal.LASER_RANGE), HowToSceneBuilder.number(ImtConfig.Power.FOCUS_LASER));
        s.idle(145);

        s.chapter("The crystal");
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.IDLE, 0, false));
        s.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 0.8f);
        s.text(130, crystalAt.add(0, 0.6, 0), Side.RIGHT,
                "Right-click it with a *Soul Crystal*. There is no recipe: it lies in the vault of Biebia's End Lab, an outer"
                        + " island of the End.");
        s.idle(135);

        s.chapter("Charging");
        int charge = CrystalCradleBlockEntity.chargeTicks();
        lasers.forEach((pos, lens) -> s.change(pos, laser(lens, true)));
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.CHARGING, charge / 3, true));
        s.sound(SoundEvents.BEACON_ACTIVATE, 0.6f, 1.3f);
        s.text(110, crystalAt.add(0, 0.6, 0), Side.RIGHT,
                "Right-click the cradle: machine on. The lasers focus on the crystal for %s seconds; then it is charged.",
                HowToSceneBuilder.number(ImtConfig.Crystal.CHARGE_SECONDS));
        s.idle(60);
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.CHARGING, charge * 2 / 3, true));
        s.idle(55);
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.READY, 0, true));
        s.sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.6f, 1.3f);
        s.idle(10);

        s.chapter("Blood");
        s.item(130, new Vec3(1.0, 2.6, 5.6), Blood.drop(LOTTE, "Lotte"), 0.8f);
        s.text(130, new Vec3(1.0, 3.3, 5.6), Side.LEFT,
                "Kill a player and draw a *Blood Drop* from their body (the red slot, %s seconds). Throw it into the charged"
                        + " crystal, or right-click with it.",
                HowToSceneBuilder.number(ImtConfig.Crystal.BLOOD_SECONDS));
        s.idle(135);
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.BUILDING, 0, true));
        s.sound(SoundEvents.CONDUIT_ACTIVATE, 0.6f, 0.7f);
        s.idle(30);

        s.chapter("Dangerous");
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.UNSTABLE, 0, true));
        s.sound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.6f, 0.6f);
        s.text(150, crystalAt.add(0, 0.6, 0), Side.RIGHT,
                "%s%% of the time the crystal turns unstable. Switch the machine off within %s seconds (right-click, or cut the"
                        + " power): nothing happens, but the crystal is broken. Wait, and it explodes.",
                HowToSceneBuilder.number(ImtConfig.Crystal.EXPLODE_CHANCE * 100),
                HowToSceneBuilder.number(ImtConfig.Crystal.UNSTABLE_SECONDS));
        s.idle(80);
        lasers.forEach((pos, lens) -> s.change(pos, laser(lens, false)));
        s.blockData(center, cradle(false, CrystalCradleBlockEntity.Phase.IDLE, 0, false));
        s.sound(SoundEvents.GLASS_BREAK, 0.6f, 0.7f);
        s.idle(75);

        s.chapter("Soul Link");
        lasers.forEach((pos, lens) -> s.change(pos, laser(lens, true)));
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.LINKED, 0, true));
        s.place(center.east(2).south(2), Blocks.ENDER_CHEST.defaultBlockState());
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 225, Map.of(EquipmentSlot.MAINHAND, ItemStack.EMPTY), new Vec3(5.5, 1.0, 6.4));
        s.idle(8);
        s.text(160, crystalAt.add(0, 0.6, 0), Side.RIGHT,
                "Stable: for %s seconds you are that player. An ender chest opens THEIR chest, and their security core, zone and"
                        + " devices count you as them. They notice nothing. It costs you %s health a second.",
                HowToSceneBuilder.number(ImtConfig.Crystal.LINK_SECONDS), HowToSceneBuilder.number(ImtConfig.Crystal.LINK_DAMAGE));
        s.idle(165);

        s.chapter("Recharge");
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.CHARGING, 0, true, 0.15f));
        s.text(120, crystalAt.add(0, 0.6, 0), Side.RIGHT,
                "Afterwards the crystal is whole, but its power is gone. Leave it in the running machine: the lasers put their"
                        + " power into it until it holds %s FE again.",
                String.format(java.util.Locale.ROOT, "%,d", com.senne.imttech.crystal.SoulCrystalItem.capacity()));
        s.idle(60);
        s.blockData(center, cradle(true, CrystalCradleBlockEntity.Phase.CHARGING, 0, true, 0.6f));
        s.idle(65);
        return List.of(s.build());
    }
}
