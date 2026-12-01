package com.senne.imttech.client.dev;

import com.senne.imttech.ImtTech;
import com.senne.imttech.client.SuitFlight;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Hoofdstuk 162 in de rondleiding ({@code gradlew runVisualCheck -Ponly=bugs162}): de bug "door damage tijdens vliegen val
 * je naar beneden, de recoil is ook zo dat je hard naar beneden vliegt", nagemeten in het echte spel (het plan vroeg dat:
 * eerst in het spel nakijken).
 *
 * De ronde trekt het harnas aan, zet de stuwraketten aan, stijgt drie seconden en blijft dan vier seconden hangen. Dan
 * krijg je een klap van de server (één punt schade), en de ronde meet tien ticks lang hoe hard je omlaag gaat. In het
 * logboek (zoek op "bugs162") staat: de valsnelheid die de server vlak voor de klap voor je bijhield, de laagste snelheid
 * in de hoogte na de klap in je eigen spel, en of je stuwraketten nog aan staan. Vóór de fix: de server hield bijna -4
 * bij en je spel kreeg dat opgelegd (je schoot omlaag). Na de fix: de server houdt je echte snelheid bij (rond 0), en je
 * blijft hangen. Screenshot fl01: vlak na de klap.
 */
final class Bugs162Tour {
    private Bugs162Tour() {}

    /** Een open plek, ver van de andere stukken van de rondleiding. */
    private static final BlockPos SPOT = new BlockPos(330, -60, -330);

    private static double serverFall;
    private static double lowest;
    private static double heightBefore;

    static void tour(DevScript t) {
        t.command(0, "gamemode survival @a");
        t.command(0, "time set noon");
        t.stand(0, SPOT.getX() + 0.5, SPOT.getY() + 1, SPOT.getZ() + 0.5, 0, 10);
        t.waitUntil(200, () -> VisualCheck.raidLeaveTicking(SPOT));
        t.onServer(10, Bugs162Tour::suitUp);
        // De bril start op en de server geeft het vliegen vrij; dan dubbel op spatie, zoals een speler (Minecraft zet dan
        // vliegen aan, en SuitFlight maakt daar de stuwraketten van). De tweede tik houden we drie seconden vast: stijgen.
        t.key(120, () -> Minecraft.getInstance().options.keyJump, true);
        t.key(2, () -> Minecraft.getInstance().options.keyJump, false);
        t.key(2, () -> Minecraft.getInstance().options.keyJump, true);
        t.key(60, () -> Minecraft.getInstance().options.keyJump, false);
        // Vier seconden hangen: in die tijd liep de valsnelheid in de boekhouding van de server op.
        t.step(80, () -> {
            heightBefore = player().getY();
            lowest = 0;
            ImtTech.LOGGER.info("[visual check] bugs162: hangt op y = {} met de stuwraketten {}", String.format("%.1f", heightBefore),
                    SuitFlight.isEngaged() ? "aan" : "UIT");
        });
        t.onServer(0, player -> {
            serverFall = player.getDeltaMovement().y;
            player.hurt(player.damageSources().generic(), 1.0f);
        });
        for (int tick = 0; tick < 10; tick++) {
            t.step(1, () -> lowest = Math.min(lowest, player().getDeltaMovement().y));
        }
        t.shot(0, "fl01_hit_while_flying");
        t.step(10, () -> ImtTech.LOGGER.info("[visual check] bugs162: de server hield vlak voor de klap een valsnelheid van {} bij; "
                        + "laagste snelheid in de hoogte in de tien ticks na de klap: {}; {} blokken gezakt; stuwraketten {}",
                String.format("%.2f", serverFall), String.format("%.2f", lowest),
                String.format("%.1f", heightBefore - player().getY()), SuitFlight.isEngaged() ? "aan" : "UIT"));
        // Opruimen: het harnas uit (dan stoppen de stuwraketten vanzelf) en terug op de grond.
        t.onServer(20, player -> {
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            player.teleportTo(SPOT.getX() + 0.5, SPOT.getY() + 1, SPOT.getZ() + 0.5);
            player.setHealth(player.getMaxHealth());
        });
        t.command(10, "gamemode creative @a");
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    /** Twee kernen voor de meldingen zonder stroom: een eigen (links) en een van niemand (rechts, voor de hack). */
    private static final BlockPos OWN_CORE = new BlockPos(350, -60, -330);
    private static final BlockPos HACK_CORE = OWN_CORE.east(3);

    /**
     * Hoofdstuk 162 ({@code gradlew runVisualCheck -Ponly=nopower}): de meldingen van een kern zonder stroom. np01: je eigen
     * kern zonder generator aanklikken (de desktop gaat niet open; de melding zegt waarom). np02: een hack op een kern van
     * niemand, en dan valt zijn stroom weg (de terminal gaat dicht; de melding zegt dat de hack stilligt).
     */
    static void noPower(DevScript t) {
        t.command(0, "time set noon");
        t.stand(0, OWN_CORE.getX() + 2.0, OWN_CORE.getY(), OWN_CORE.getZ() + 3.5, 180, 20);
        t.waitUntil(200, () -> VisualCheck.raidLeaveTicking(OWN_CORE));
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            for (BlockPos core : new BlockPos[] {OWN_CORE, HACK_CORE}) {
                level.setBlockAndUpdate(core.above(), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(core.below(), Blocks.STONE.defaultBlockState()); // geen generator van een vorige ronde
                level.setBlockAndUpdate(core, ModBlocks.SECURITY_CORE.get().defaultBlockState());
            }
            if (level.getBlockEntity(OWN_CORE) instanceof SecurityCoreBlockEntity own) {
                own.setOwner(player);
                own.ensureSystem(level);
                own.refreshOnline(level);
            }
            com.senne.imttech.security.os.SecurityOs.open(player, OWN_CORE);
        });
        t.shot(5, "np01_core_without_power");
        // De kern van niemand krijgt een generator, de hack begint, en dan valt de stroom weg.
        t.onServer(40, player -> {
            DevWorld.powerCore(player.serverLevel(), HACK_CORE);
            com.senne.imttech.security.TowerHack.placeLaptop(player, HACK_CORE, new ItemStack(ModItems.HACKING_LAPTOP.get()));
        });
        t.onServer(30, player -> {
            ServerLevel level = player.serverLevel();
            level.setBlockAndUpdate(HACK_CORE.below(), Blocks.STONE.defaultBlockState());
            if (level.getBlockEntity(HACK_CORE) instanceof SecurityCoreBlockEntity core) {
                core.powerTick(level);
            }
            com.senne.imttech.security.TowerHack.check(player);
        });
        t.shot(5, "np02_hack_paused");
        // Opruimen: de laptop van de kern (anders staat hij er de volgende ronde nog).
        t.onServer(20, player -> player.serverLevel().setBlockAndUpdate(HACK_CORE.above(), Blocks.AIR.defaultBlockState()));
    }

    /** Een volle bril en het hele harnas aan. */
    private static void suitUp(ServerPlayer player) {
        DevWorld.wearGlasses(player);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.TECH_CHESTPLATE.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.TECH_LEGGINGS.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.TECH_BOOTS.get()));
        player.setHealth(player.getMaxHealth());
    }
}
