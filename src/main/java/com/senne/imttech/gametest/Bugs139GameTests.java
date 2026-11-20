package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.shield.LaserAnimations;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.station.ChargerBlockEntity;
import com.senne.imttech.station.ChargingStationBlockEntity;
import com.senne.imttech.station.ChargingStationMenu;
import com.senne.imttech.workbench.HoloPiece;
import com.senne.imttech.workbench.SuitWorkbenchBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de bugs van hoofdstuk 139 (jouw lijst van 19 november) die geen eigen testbestand hebben: de pane van een
 * rayshield die terugkomt, de harnas-werkbank zonder stroom, en het laadstation dat 300 000 FE opslaat. De andere bugs
 * van dat hoofdstuk staan bij hun eigen onderwerp (het hacken in BypassGameTests, de plates in ArmorGameTests, de
 * autopiloot en het geheugen van de desktop in ImtTechGameTests).
 *
 * Elke test gebruikt een naam van een bestaande groep ("batch"): een nieuwe naam zet alle groepen in een andere
 * volgorde, en dan vallen tests om die er niets mee te maken hebben (zie de uitleg bij de wiebeltests).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class Bugs139GameTests {
    private Bugs139GameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    // ================================================================ De pane van een rayshield komt terug

    /** Hoeveel van deze plekken een stuk laserwand zijn. */
    private static int walls(GameTestHelper helper, List<BlockPos> cells) {
        int count = 0;
        for (BlockPos cell : cells) {
            if (helper.getBlockState(cell).is(ModBlocks.LASER_WALL.get())) {
                count++;
            }
        }
        return count;
    }

    /**
     * Jouw melding: "als een rayshield pane wordt gebroken, dan moet die geregenereerd worden in plaats van wachten op een
     * nieuwe pulse" (in creative gebroken, of weggehaald door het spel boven het platform in het End).
     *
     * Een zender met stroom en een wand van vier panes. Twee panes verdwijnen (zoals in creative): binnen twee seconden
     * staan ze er weer, zonder dat iemand de poort uit en aan zet. Staat de poort uit, dan komt er niets terug.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "laser_settings")
    public static void rayshield_pane_comes_back_by_itself(GameTestHelper helper) {
        BlockPos emitter = new BlockPos(2, 2, 12);
        helper.setBlock(emitter.west(), ModBlocks.HEAT_GENERATOR.get());
        ((ChargerBlockEntity) helper.getBlockEntity(emitter.west())).fill(20_000);
        // Een blok op vijf plekken van de zender: daar houdt de wand op (vier panes).
        helper.setBlock(emitter.east(5), Blocks.STONE);
        helper.setBlock(emitter, ModBlocks.LASER_EMITTER.get().defaultBlockState().setValue(LaserEmitterBlock.FACING, Direction.EAST));
        List<BlockPos> cells = List.of(emitter.east(1), emitter.east(2), emitter.east(3), emitter.east(4));
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(45, () -> {
            check(helper.getBlockState(emitter).getValue(LaserEmitterBlock.POWERED), "De zender ging niet aan");
            check(walls(helper, cells) == 4, "De wand staat er niet helemaal: " + walls(helper, cells) + " van de 4 panes");
            // Twee panes weg, zoals iemand in creative ze breekt.
            helper.setBlock(cells.get(1), Blocks.AIR);
            helper.setBlock(cells.get(2), Blocks.AIR);
            check(walls(helper, cells) == 2, "De panes gingen niet weg");
        });
        helper.runAfterDelay(90, () -> {
            check(walls(helper, cells) == 4, "De gebroken panes kwamen niet terug: " + walls(helper, cells) + " van de 4");
            check(!LaserAnimations.sliding(level, cells.stream().map(helper::absolutePos).toList()), "De wand schuift nog");
            // De poort uit: de wand schuift weg, en er komt niets meer terug.
            ((LaserEmitterBlock) ModBlocks.LASER_EMITTER.get()).setSwitched(level, helper.absolutePos(emitter),
                    helper.getBlockState(emitter), false);
        });
        helper.runAfterDelay(150, () -> {
            check(!helper.getBlockState(emitter).getValue(LaserEmitterBlock.POWERED), "De zender ging niet uit");
            check(walls(helper, cells) == 0, "Een poort die uit staat, zette toch panes neer: " + walls(helper, cells));
            helper.succeed();
        });
    }

    // ================================================================ De harnas-werkbank zonder stroom

    /** Een nep-speler naast de werkbank, in survival (anders is bouwen gratis), met materiaal voor een borstplaat. */
    @SuppressWarnings("removal")
    private static ServerPlayer benchUser(GameTestHelper helper, BlockPos bench) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(bench.getX() + 0.5, bench.getY(),
                bench.getZ() - 1.5));
        player.moveTo(spot.x, spot.y, spot.z);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        player.getInventory().setItem(1, new ItemStack(Items.NETHERITE_INGOT, 8));
        player.getInventory().setItem(2, new ItemStack(Items.AMETHYST_SHARD, 2));
        player.getInventory().setItem(3, new ItemStack(ModItems.COMPUTER_CHIP.get(), 3));
        return player;
    }

    /**
     * Jouw melding: "het hologram van de werkbank toont iets, ook als er geen stroom is; zonder stroom moet het niets
     * tonen". Het hologram zelf is iets van je scherm; hier kijken we na wat de werkbank dan nog doet.
     *
     * Zonder stroom: bouwen begint niet (en kost niets), en een stuk harnas kun je er niet op leggen. Met stroom wel.
     * Valt de stroom daarna weg, dan pak je het stuk dat er lag nog terug, maar een upgrade inbouwen gaat niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "workbench")
    public static void workbench_without_power_does_nothing_new(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 3, 6);
        helper.setBlock(pos, ModBlocks.SUIT_WORKBENCH.get());
        SuitWorkbenchBlockEntity bench = (SuitWorkbenchBlockEntity) helper.getBlockEntity(pos);
        ServerPlayer player = benchUser(helper, pos);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        helper.runAfterDelay(5, () -> {
            check(!bench.powered(), "Een werkbank zonder generator heeft toch stroom");
            check(!bench.interact(player, HoloPiece.CHEST) && bench.job() == SuitWorkbenchBlockEntity.JOB_NONE,
                    "Zonder stroom begon de werkbank toch te bouwen");
            check(player.getInventory().getItem(1).getCount() == 8, "Zonder stroom ging er toch materiaal weg");
            player.setItemInHand(hand, new ItemStack(ModItems.TECH_BOOTS.get()));
            check(!bench.interact(player, HoloPiece.BOOTS) && player.getMainHandItem().is(ModItems.TECH_BOOTS.get())
                    && bench.laid(HoloPiece.BOOTS).isEmpty(), "Zonder stroom gingen de laarzen toch op het hologram");
            // Nu met stroom: een volle generator ernaast.
            helper.setBlock(pos.east(), ModBlocks.HEAT_GENERATOR.get());
            ((ChargerBlockEntity) helper.getBlockEntity(pos.east())).fill(20_000);
        });
        helper.runAfterDelay(15, () -> {
            check(bench.powered(), "Met een volle generator ernaast heeft de werkbank geen stroom");
            check(bench.interact(player, HoloPiece.BOOTS) && player.getMainHandItem().isEmpty()
                    && bench.laid(HoloPiece.BOOTS).is(ModItems.TECH_BOOTS.get()), "Met stroom gingen de laarzen niet op het hologram");
            // De stroom valt weg.
            helper.setBlock(pos.east(), Blocks.AIR);
        });
        helper.runAfterDelay(25, () -> {
            check(!bench.powered(), "De werkbank heeft nog stroom zonder generator");
            player.setItemInHand(hand, new ItemStack(ModItems.THRUSTER_UPGRADE.get()));
            check(!bench.interact(player, HoloPiece.BOOTS) && player.getMainHandItem().getCount() == 1
                    && bench.job() == SuitWorkbenchBlockEntity.JOB_NONE, "Zonder stroom begon het inbouwen toch");
            player.setItemInHand(hand, ItemStack.EMPTY);
            check(bench.interact(player, HoloPiece.BOOTS), "Zonder stroom kon je de laarzen die er lagen niet terugpakken");
            check(bench.laid(HoloPiece.BOOTS).isEmpty(), "De laarzen liggen nog op de werkbank");
        });
        helper.succeedWhen(() -> {
            if (!player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.TECH_BOOTS.get())) {
                throw new GameTestAssertException("De laarzen zijn nog niet naar de speler gevlogen");
            }
        });
    }

    // ================================================================ Het laadstation slaat 300 000 FE op

    /**
     * Jouw melding: "het laadstation laadt tot 32.000 in plaats van tot 100%". De instelling mocht hooguit 32 000 zijn
     * (het scherm kon geen groter getal aan), dus een vol station laadde je bril (100 000 FE) maar voor een derde.
     *
     * Het station slaat nu op wat in de config staat (300 000), en dat is meer dan er in een bril past. Een vol station
     * zonder net laadt een lege bril helemaal vol. Het scherm krijgt de grote getallen in twee helften en plakt ze goed
     * aan elkaar.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "grid")
    public static void charging_station_stores_enough_for_the_glasses(GameTestHelper helper) {
        BlockPos pos = new BlockPos(10, 3, 10);
        helper.setBlock(pos, ModBlocks.CHARGING_STATION.get());
        ChargingStationBlockEntity station = (ChargingStationBlockEntity) helper.getBlockEntity(pos);
        int capacity = ChargingStationBlockEntity.capacity();
        ItemStack glasses = new ItemStack(ModItems.IMT_GLASSES.get());
        ImtData.setEnergy(glasses, 0);
        int max = ImtData.getMaxEnergy(glasses);
        check(capacity == Math.round(ImtConfig.Power.STATION_STORAGE) && capacity > 70_000,
                "Het laadstation slaat maar " + capacity + " FE op (de oude grens was 32 000)");
        check(capacity >= max, "In het laadstation (" + capacity + ") past minder dan in een bril (" + max + ")");
        station.fill(capacity);
        check(station.energy() == capacity, "Het station liet zich niet vullen: " + station.energy());
        // Het scherm: de getallen komen in twee helften van 16 bits.
        @SuppressWarnings("removal")
        ServerPlayer viewer = helper.makeMockServerPlayerInLevel();
        ChargingStationMenu menu = (ChargingStationMenu) station.createMenu(1, viewer.getInventory(), viewer);
        check(menu.getStationEnergy() == capacity && menu.getStationCapacity() == capacity,
                "Het scherm leest " + menu.getStationEnergy() + " / " + menu.getStationCapacity() + " in plaats van " + capacity);
        check(Math.abs(menu.getStationEnergyFraction() - 1.0f) < 0.001f, "De balk van een vol station staat niet op 100%");
        station.setItem(ChargingStationBlockEntity.SLOT_GLASSES, glasses);
        // Zonder net: alleen wat het station zelf heeft. 100 000 FE aan 500 per tick is 200 ticks.
        int ticks = (int) Math.ceil(max / (double) ImtConfig.Power.STATION_CHARGE_RATE) + 20;
        helper.runAfterDelay(ticks, () -> {
            ItemStack charged = station.getItem(ChargingStationBlockEntity.SLOT_GLASSES);
            check(ImtData.getEnergy(charged) == max, "De bril is niet vol: " + ImtData.getEnergy(charged) + " van " + max);
            check(station.energy() == capacity - max, "Het station heeft " + station.energy() + " over in plaats van "
                    + (capacity - max));
            check(menu.getStationEnergy() == capacity - max, "Het scherm leest " + menu.getStationEnergy());
            helper.succeed();
        });
    }
}
