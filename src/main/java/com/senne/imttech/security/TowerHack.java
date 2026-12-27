package com.senne.imttech.security;

import com.senne.imttech.network.HackCommandPayload;
import com.senne.imttech.network.HackScreenPayload;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * De DLA Tower overnemen met een laptop.
 *
 * 1. Je klikt met de laptop op de beveiligingskern: je zet hem opengeklapt bovenop de kern
 *    (HackingLaptopBlock) en de hack begint. Het alarm gaat af, en alle beveiligingsdrones van de
 *    toren komen op je af.
 * 2. De terminal gaat open (client/HackScreen, de puzzel zelf is HackTerminal). Elk commando dat je
 *    typt, gaat naar de laptop en die onthoudt het. Het spel loopt door: terwijl jij typt,
 *    schieten de torentjes en drones gewoon op je.
 * 3. Sluit je het scherm (Esc), loop je weg (verder dan MAX_DISTANCE) of ga je dood, dan gaat
 *    alleen het scherm dicht. Je voortgang staat op de laptop: rechtsklik erop en je gaat verder
 *    waar je was.
 * 4. Na elk commando speelt de server alles na. Is het beveiligingsprogramma nu van jou (en duurde
 *    het niet onmogelijk kort), dan is de toren van jou en krijg je de laptop terug.
 */
public final class TowerHack {
    private TowerHack() {}

    /** Zo dicht bij de laptop moet je blijven om te typen (in blokken). */
    public static final double MAX_DISTANCE = 6.0;
    /** Sneller dan dit kan niemand de hack uitspelen (in ticks): anders klopt er iets niet. */
    public static final int MIN_TICKS = 160;

    /** Wie nu de terminal van welke laptop open heeft. */
    private static final Map<UUID, BlockPos> VIEWING = new HashMap<>();

    /**
     * Met de laptop op de kern geklikt: hem erop zetten en de hack beginnen. Staat jouw laptop
     * er al, dan ga je gewoon verder. Geeft true als er iets gebeurde.
     */
    public static boolean placeLaptop(ServerPlayer player, BlockPos corePos, ItemStack laptopItem) {
        ServerLevel level = player.serverLevel();
        if (level.getBlockEntity(corePos) instanceof com.senne.imttech.computer.ComputerBlockEntity computer) {
            return placeOnComputer(player, corePos, computer, laptopItem);
        }
        if (!(level.getBlockEntity(corePos) instanceof SecurityCoreBlockEntity core)) {
            return false;
        }
        BlockPos top = corePos.above();
        if (level.getBlockState(top).is(ModBlocks.HACKING_LAPTOP.get())) {
            open(player, top); // zonder stroom gaat hij niet open: open() zegt dan dat de hack stilligt
            return true;
        }
        // Hoofdstuk 162 (jouw melding: "zonder stroom mag de seccore niet opengaan of iets kunnen doen"): een kern zonder
        // stroom staat uit, dus er valt niets te hacken. Wie de stroom doorknipt, kan de kern weghakken (de zone werkt dan
        // ook niet), maar niet overnemen.
        if (!core.isOnline()) {
            com.senne.imttech.security.os.SecurityOs.noPower(player);
            return false;
        }
        if (SecurityCores.isFriend(level, core, player)) {
            player.displayClientMessage(Component.translatable("security.imttech.msg.already_yours")
                    .withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        if (!level.getBlockState(top).canBeReplaced()) {
            player.displayClientMessage(Component.translatable("security.imttech.msg.no_room")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        // Opengeklapt, met het scherm naar jou toe.
        level.setBlockAndUpdate(top, ModBlocks.HACKING_LAPTOP.get().defaultBlockState()
                .setValue(HackingLaptopBlock.FACING, player.getDirection().getOpposite()));
        if (!(level.getBlockEntity(top) instanceof HackingLaptopBlockEntity laptop)) {
            return false;
        }
        laptop.start(player, level.random.nextLong(), level.getGameTime());
        if (!player.getAbilities().instabuild) {
            laptopItem.shrink(1);
        }
        level.playSound(null, top, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1.0f, 1.2f);
        alarm(level, corePos, core, player);
        open(player, top);
        return true;
    }

    // ================================================================ Een computer hacken (hoofdstuk 172)

    /** Sneller dan dit raadt niemand het wachtwoord van een computer (in ticks): anders klopt er iets niet. */
    public static final int MIN_COMPUTER_TICKS = 80;
    /** Zo lang mag je op een computer waarvan je het wachtwoord raadde (in ticks): 10 minuten. */
    public static final int COMPUTER_ACCESS_TICKS = 12_000;

    /**
     * Hoofdstuk 172 (jouw wens: "de auth kan gehackt worden door het wachtwoord van een pc te raden zoals je dat bij de core
     * doet"): de laptop op een computer. Dezelfde terminal als bij de kern, maar je bent klaar zodra je het wachtwoord raadde
     * (de stap LOGIN). Daarna mag je een tijd op die computer, met wat hij mag (zie {@link #finishComputer}). Geen alarm,
     * wel een regel in het logboek van de kern.
     */
    private static boolean placeOnComputer(ServerPlayer player, BlockPos pos, com.senne.imttech.computer.ComputerBlockEntity computer,
                                           ItemStack laptopItem) {
        ServerLevel level = player.serverLevel();
        BlockPos top = pos.above();
        if (level.getBlockState(top).is(ModBlocks.HACKING_LAPTOP.get())) {
            open(player, top);
            return true;
        }
        SecurityCoreBlockEntity core = computer.core(level);
        if (core == null || !core.isOnline()) {
            com.senne.imttech.security.os.SecurityOs.noPower(player);
            return false;
        }
        if (computer.isHackedBy(player.getUUID(), level.getGameTime())) {
            player.displayClientMessage(Component.literal("You already cracked this computer: use its monitor.")
                    .withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        if (!level.getBlockState(top).canBeReplaced()) {
            player.displayClientMessage(Component.translatable("security.imttech.msg.no_room").withStyle(ChatFormatting.RED), true);
            return false;
        }
        level.setBlockAndUpdate(top, ModBlocks.HACKING_LAPTOP.get().defaultBlockState()
                .setValue(HackingLaptopBlock.FACING, player.getDirection().getOpposite()));
        if (!(level.getBlockEntity(top) instanceof HackingLaptopBlockEntity laptop)) {
            return false;
        }
        laptop.start(player, level.random.nextLong(), level.getGameTime());
        if (!player.getAbilities().instabuild) {
            laptopItem.shrink(1);
        }
        level.playSound(null, top, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1.0f, 1.2f);
        core.logEvent(com.senne.imttech.security.os.EventLog.Type.LOGIN_FAIL, "Someone is breaking into " + computer.name(),
                computer.name(), List.of(), com.senne.imttech.logic.program.Op.WEIRD_CONNECTION);
        open(player, top);
        return true;
    }

    /** Het wachtwoord van de computer is geraden: je mag er nu een tijd op, en de laptop gaat terug in je rugzak. */
    private static void finishComputer(ServerPlayer player, ServerLevel level, BlockPos laptopPos, HackingLaptopBlockEntity laptop,
                                       com.senne.imttech.computer.ComputerBlockEntity computer) {
        long took = level.getGameTime() - laptop.startedAt();
        VIEWING.remove(player.getUUID());
        ModNetwork.sendTo(player, HackScreenPayload.close(laptopPos));
        if (took < MIN_COMPUTER_TICKS || !player.isAlive()) {
            laptop.start(player, level.random.nextLong(), level.getGameTime());
            player.displayClientMessage(Component.translatable("security.imttech.msg.hack_failed").withStyle(ChatFormatting.RED), true);
            return;
        }
        computer.grantHack(player.getUUID(), level.getGameTime() + COMPUTER_ACCESS_TICKS);
        SecurityCoreBlockEntity core = computer.core(level);
        if (core != null) {
            core.logEvent(com.senne.imttech.security.os.EventLog.Type.LOGIN, player.getGameProfile().getName() + " cracked "
                    + computer.name(), computer.name(), List.of());
        }
        level.playSound(null, laptopPos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6f, 1.6f);
        player.displayClientMessage(Component.literal("Password cracked: you can use " + computer.name()
                + " for 10 minutes (right-click its monitor).").withStyle(ChatFormatting.GREEN), true);
        level.removeBlock(laptopPos, false);
        ItemStack back = new ItemStack(ModItems.HACKING_LAPTOP.get());
        if (!player.getInventory().add(back)) {
            player.drop(back, false);
        }
    }

    /** Alarm! De drones van deze kern komen allemaal op je af. */
    private static void alarm(ServerLevel level, BlockPos corePos, SecurityCoreBlockEntity core, ServerPlayer player) {
        level.playSound(null, corePos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, 0.6f);
        if (SecurityCores.isIntruder(level, core, player)) {
            for (SecurityDroneEntity drone : level.getEntitiesOfClass(SecurityDroneEntity.class, core.area(),
                    drone -> corePos.equals(drone.home()))) {
                drone.setTarget(player);
            }
            // DLA's security drones (hoofdstuk 25) krijgen de opdracht "alarm": ze komen kijken.
            com.senne.imttech.robot.TowerDrones.alarm(level, core, player);
            com.senne.imttech.robot.TowerRobots.alarm(level, core, player);
        }
        player.displayClientMessage(Component.translatable("security.imttech.msg.hack_started")
                .withStyle(ChatFormatting.RED), true);
    }

    /** De terminal van deze laptop openen, met alles wat je al typte. */
    public static void open(ServerPlayer player, BlockPos laptopPos) {
        if (!(player.serverLevel().getBlockEntity(laptopPos) instanceof HackingLaptopBlockEntity laptop)) {
            return;
        }
        if (!laptop.isOwner(player)) {
            player.displayClientMessage(Component.translatable("security.imttech.msg.not_your_laptop",
                    laptop.ownerName()).withStyle(ChatFormatting.RED), true);
            return;
        }
        // Hoofdstuk 162: zonder stroom staat de kern uit en ligt de hack stil, dus de terminal gaat niet open. Jouw spel
        // speelt elk commando zelf mee: een scherm dat openblijft terwijl de server niets aanneemt, loopt uit de pas (het
        // kon zelfs "ACCESS GRANTED" tonen terwijl er niets gebeurde).
        if (coreWithoutPower(player.serverLevel(), laptopPos)) {
            player.displayClientMessage(Component.translatable("security.imttech.msg.hack_no_power")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (player.serverLevel().getBlockEntity(laptopPos.below()) instanceof SecurityCoreBlockEntity core) {
            int locked = com.senne.imttech.security.os.SecurityOs.lockedSeconds(player, core);
            if (locked > 0) {
                player.displayClientMessage(Component.literal("You sprang a trap: this core locks you out for " + locked + " s.")
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
        }
        VIEWING.put(player.getUUID(), laptopPos.immutable());
        // Hoofdstuk 169: de server heeft de terminal; je spel krijgt alleen de regels.
        HackTerminal terminal = laptop.terminal();
        List<HackTerminal.Line> lines = new java.util.ArrayList<>(terminal.output());
        if (!laptop.commands().isEmpty()) {
            lines.add(new HackTerminal.Line("Session restored from the laptop. You are where you left off.",
                    HackTerminal.Kind.HINT));
        }
        ModNetwork.sendTo(player, HackScreenPayload.open(laptopPos, terminal, lines, laptop.commands()));
    }

    /** Je typte een commando: de laptop onthoudt het, en de server kijkt of je klaar bent. */
    public static void handleCommand(ServerPlayer player, HackCommandPayload payload) {
        BlockPos pos = payload.pos();
        ServerLevel level = player.serverLevel();
        if (!pos.equals(VIEWING.get(player.getUUID())) || !level.isLoaded(pos) || !closeEnough(player, pos)
                || !(level.getBlockEntity(pos) instanceof HackingLaptopBlockEntity laptop) || !laptop.isOwner(player)) {
            return;
        }
        // Hoofdstuk 162: viel de stroom van de kern weg terwijl je bezig was, dan ligt de hack stil: dit commando telt niet,
        // en de terminal gaat dicht (jouw spel speelde het al mee; zo loopt het scherm niet uit de pas). Wat je eerder
        // typte, blijft op de laptop: met stroom ga je verder waar je was.
        if (coreWithoutPower(level, pos)) {
            pauseWithoutPower(player, pos);
            return;
        }
        if (payload.tab()) {
            // Tab: de server weet welke woorden en bestanden er zijn, je spel niet.
            ModNetwork.sendTo(player, HackScreenPayload.completion(pos, laptop.terminal(), laptop.terminal().complete(payload.command())));
            return;
        }
        String command = payload.command().strip();
        if (command.isEmpty() || laptop.busy(level.getGameTime())) {
            return;
        }
        HackTerminal terminal = laptop.terminal(); // eerst bouwen (zonder dit commando), dan pas onthouden
        if (terminal.stage() == HackTerminal.Stage.DONE || !laptop.add(command)) {
            return;
        }
        HackTerminal.Step step = terminal.step(command);
        laptop.busyFor(level.getGameTime(), step.delayMillis());
        ModNetwork.sendTo(player, HackScreenPayload.step(pos, terminal, step));
        if (level.getBlockEntity(pos.below()) instanceof SecurityCoreBlockEntity core) {
            if (terminal.wrongGuess()) {
                // Hoofdstuk 169: geen melding, wel een regel die een eigen script kan zien (when logged:).
                core.logEvent(com.senne.imttech.security.os.EventLog.Type.LOGIN_FAIL,
                        player.getGameProfile().getName() + " tried a wrong password", "", List.of());
            }
            if (terminal.sprung() != null) {
                VIEWING.remove(player.getUUID());
                ModNetwork.sendTo(player, HackScreenPayload.close(pos));
                com.senne.imttech.security.os.SecurityOs.springTrap(player, core, terminal.sprung());
                return;
            }
        }
        // Hoofdstuk 172: op een computer ben je klaar zodra het wachtwoord geraden is (voorbij de stap LOGIN).
        if (level.getBlockEntity(pos.below()) instanceof com.senne.imttech.computer.ComputerBlockEntity computer) {
            if (terminal.stage().ordinal() > HackTerminal.Stage.LOGIN.ordinal()) {
                finishComputer(player, level, pos, laptop, computer);
            }
            return;
        }
        if (terminal.stage() == HackTerminal.Stage.DONE) {
            finish(player, level, pos, laptop);
        }
    }

    /** Het beveiligingsprogramma is van jou: de toren ook, en de laptop gaat terug in je rugzak. */
    private static void finish(ServerPlayer player, ServerLevel level, BlockPos laptopPos, HackingLaptopBlockEntity laptop) {
        BlockPos corePos = laptopPos.below();
        if (!(level.getBlockEntity(corePos) instanceof SecurityCoreBlockEntity core)) {
            return;
        }
        long took = level.getGameTime() - laptop.startedAt();
        if (took < MIN_TICKS || !player.isAlive()) {
            // Onmogelijk snel: een valsspelend spel. Dan een nieuwe puzzel, en opnieuw beginnen.
            laptop.start(player, level.random.nextLong(), level.getGameTime());
            VIEWING.remove(player.getUUID());
            ModNetwork.sendTo(player, HackScreenPayload.close(laptopPos));
            player.displayClientMessage(Component.translatable("security.imttech.msg.hack_failed")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (com.senne.imttech.training.Training.hacked(level, corePos, player)) {
            // Een inbraakoefening (hoofdstuk 27): geslaagd, en de kern blijft van wie hij was. De oefening gaf de laptop al
            // terug (en het rapport zegt hoe lang het duurde).
            VIEWING.remove(player.getUUID());
            level.playSound(null, corePos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0f, 1.4f);
            player.displayClientMessage(Component.literal("Core hacked: the drill is passed").withStyle(ChatFormatting.GREEN), true);
            return;
        }
        core.setOwner(player);
        // Een overname wist de toegang: de vertrouwde spelers van de vorige eigenaar en zijn wachtwoord zijn weg, en de
        // apparaten staan weer zoals bij een nieuwe kern (jouw ontwerp van 28 september: "de nieuwe eigenaar zet een nieuw
        // wachtwoord, de vertrouwde lijst wordt leeggemaakt"; de mappen en notities blijven). Dat stond al in
        // resetAccessForNewOwner, maar de echte hack riep het nooit aan. Gevonden door de nalezing van hoofdstuk 122: zonder
        // dit bleven de vrienden van de vorige eigenaar hun bril op het datacenter van de hacker draaien, en werkte het
        // oude wachtwoord nog (ook met de laptop van op afstand).
        core.resetAccessForNewOwner();
        // Hoofdstuk 158 (gevonden door de nalezing van het ontwerp): wie nog een desktop van deze kern open had (de vorige
        // eigenaar met zijn laptop), ligt eruit; anders kon hij nog alles van deze kern naar zijn eigen kern forwarden. De
        // forwards van deze kern naar andere kernen blijven staan (ze werken zolang het IP en het wachtwoord van DIE kern
        // kloppen); de nieuwe eigenaar ziet ze in de app Forward, en het logboek zegt hoeveel het er zijn.
        com.senne.imttech.security.os.SecurityOs.kickOthers(player, corePos);
        int forwards = 0;
        if (core.systemId() != null) {
            var book = com.senne.imttech.security.net.NetworkBooks.get(level.getServer()).book(core.systemId());
            forwards = book == null ? 0 : book.forwards().size();
        }
        if (forwards > 0) {
            core.logEvent(com.senne.imttech.security.os.EventLog.Type.SYSTEM, forwards + (forwards == 1 ? " device of this system is"
                    : " devices of this system are") + " forwarded to other systems: see the app Forward");
        }
        // DLA's drones (hoofdstuk 25) zijn nu van jou.
        com.senne.imttech.robot.TowerDrones.handOver(level, core, player);
        com.senne.imttech.robot.TowerRobots.handOver(level, core, player); // en zijn bewakersrobots (hoofdstuk 60)
        level.playSound(null, corePos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0f, 1.4f);
        player.displayClientMessage(Component.translatable("security.imttech.msg.hack_done")
                .withStyle(ChatFormatting.GREEN), true);
        player.sendSystemMessage(Component.translatable("security.imttech.msg.tower_yours")
                .withStyle(ChatFormatting.AQUA));
        // Wie jou nu nog aanvalt, stopt daarmee.
        for (SecurityDroneEntity drone : level.getEntitiesOfClass(SecurityDroneEntity.class, core.area(),
                drone -> corePos.equals(drone.home()))) {
            drone.setTarget(null);
        }
        // Het scherm laat zelf nog even "ACCESS GRANTED" zien; daarna gaat het dicht.
        VIEWING.remove(player.getUUID());
        level.removeBlock(laptopPos, false);
        ItemStack back = new ItemStack(ModItems.HACKING_LAPTOP.get());
        if (!player.getInventory().add(back)) {
            player.drop(back, false);
        }
    }

    /** Elke seconde: sta je nog bij de laptop, en leef je nog? */
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            check(player);
        }
    }

    /** Weggelopen of dood: het scherm gaat dicht (je voortgang blijft op de laptop). */
    public static void check(ServerPlayer player) {
        BlockPos laptop = VIEWING.get(player.getUUID());
        if (laptop == null) {
            return;
        }
        if (!player.isAlive() || !closeEnough(player, laptop)) {
            VIEWING.remove(player.getUUID());
            ModNetwork.sendTo(player, HackScreenPayload.close(laptop));
            player.displayClientMessage(Component.translatable("security.imttech.msg.hack_paused")
                    .withStyle(ChatFormatting.YELLOW), true);
        } else if (coreWithoutPower(player.serverLevel(), laptop)) {
            pauseWithoutPower(player, laptop); // hoofdstuk 162: de stroom van de kern viel weg
        }
    }

    /** Hoofdstuk 162: staat deze laptop op een kern zonder stroom? Dan ligt de hack stil. */
    private static boolean coreWithoutPower(ServerLevel level, BlockPos laptopPos) {
        if (level.getBlockEntity(laptopPos.below()) instanceof com.senne.imttech.computer.ComputerBlockEntity computer) {
            SecurityCoreBlockEntity core = computer.core(level); // hoofdstuk 172: de computer hangt aan zijn kern
            return core == null || !core.isOnline();
        }
        return level.getBlockEntity(laptopPos.below()) instanceof SecurityCoreBlockEntity core && !core.isOnline();
    }

    /** Hoofdstuk 162: de terminal dicht omdat de kern geen stroom meer heeft; je voortgang blijft op de laptop. */
    private static void pauseWithoutPower(ServerPlayer player, BlockPos laptopPos) {
        VIEWING.remove(player.getUUID());
        ModNetwork.sendTo(player, HackScreenPayload.close(laptopPos));
        player.displayClientMessage(Component.translatable("security.imttech.msg.hack_no_power")
                .withStyle(ChatFormatting.YELLOW), true);
    }

    /** De laptop is weg (afgebroken, of de kern is weg): wie hem open had, krijgt het scherm dicht. */
    public static void laptopGone(Level level, BlockPos pos) {
        if (level.getServer() == null) {
            return;
        }
        VIEWING.entrySet().removeIf(entry -> {
            if (!entry.getValue().equals(pos)) {
                return false;
            }
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                ModNetwork.sendTo(player, HackScreenPayload.close(pos));
            }
            return true;
        });
    }

    private static boolean closeEnough(ServerPlayer player, BlockPos laptop) {
        return player.position().distanceTo(Vec3.atCenterOf(laptop)) <= MAX_DISTANCE;
    }

    /** Heeft deze speler nu de terminal van een laptop open? (Voor de test.) */
    public static boolean isHacking(ServerPlayer player) {
        return VIEWING.containsKey(player.getUUID());
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        VIEWING.remove(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        VIEWING.clear();
    }
}
