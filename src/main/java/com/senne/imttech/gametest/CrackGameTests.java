package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.breach.Blast;
import com.senne.imttech.breach.CrackData;
import com.senne.imttech.breach.Cracks;
import com.senne.imttech.breach.ReinforcedMoves;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.furnace.ElectricFurnaceBlock;
import com.senne.imttech.furnace.ElectricFurnaceBlockEntity;
import com.senne.imttech.furnace.ElectricFurnaceMenu;
import com.senne.imttech.guns.CrushedGunpowderItem;
import com.senne.imttech.guns.ReloadingBenchBlockEntity;
import com.senne.imttech.plastic.CableMaterials;
import com.senne.imttech.plastic.PolymerizerBlock;
import com.senne.imttech.plastic.PolymerizerBlockEntity;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.repair.CrackMachineBlock;
import com.senne.imttech.repair.CrackMachineBlockEntity;
import com.senne.imttech.repair.FromBlockItem;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.station.ChargerBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor het herstellen van barsten (hoofdstuk 11 van het plan). Jouw wens: "elke blok met barsten
 * kun je of vervangen met een nieuwe blok of kun je met een pasta opvullen, de blok is altijd dan net
 * iets minder sterk".
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class CrackGameTests {
    private CrackGameTests() {}

    private static final String ARENA = "empty";

    /** Het blok waar de tests een Remote Frag tegen plakken. */
    private static final BlockPos BLOCK = new BlockPos(8, 3, 8);

    /** Plakt een Remote Frag tegen de oostkant van {@code pos} en laat hem meteen afgaan. */
    private static void blast(GameTestHelper helper, BlockPos pos) {
        RemoteFragGameTests.boom(helper, RemoteFragGameTests.stick(helper, pos, Direction.EAST));
    }

    /**
     * Laat de speler Repair Paste op de oostkant van {@code pos} smeren (heeft hij geen pasta in zijn hand,
     * dan krijgt hij er vier). Geeft terug of het lukte.
     */
    private static boolean paste(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        // Een testspeler komt binnen met "gratis bouwen" van creative (zie makeSurvivalOwner): uit, anders
        // gaat er nooit pasta op.
        player.getAbilities().instabuild = false;
        if (!player.getMainHandItem().is(ModItems.REPAIR_PASTE.get())) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.REPAIR_PASTE.get(), 4));
        }
        BlockPos abs = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(Direction.EAST, 0.5), Direction.EAST, abs, false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction();
    }

    private static float strength(GameTestHelper helper, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        return Blast.strength(helper.getLevel(), abs, helper.getLevel().getBlockState(abs));
    }

    /** Houdt de wereld nog iets bij over deze plek (ook als er nu een ander blok staat)? */
    private static boolean remembered(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        return CrackData.get(level).in(level.dimension()).containsKey(helper.absolutePos(pos).asLong());
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /**
     * Hoofdstuk 168: How it works zegt hoeveel frags een blok kost ({@link Blast#fragsToBreak}), en het spel doet precies
     * dat. Obsidiaan en verstevigde steen staan nog na één frag minder en zijn weg na zoveel frags op dezelfde plek; gewone
     * steen breekt met het aantal voor een gewoon blok. Geen vaste getallen: de test volgt de config.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void frag_count_matches_how_it_works(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(BLOCK);
        // Obsidiaan (sterk), dan steen met een Reinforcement Plate (verstevigd), dan gewone steen.
        for (int round = 0; round < 3; round++) {
            Block block = round == 0 ? Blocks.OBSIDIAN : Blocks.STONE;
            helper.setBlock(BLOCK, block);
            if (round == 1) {
                Cracks.reinforce(level, abs);
            }
            float strength = Blast.baseStrength(level, abs, level.getBlockState(abs));
            int frags = Blast.fragsToBreak(strength);
            check(frags < 20, "Een frag doet niets tegen " + block + " (" + strength + " breekpunten)");
            for (int frag = 1; frag < frags; frag++) {
                blast(helper, BLOCK);
                check(level.getBlockState(abs).is(block), block + " (ronde " + round + ") is al weg na " + frag + " van de "
                        + frags + " frags");
            }
            blast(helper, BLOCK);
            check(!level.getBlockState(abs).is(block), block + " (ronde " + round + ") staat nog na " + frags + " frags");
        }
        helper.succeed();
    }

    /**
     * Jouw keuze: barsten genezen niet meer vanzelf, ze blijven (ook na een herstart). Na één frag heeft
     * obsidiaan barsten, en die staan nog precies zo in de wereld als je hem opslaat en weer inlaadt.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void cracks_stay_and_are_saved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        blast(helper, BLOCK);
        float damage = Cracks.damage(level, helper.absolutePos(BLOCK));
        check(damage > 0, "Na één frag zou het obsidiaan barsten moeten hebben");
        CrackData.Crack saved = CrackData.afterReload(CrackData.get(level), level.dimension(), helper.absolutePos(BLOCK),
                level.registryAccess());
        check(saved != null && saved.damage() == damage && saved.block() == Blocks.OBSIDIAN && saved.patches() == 0,
                "Na opslaan en inladen zijn de barsten anders: " + saved);
        helper.succeed();
    }

    /**
     * Repair Paste: de barsten zijn weg, het blok is 15% zwakker (obsidiaan 20 -> 17 -> 14), en er gaat
     * één pasta op. Zwakker dan 40% wordt een blok nooit.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void paste_fills_cracks_but_weakens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 20), "crack-fixer");
        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        check(strength(helper, BLOCK) == 20, "Nieuw obsidiaan zou 20 breekpunten moeten kunnen hebben");
        for (int patches = 1; patches <= 2; patches++) {
            blast(helper, BLOCK);
            check(Cracks.damage(level, helper.absolutePos(BLOCK)) > 0, "Na de frag zou het obsidiaan barsten moeten hebben");
            check(paste(helper, player, BLOCK), "Plamuren lukte niet (keer " + patches + ")");
            check(Cracks.damage(level, helper.absolutePos(BLOCK)) == 0, "Na het plamuren zijn er nog barsten");
            check(Cracks.patches(level, helper.absolutePos(BLOCK)) == patches, "Het blok zou " + patches + " keer geplamuurd moeten zijn");
            float expected = 20 * (1 - 0.15f * patches);
            check(Math.abs(strength(helper, BLOCK) - expected) < 0.01f,
                    "Na " + patches + " keer plamuren zou obsidiaan " + expected + " moeten kunnen hebben, niet " + strength(helper, BLOCK));
            check(player.getMainHandItem().getCount() == 4 - patches, "Er zou " + patches + " pasta op moeten zijn");
            helper.assertBlockPresent(Blocks.OBSIDIAN, BLOCK);
        }
        check(Math.abs(Cracks.factor(3) - 0.55f) < 0.001f && Cracks.factor(4) == 0.40f && Cracks.factor(10) == 0.40f,
                "Plamuren zou per keer 15% moeten afnemen en nooit onder 40% komen");
        helper.succeed();
    }

    /** Laat de speler de Block Reinforcer op de oostkant van {@code pos} gebruiken (al dan niet sluipend). */
    private static boolean reinforce(GameTestHelper helper, ServerPlayer player, BlockPos pos, boolean sneak) {
        player.getAbilities().instabuild = false;
        if (!player.getMainHandItem().is(ModItems.BLOCK_REINFORCER.get())) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BLOCK_REINFORCER.get()));
        }
        player.setShiftKeyDown(sneak);
        BlockPos abs = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(Direction.EAST, 0.5), Direction.EAST, abs, false);
        boolean done = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction();
        player.setShiftKeyDown(false);
        return done;
    }

    /**
     * Hoofdstuk 44 (jouw wens: "block reinforcer zodat je base mooi is en ook sterk voor c4"): kwarts (zwak, 2
     * breekpunten) wordt met één Reinforcement Plate zo sterk als obsidiaan (20); een tweede keer doet niets; sluipen
     * verstevigt de hele muur van dat blok, tot de platen op zijn; een frag maakt er dan alleen barsten in; het blijft
     * bewaard na opslaan en laden; en een ander blok op die plek is de versteviging kwijt.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void reinforcer_makes_blocks_strong(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 20), "reinforcer");
        // Een muurtje van vijf kwartsblokken op een rij (zuidwaarts).
        for (int i = 0; i < 5; i++) {
            helper.setBlock(BLOCK.south(i), Blocks.QUARTZ_BLOCK);
        }
        check(strength(helper, BLOCK) == 2, "Nieuw kwarts zou zwak moeten zijn (2 breekpunten), niet " + strength(helper, BLOCK));
        player.getInventory().setItem(9, new ItemStack(ModItems.REINFORCEMENT_PLATE.get(), 3));
        check(reinforce(helper, player, BLOCK, false), "Verstevigen lukte niet");
        check(Cracks.isReinforced(level, helper.absolutePos(BLOCK)), "Het blok zou verstevigd moeten zijn");
        check(strength(helper, BLOCK) == 20, "Verstevigd kwarts zou 20 breekpunten moeten kunnen hebben, niet " + strength(helper, BLOCK));
        check(com.senne.imttech.breach.BlockReinforcerItem.countPlates(player) == 2, "Er zou één plaat op moeten zijn");
        check(!reinforce(helper, player, BLOCK, false), "Een tweede keer zou niets moeten doen (al verstevigd)");
        check(com.senne.imttech.breach.BlockReinforcerItem.countPlates(player) == 2, "Een tweede keer zou geen plaat mogen kosten");
        // Sluipen: de rest van de muur, maar er zijn nog maar twee platen.
        check(reinforce(helper, player, BLOCK.south(1), true), "De muur verstevigen lukte niet");
        check(com.senne.imttech.breach.BlockReinforcerItem.countPlates(player) == 0, "De muur zou de laatste twee platen moeten kosten");
        int reinforced = 0;
        for (int i = 0; i < 5; i++) {
            if (Cracks.isReinforced(level, helper.absolutePos(BLOCK.south(i)))) {
                reinforced++;
            }
        }
        check(reinforced == 3, "Met drie platen zouden drie blokken verstevigd moeten zijn, niet " + reinforced);
        check(!reinforce(helper, player, BLOCK.south(4), false), "Zonder platen zou verstevigen niet mogen");
        // Een frag op verstevigd kwarts: barsten, maar het blijft staan (gewoon kwarts vliegt eruit).
        blast(helper, BLOCK);
        helper.assertBlockPresent(Blocks.QUARTZ_BLOCK, BLOCK);
        check(Cracks.damage(level, helper.absolutePos(BLOCK)) > 0, "Na de frag zou het verstevigde kwarts barsten moeten hebben");
        check(Cracks.isReinforced(level, helper.absolutePos(BLOCK)), "Na de frag zou het nog verstevigd moeten zijn");
        // Bewaard na opslaan en laden.
        CrackData.Crack saved = CrackData.afterReload(CrackData.get(level), level.dimension(), helper.absolutePos(BLOCK), level.registryAccess());
        check(saved != null && saved.reinforced(), "Na opslaan en inladen is de versteviging weg: " + saved);
        // Een ander blok op die plek: de versteviging is weg.
        helper.setBlock(BLOCK.south(1), Blocks.STONE);
        check(!Cracks.isReinforced(level, helper.absolutePos(BLOCK.south(1))), "Een nieuw blok zou niet verstevigd moeten zijn");
        check(strength(helper, BLOCK.south(1)) == 6, "Nieuwe steen zou gewoon 6 breekpunten moeten kunnen hebben");
        helper.succeed();
    }

    // ================================================================ Hoofdstuk 159: de plaat blijft bij zijn blok

    private static boolean reinforcedAt(GameTestHelper helper, BlockPos pos) {
        return Cracks.isReinforced(helper.getLevel(), helper.absolutePos(pos));
    }

    /** Laat de speler het item in zijn hand op een kant van {@code against} zetten (via NeoForge, met het plaats-event). */
    private static boolean placeHeld(GameTestHelper helper, ServerPlayer player, BlockPos against, Direction face) {
        BlockPos abs = helper.absolutePos(against);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction();
    }

    /**
     * Hoofdstuk 159 (jouw wens: "Zorg dat reinforcemnt plates blijven op blokken die verplaatsen, denk maar een piston,
     * stickypiston, blokken die je voor een piston door gebruikt"): een kleefzuiger duwt een rij van drie blokken (verstevigd
     * kwarts met barsten, verstevigd hout, een gewone kei) en trekt het kwarts weer terug, zoals een piston door. De platen
     * en de barsten gaan mee, de kei blijft gewoon, waar het kwarts stond onthoudt de wereld niets meer, en de zuiger zelf
     * (verstevigd met een klik op zijn kop, en die kop is dan ook sterk) houdt zijn plaat als hij inschuift.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "cracks")
    public static void reinforcement_moves_with_a_piston_door(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 20), "piston-reinforcer");
        BlockPos piston = new BlockPos(3, 3, 8);
        helper.setBlock(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        helper.setBlock(piston.east(1), Blocks.QUARTZ_BLOCK);
        helper.setBlock(piston.east(2), Blocks.OAK_PLANKS);
        helper.setBlock(piston.east(3), Blocks.COBBLESTONE);
        Cracks.reinforce(level, helper.absolutePos(piston.east(1)));
        Cracks.reinforce(level, helper.absolutePos(piston.east(2)));
        dent(helper, piston.east(1));
        float damage = Cracks.damage(level, helper.absolutePos(piston.east(1)));
        check(damage > 0, "Het klapje gaf het verstevigde kwarts geen barsten");
        // Een oude plaat op de lege plek waar de kei zo meteen landt (van een blok dat er niet meer is): die mag de gewone
        // kei niet krijgen.
        CrackData.get(level).put(level, helper.absolutePos(piston.east(4)), new CrackData.Crack(0, Blocks.COBBLESTONE, 0, true));
        player.getInventory().setItem(9, new ItemStack(ModItems.REINFORCEMENT_PLATE.get(), 1));
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(piston.west(), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.PISTON_HEAD, piston.east(1));
                    helper.assertBlockPresent(Blocks.QUARTZ_BLOCK, piston.east(2));
                    helper.assertBlockPresent(Blocks.OAK_PLANKS, piston.east(3));
                    helper.assertBlockPresent(Blocks.COBBLESTONE, piston.east(4));
                })
                .thenExecute(() -> {
                    check(reinforcedAt(helper, piston.east(2)), "Het geduwde kwarts is zijn plaat kwijt");
                    check(Cracks.damage(level, helper.absolutePos(piston.east(2))) == damage,
                            "Het geduwde kwarts heeft andere barsten: " + Cracks.damage(level, helper.absolutePos(piston.east(2))));
                    check(reinforcedAt(helper, piston.east(3)), "Het geduwde hout is zijn plaat kwijt");
                    check(!reinforcedAt(helper, piston.east(4)), "De gewone kei is na het duwen verstevigd");
                    check(!remembered(helper, piston.east(1)), "Waar het kwarts stond (nu de kop), onthoudt de wereld nog iets");
                    // Een klik op de kop verstevigt de zuiger zelf; de kop is dan ook sterk.
                    check(reinforce(helper, player, piston.east(1), false), "Klikken op de kop van de zuiger verstevigde niets");
                    check(CrackData.get(level).at(level, helper.absolutePos(piston)) != null, "De zuiger zelf is niet verstevigd");
                    check(!remembered(helper, piston.east(1)), "De kop kreeg de plaat, niet de zuiger");
                    check(strength(helper, piston.east(1)) == 20,
                            "De kop van een verstevigde zuiger zou 20 breekpunten moeten kunnen hebben, niet " + strength(helper, piston.east(1)));
                    // Ook als de kop zelf barsten heeft (die staan op zijn eigen plek, zonder plaat).
                    dent(helper, piston.east(1));
                    check(Cracks.damage(level, helper.absolutePos(piston.east(1))) > 0, "Het klapje gaf de kop geen barsten");
                    check(strength(helper, piston.east(1)) == 20,
                            "Een kop met barsten van een verstevigde zuiger zou nog 20 breekpunten moeten kunnen hebben, niet "
                                    + strength(helper, piston.east(1)));
                    helper.setBlock(piston.west(), Blocks.AIR);
                })
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.STICKY_PISTON, piston);
                    helper.assertBlockPresent(Blocks.QUARTZ_BLOCK, piston.east(1));
                })
                .thenExecute(() -> {
                    check(reinforcedAt(helper, piston.east(1)), "Het teruggetrokken kwarts is zijn plaat kwijt");
                    check(Cracks.damage(level, helper.absolutePos(piston.east(1))) == damage, "Het teruggetrokken kwarts heeft andere barsten");
                    check(!remembered(helper, piston.east(2)), "Waar het kwarts stond, onthoudt de wereld nog iets");
                    check(reinforcedAt(helper, piston.east(3)), "Het hout (niet teruggetrokken) is zijn plaat kwijt");
                    check(Cracks.isReinforced(level, helper.absolutePos(piston)), "De zuiger is na het inschuiven zijn plaat kwijt");
                })
                .thenSucceed();
    }

    /**
     * Hoofdstuk 159: verstevigd zand dat valt, houdt zijn plaat waar het landt; verstevigd zand dat op een fakkel valt (en
     * daarom als item op de grond komt), wordt een verstevigd zand-item.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "cracks")
    public static void reinforced_sand_keeps_its_plate_when_it_falls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos sand = new BlockPos(8, 6, 8);
        BlockPos landing = new BlockPos(8, 2, 8);
        BlockPos onTorch = new BlockPos(12, 6, 8);
        BlockPos torch = new BlockPos(12, 2, 8);
        helper.setBlock(sand.below(), Blocks.STONE);
        helper.setBlock(onTorch.below(), Blocks.STONE);
        helper.setBlock(torch, Blocks.TORCH);
        helper.setBlock(sand, Blocks.SAND);
        helper.setBlock(onTorch, Blocks.SAND);
        Cracks.reinforce(level, helper.absolutePos(sand));
        Cracks.reinforce(level, helper.absolutePos(onTorch));
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(sand.below(), Blocks.AIR);
                    helper.setBlock(onTorch.below(), Blocks.AIR);
                })
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.SAND, landing);
                    check(!level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(torch)).inflate(1.5)).isEmpty(),
                            "Het zand boven de fakkel ligt nog niet op de grond");
                })
                .thenExecute(() -> {
                    check(reinforcedAt(helper, landing), "Het gevallen zand is zijn plaat kwijt");
                    check(!remembered(helper, sand), "Waar het zand eerst lag, onthoudt de wereld nog iets");
                    List<ItemStack> drops = pickUp(helper, torch);
                    check(drops.size() == 1 && drops.get(0).is(Items.SAND) && ReinforcedMoves.isReinforced(drops.get(0)),
                            "Het zand dat op de fakkel viel, zou een verstevigd zand-item moeten geven, niet " + drops);
                    helper.assertBlockPresent(Blocks.TORCH, torch);
                    // Valt een vallend blok door een End-portaal, dan tikt het origineel nog één keer verder en wordt het een
                    // tweede blok (een bekende truc van Minecraft). Alleen de kopie aan de overkant draagt de plaat.
                    BlockPos third = new BlockPos(4, 6, 12);
                    helper.setBlock(third, Blocks.SAND);
                    Cracks.reinforce(level, helper.absolutePos(third));
                    FallingBlockEntity falling = FallingBlockEntity.fall(level, helper.absolutePos(third), Blocks.SAND.defaultBlockState());
                    CrackData.Crack carried = ReinforcedMoves.carried(falling);
                    check(carried != null && carried.reinforced(), "Een vallend verstevigd zandblok draagt zijn plaat niet mee");
                    check(!remembered(helper, third), "Het zand valt, maar zijn oude plek onthoudt de plaat nog");
                    falling.forceTickAfterTeleportToDuplicate = true;
                    check(ReinforcedMoves.carried(falling) == null, "Het origineel van een zandblok dat door een End-portaal viel, draagt de plaat nog");
                    falling.discard();
                })
                .thenSucceed();
    }

    /**
     * Hoofdstuk 159: breekt een frag de kop van een verstevigde zuiger, dan breekt Minecraft de zuiger mee. Dan is zijn plaat
     * ook kapot: er valt een gewone zuiger uit, geen verstevigde en geen plaat. Hetzelfde bij een explosie van Minecraft
     * zelf (de zuigerkop staat in de lijst van wat er wegvliegt).
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void a_blast_through_a_piston_head_destroys_its_plate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos piston = new BlockPos(6, 3, 8);
        BlockPos head = piston.east();
        BlockPos abs = helper.absolutePos(head);
        for (int round = 0; round < 2; round++) {
            helper.setBlock(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST)
                    .setValue(PistonBaseBlock.EXTENDED, true));
            helper.setBlock(head, Blocks.PISTON_HEAD.defaultBlockState().setValue(PistonHeadBlock.FACING, Direction.EAST)
                    .setValue(PistonHeadBlock.TYPE, PistonType.STICKY));
            Cracks.reinforce(level, helper.absolutePos(piston));
            check(strength(helper, head) == 20, "De kop van een verstevigde zuiger zou 20 breekpunten moeten kunnen hebben");
            if (round == 0) {
                Blast.breach(level, Vec3.atCenterOf(abs).add(0.95, 0, 0), 40.0f, 3.0f, here -> here.equals(abs), null);
            } else {
                ReinforcedMoves.explosionBreaks(level, List.of(abs)); // wat ExplosionEvent.Detonate doet
                level.destroyBlock(abs, true); // en daarna de explosie zelf met de kop
            }
            String how = round == 0 ? "een frag" : "een explosie van Minecraft";
            helper.assertBlockNotPresent(Blocks.PISTON_HEAD, head);
            helper.assertBlockNotPresent(Blocks.STICKY_PISTON, piston);
            List<ItemStack> drops = pickUp(helper, piston);
            check(drops.stream().anyMatch(s -> s.is(Items.STICKY_PISTON)), "Na " + how + " viel de zuiger er niet uit: " + drops);
            check(drops.stream().noneMatch(s -> ReinforcedMoves.isReinforced(s) || s.is(ModItems.REINFORCEMENT_PLATE.get())),
                    "Na " + how + " door de kop gaf de zuiger zijn plaat terug: " + drops);
            check(!remembered(helper, piston), "Na " + how + " onthoudt de wereld de plaat van de zuiger nog");
        }
        helper.succeed();
    }

    /**
     * Hoofdstuk 159 (jouw wens: "als je een reinforce block hakt moet die ook reinforce blijven"): verstevigd kwarts weghakken
     * geeft één verstevigd kwarts-item; zet je dat neer, dan is het meteen verstevigd (en het item gaat op), gewoon kwarts
     * niet. Ook als het blok eerst valt en dan pas weg is (Level.destroyBlock, zoals een machine). Valt het blok niet zelf
     * eruit (glas zonder zijdezacht, steen geeft keien), dan krijg je de plaat terug; een dubbele plaat geeft één verstevigde
     * en één gewone. Een frag die het blok opblaast, neemt de plaat mee (mijn invulling).
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void mined_reinforced_blocks_stay_reinforced(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = miner(helper);
        helper.setBlock(BLOCK.below(), Blocks.STONE);

        helper.setBlock(BLOCK, Blocks.QUARTZ_BLOCK);
        Cracks.reinforce(level, helper.absolutePos(BLOCK));
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        List<ItemStack> drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && drops.get(0).is(Items.QUARTZ_BLOCK) && drops.get(0).getCount() == 1
                && ReinforcedMoves.isReinforced(drops.get(0)), "Verstevigd kwarts zou één verstevigd kwarts moeten geven, niet " + drops);
        check(!remembered(helper, BLOCK), "Het kwarts is weg, maar de wereld onthoudt de plaat nog");

        // Neerzetten: meteen verstevigd, en het item gaat op. Gewoon kwarts erbovenop: niet verstevigd.
        player.setItemInHand(InteractionHand.MAIN_HAND, drops.get(0));
        check(placeHeld(helper, player, BLOCK.below(), Direction.UP), "Het verstevigde kwarts neerzetten lukte niet");
        helper.assertBlockPresent(Blocks.QUARTZ_BLOCK, BLOCK);
        check(reinforcedAt(helper, BLOCK), "Het verstevigde kwarts is na het neerzetten niet verstevigd");
        check(strength(helper, BLOCK) == 20, "Het neergezette kwarts zou 20 breekpunten moeten kunnen hebben, niet " + strength(helper, BLOCK));
        check(player.getMainHandItem().isEmpty(), "Het verstevigde kwarts ging niet op: " + player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.QUARTZ_BLOCK));
        check(placeHeld(helper, player, BLOCK, Direction.UP), "Gewoon kwarts neerzetten lukte niet");
        check(!reinforcedAt(helper, BLOCK.above()), "Gewoon kwarts is na het neerzetten verstevigd");
        helper.setBlock(BLOCK.above(), Blocks.AIR);

        // Eerst vallen, dan weg (Level.destroyBlock): ook dan gaat de plaat mee, en maar één keer.
        level.destroyBlock(helper.absolutePos(BLOCK), true, player);
        drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && drops.get(0).is(Items.QUARTZ_BLOCK) && ReinforcedMoves.isReinforced(drops.get(0)),
                "Kapot via destroyBlock gaf " + drops);
        check(!remembered(helper, BLOCK), "Na destroyBlock onthoudt de wereld de plaat nog");

        // Glas zonder zijdezacht: niets valt eruit, behalve de plaat.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        helper.setBlock(BLOCK, Blocks.GLASS);
        Cracks.reinforce(level, helper.absolutePos(BLOCK));
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && drops.get(0).is(ModItems.REINFORCEMENT_PLATE.get()) && drops.get(0).getCount() == 1,
                "Verstevigd glas zou de plaat terug moeten geven, niet " + drops);

        // Steen geeft keien: gewone keien, en de plaat terug.
        helper.setBlock(BLOCK, Blocks.STONE);
        Cracks.reinforce(level, helper.absolutePos(BLOCK));
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        drops = pickUp(helper, BLOCK);
        check(drops.size() == 2 && drops.stream().anyMatch(s -> s.is(Items.COBBLESTONE) && !ReinforcedMoves.isReinforced(s))
                && drops.stream().anyMatch(s -> s.is(ModItems.REINFORCEMENT_PLATE.get())),
                "Verstevigde steen zou gewone keien en de plaat moeten geven, niet " + drops);

        // Een dubbele plaat: twee platen steen, maar er zat maar één Reinforcement Plate op.
        helper.setBlock(BLOCK, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
        Cracks.reinforce(level, helper.absolutePos(BLOCK));
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        drops = pickUp(helper, BLOCK);
        int withPlate = 0;
        int plain = 0;
        for (ItemStack stack : drops) {
            if (stack.is(Items.STONE_SLAB)) {
                if (ReinforcedMoves.isReinforced(stack)) {
                    withPlate += stack.getCount();
                } else {
                    plain += stack.getCount();
                }
            }
        }
        check(withPlate == 1 && plain == 1, "Een verstevigde dubbele plaat zou één verstevigde en één gewone moeten geven, niet " + drops);

        // Verkeerd gereedschap (steen met de hand): er valt niets uit, behalve de plaat.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.setBlock(BLOCK, Blocks.STONE);
        Cracks.reinforce(level, helper.absolutePos(BLOCK));
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && drops.get(0).is(ModItems.REINFORCEMENT_PLATE.get()),
                "Verstevigde steen met de hand weghakken zou de plaat terug moeten geven, niet " + drops);

        // Een verstevigde plaat steen op een verstevigde plaat steen: er past maar één plaat op een blok, de andere komt terug.
        helper.setBlock(BLOCK, Blocks.AIR);
        player.setItemInHand(InteractionHand.MAIN_HAND, ReinforcedMoves.withPlate(new ItemStack(Items.STONE_SLAB, 2)));
        check(placeHeld(helper, player, BLOCK.below(), Direction.UP), "De eerste verstevigde plaat neerzetten lukte niet");
        check(reinforcedAt(helper, BLOCK), "De eerste plaat steen is niet verstevigd");
        check(placeHeld(helper, player, BLOCK, Direction.UP), "De tweede verstevigde plaat erop zetten lukte niet");
        check(helper.getBlockState(BLOCK).getValue(SlabBlock.TYPE) == SlabType.DOUBLE, "De twee platen steen werden geen dubbele plaat");
        check(reinforcedAt(helper, BLOCK), "De dubbele plaat is niet verstevigd");
        drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && drops.get(0).is(ModItems.REINFORCEMENT_PLATE.get()) && drops.get(0).getCount() == 1,
                "De tweede plaat zou de Reinforcement Plate terug moeten geven, niet " + drops);

        // Een oude plaat (van een blok dat er niet meer is) gaat niet naar een gewoon blok dat je daar neerzet.
        helper.setBlock(BLOCK, Blocks.AIR);
        CrackData.get(level).put(level, helper.absolutePos(BLOCK), new CrackData.Crack(0, Blocks.QUARTZ_BLOCK, 0, true));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.QUARTZ_BLOCK));
        check(placeHeld(helper, player, BLOCK.below(), Direction.UP), "Gewoon kwarts neerzetten lukte niet");
        check(!reinforcedAt(helper, BLOCK), "Gewoon kwarts kreeg de oude plaat van een blok dat er niet meer was");

        // Opgeblazen: de plaat is mee kapot.
        helper.setBlock(BLOCK, Blocks.QUARTZ_BLOCK);
        Cracks.reinforce(level, helper.absolutePos(BLOCK));
        BlockPos abs = helper.absolutePos(BLOCK);
        Blast.breach(level, Vec3.atCenterOf(abs).add(0.95, 0, 0), 40.0f, 3.0f, here -> here.equals(abs), null);
        helper.assertBlockNotPresent(Blocks.QUARTZ_BLOCK, BLOCK);
        drops = pickUp(helper, BLOCK);
        check(drops.stream().anyMatch(s -> s.is(Items.QUARTZ_BLOCK)), "Het opgeblazen kwarts viel er niet uit: " + drops);
        check(drops.stream().noneMatch(s -> ReinforcedMoves.isReinforced(s) || s.is(ModItems.REINFORCEMENT_PLATE.get())),
                "Een opgeblazen verstevigd blok gaf zijn plaat terug: " + drops);
        helper.succeed();
    }

    /**
     * Hoofdstuk 159: een verstevigd blok neerzetten in de zone van een ander mag niet (zoals elk blok). Dan is er ook geen
     * plaat blijven hangen op die plek, en de vreemde houdt zijn verstevigde blok. De eigenaar zet het wel neer, verstevigd.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "cracks")
    public static void reinforced_block_in_a_zone_only_for_builders(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 20), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 20), "zone-outsider");
        owner.getAbilities().instabuild = false;
        outsider.getAbilities().instabuild = false;
        SecurityCoreBlockEntity core = ZoneGameTests.zoneCore(helper, owner);
        helper.setBlock(BLOCK.below(), Blocks.STONE);

        outsider.setItemInHand(InteractionHand.MAIN_HAND, ReinforcedMoves.withPlate(new ItemStack(Items.QUARTZ_BLOCK)));
        check(!placeHeld(helper, outsider, BLOCK.below(), Direction.UP), "Een vreemde kon een verstevigd blok in de zone zetten");
        helper.assertBlockNotPresent(Blocks.QUARTZ_BLOCK, BLOCK);
        check(!remembered(helper, BLOCK), "Het neerzetten werd teruggedraaid, maar de wereld onthoudt de plaat nog");
        check(outsider.getMainHandItem().getCount() == 1 && ReinforcedMoves.isReinforced(outsider.getMainHandItem()),
                "De vreemde is zijn verstevigde blok kwijt: " + outsider.getMainHandItem());

        // Een verstevigde plaat steen op een gewone plaat steen van de eigenaar: die wordt niet stiekem verstevigd.
        BlockPos slab = new BlockPos(6, 2, 8);
        helper.setBlock(slab, Blocks.STONE_SLAB);
        outsider.setItemInHand(InteractionHand.MAIN_HAND, ReinforcedMoves.withPlate(new ItemStack(Items.STONE_SLAB)));
        check(!placeHeld(helper, outsider, slab, Direction.UP), "Een vreemde kon een plaat steen op een plaat in de zone zetten");
        check(helper.getBlockState(slab).getValue(SlabBlock.TYPE) == SlabType.BOTTOM, "De plaat steen van de eigenaar werd dubbel");
        check(!reinforcedAt(helper, slab), "De plaat steen van de eigenaar werd verstevigd door een vreemde die er niets mocht");
        check(outsider.getMainHandItem().getCount() == 1 && ReinforcedMoves.isReinforced(outsider.getMainHandItem()),
                "De vreemde is zijn verstevigde plaat steen kwijt: " + outsider.getMainHandItem());

        // Een verstevigde deur (twee blokken hoog): teruggedraaid, en er valt geen plaat uit.
        BlockPos floor = new BlockPos(10, 2, 8);
        helper.setBlock(floor, Blocks.STONE);
        outsider.setItemInHand(InteractionHand.MAIN_HAND, ReinforcedMoves.withPlate(new ItemStack(Items.OAK_DOOR)));
        check(!placeHeld(helper, outsider, floor, Direction.UP), "Een vreemde kon een deur in de zone zetten");
        helper.assertBlockNotPresent(Blocks.OAK_DOOR, floor.above());
        check(!remembered(helper, floor.above()), "De deur werd teruggedraaid, maar de wereld onthoudt de plaat nog");
        List<ItemStack> loose = pickUp(helper, floor.above());
        check(loose.isEmpty(), "Na een teruggedraaide deur lag er iets op de grond: " + loose);
        check(outsider.getMainHandItem().getCount() == 1 && ReinforcedMoves.isReinforced(outsider.getMainHandItem()),
                "De vreemde is zijn verstevigde deur kwijt: " + outsider.getMainHandItem());

        owner.setItemInHand(InteractionHand.MAIN_HAND, ReinforcedMoves.withPlate(new ItemStack(Items.QUARTZ_BLOCK)));
        check(placeHeld(helper, owner, BLOCK.below(), Direction.UP), "De eigenaar kon in zijn zone geen verstevigd blok zetten");
        check(reinforcedAt(helper, BLOCK), "Het verstevigde blok van de eigenaar is niet verstevigd");
        ZoneGameTests.finish(helper, core);
    }

    /** Geen barsten: dan doet de pasta niets (en gaat er ook geen op). */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void paste_needs_cracks(GameTestHelper helper) {
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 20), "crack-fixer");
        helper.setBlock(BLOCK, Blocks.STONE);
        check(!paste(helper, player, BLOCK), "Plamuren lukte op een blok zonder barsten");
        check(player.getMainHandItem().getCount() == 4, "Er ging pasta op aan een blok zonder barsten");
        check(Cracks.patches(helper.getLevel(), helper.absolutePos(BLOCK)) == 0, "Een blok zonder barsten werd geplamuurd");
        helper.succeed();
    }

    /**
     * Vervangen: een nieuw blok is weer helemaal sterk. Wie het geplamuurde blok weghakt en er nieuw
     * obsidiaan zet, heeft weer 20; en ook als het blok op een andere manier verandert (hier met
     * setblock, net als een zuiger of een explosie), vergeet de wereld de barsten meteen.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void new_block_is_strong_again(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 20), "crack-fixer");
        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        blast(helper, BLOCK);
        check(paste(helper, player, BLOCK), "Plamuren lukte niet");
        check(strength(helper, BLOCK) < 20, "Na het plamuren zou het obsidiaan zwakker moeten zijn");

        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "De speler kon het obsidiaan niet weghakken");
        check(!remembered(helper, BLOCK), "Het blok is weg, maar de wereld onthoudt het plamuren nog");
        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        check(strength(helper, BLOCK) == 20, "Nieuw obsidiaan zou weer 20 moeten kunnen hebben, niet " + strength(helper, BLOCK));

        // Een ander blok ertussen (zoals een zuiger of explosie doet): de barsten zijn meteen vergeten.
        blast(helper, BLOCK);
        check(remembered(helper, BLOCK), "Na de frag zou de wereld de barsten moeten onthouden");
        helper.setBlock(BLOCK, Blocks.DIRT);
        check(!remembered(helper, BLOCK), "Er staat aarde, maar de wereld onthoudt de barsten van het obsidiaan nog");
        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        check(Cracks.damage(level, helper.absolutePos(BLOCK)) == 0, "Nieuw obsidiaan heeft de barsten van het oude");
        helper.succeed();
    }

    /**
     * Mijn invulling: in een beveiligde zone mag alleen wie er mag bouwen plamuren (anders maakt een
     * inbreker een muur met TNT en pasta steeds zwakker). Een vreemde lukt het niet, de eigenaar wel.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "cracks")
    public static void paste_in_a_zone_only_for_builders(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 20), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 20), "zone-outsider");
        SecurityCoreBlockEntity core = ZoneGameTests.zoneCore(helper, owner);
        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        blast(helper, BLOCK);
        float damage = Cracks.damage(level, helper.absolutePos(BLOCK));
        check(damage > 0, "Na de frag zou het obsidiaan barsten moeten hebben");

        check(!paste(helper, outsider, BLOCK), "Een vreemde kon in de zone plamuren");
        check(Cracks.damage(level, helper.absolutePos(BLOCK)) == damage, "De barsten van de vreemde zijn toch opgevuld");
        check(outsider.getMainHandItem().getCount() == 4, "De vreemde verloor pasta");

        check(paste(helper, owner, BLOCK), "De eigenaar kon in zijn eigen zone niet plamuren");
        check(Cracks.damage(level, helper.absolutePos(BLOCK)) == 0 && Cracks.patches(level, helper.absolutePos(BLOCK)) == 1,
                "Na het plamuren door de eigenaar zouden de barsten weg moeten zijn");
        ZoneGameTests.finish(helper, core);
    }

    // ================================================================ Stap 2: gebarsten blokken en de Crusher

    /** Een klein klapje van 3 breekpunten op alleen dit blok: barsten, maar het breekt niet (steen kan 6 hebben). */
    private static void dent(GameTestHelper helper, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        Blast.breach(helper.getLevel(), Vec3.atCenterOf(abs).add(0.95, 0, 0), 3.0f, 3.0f, here -> here.equals(abs), null);
    }

    /**
     * Een testspeler die echt in survival speelt (anders valt er niets uit wat hij breekt), met een
     * diamanten pikhouweel in zijn hand.
     */
    private static ServerPlayer miner(GameTestHelper helper) {
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 20), "crack-miner");
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        return player;
    }

    /** Wat er rond dit blok op de grond ligt (en ruimt het meteen op voor de volgende keer). */
    private static List<ItemStack> pickUp(GameTestHelper helper, BlockPos pos) {
        List<ItemStack> found = new ArrayList<>();
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(2))) {
            found.add(item.getItem().copy());
            item.discard();
        }
        return found;
    }

    private static boolean crackedOf(ItemStack stack, Block block) {
        return stack.is(ModItems.CRACKED_BLOCK.get()) && FromBlockItem.block(stack) == block;
    }

    /**
     * Jouw wens: "als je de blok vervangt hou je dus de gebarsten blok". Weghakken: stenen bakstenen met
     * barsten geven gebarsten stenen bakstenen, steen met barsten gebarsten steen (geen keien), en
     * geplamuurd obsidiaan (geen barsten meer, wel zwakker) gebarsten obsidiaan. Steen zonder barsten
     * geeft gewoon keien.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void cracked_blocks_drop_cracked(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        for (Block block : new Block[] {Blocks.STONE_BRICKS, Blocks.STONE}) {
            helper.setBlock(BLOCK, block);
            dent(helper, BLOCK);
            check(Cracks.damage(helper.getLevel(), helper.absolutePos(BLOCK)) > 0, "Het klapje gaf " + block + " geen barsten");
            check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
            List<ItemStack> drops = pickUp(helper, BLOCK);
            check(drops.size() == 1 && crackedOf(drops.get(0), block) && drops.get(0).getCount() == 1,
                    "Gebarsten " + block + " zou één gebarsten blok moeten geven, niet " + drops);
        }

        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        dent(helper, BLOCK);
        check(paste(helper, player, BLOCK), "Plamuren lukte niet");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        List<ItemStack> drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && crackedOf(drops.get(0), Blocks.OBSIDIAN), "Geplamuurd obsidiaan gaf " + drops);

        helper.setBlock(BLOCK, Blocks.STONE);
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && drops.get(0).is(Items.COBBLESTONE), "Steen zonder barsten gaf " + drops);
        helper.succeed();
    }

    /** Wat een frag kapotmaakt, valt eruit zoals altijd, ook als het blok al barsten had (mijn invulling). */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void blasted_blocks_drop_normally(GameTestHelper helper) {
        helper.setBlock(BLOCK, Blocks.STONE_BRICKS);
        dent(helper, BLOCK);
        blast(helper, BLOCK);
        helper.assertBlockNotPresent(Blocks.STONE_BRICKS, BLOCK);
        List<ItemStack> drops = pickUp(helper, BLOCK);
        check(drops.stream().anyMatch(stack -> stack.is(Items.STONE_BRICKS)),
                "De opgeblazen stenen bakstenen vielen er niet uit: " + drops);
        check(drops.stream().noneMatch(stack -> stack.is(ModItems.CRACKED_BLOCK.get())),
                "Een opgeblazen blok gaf een gebarsten blok: " + drops);
        helper.succeed();
    }

    /** Een Crusher of Compactor op deze plek, met (als {@code power}) een warmtegenerator vol stroom ernaast. */
    private static CrackMachineBlockEntity machine(GameTestHelper helper, Block block, BlockPos pos, boolean power) {
        helper.setBlock(pos, block);
        if (power) {
            helper.setBlock(pos.west(), ModBlocks.HEAT_GENERATOR.get());
            ((ChargerBlockEntity) helper.getBlockEntity(pos.west())).fill(5_000);
        }
        return (CrackMachineBlockEntity) helper.getBlockEntity(pos);
    }

    private static CrackMachineBlockEntity crusher(GameTestHelper helper, BlockPos pos, boolean power) {
        return machine(helper, ModBlocks.CRUSHER.get(), pos, power);
    }

    /**
     * Jouw wens: "deze kun je in een crushing block steken die er powder van maakt". Twee gebarsten
     * stenen bakstenen erin: na vijf seconden ligt er één poeder van stenen bakstenen in het vakje eruit
     * (en het tweede is bezig), hij draait, en er ging stroom op (4 per tick).
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void crusher_makes_powder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 2, 6);
        CrackMachineBlockEntity crusher = crusher(helper, pos, true);
        ChargerBlockEntity generator = (ChargerBlockEntity) helper.getBlockEntity(pos.west());
        int before = generator.energy();
        crusher.setItem(CrackMachineBlockEntity.SLOT_IN, FromBlockItem.of(ModItems.CRACKED_BLOCK.get(), Blocks.STONE_BRICKS, 2));
        helper.runAfterDelay(Math.round(ImtConfig.Repair.MACHINE_TICKS) + 5, () -> {
            ItemStack out = crusher.getItem(CrackMachineBlockEntity.SLOT_OUT);
            check(out.is(ModItems.BLOCK_POWDER.get()) && FromBlockItem.block(out) == Blocks.STONE_BRICKS && out.getCount() == 1,
                    "Na vijf seconden zou er één poeder van stenen bakstenen uit moeten komen, niet " + out);
            check(crusher.getItem(CrackMachineBlockEntity.SLOT_IN).getCount() == 1, "Er zou nog één gebarsten blok in moeten zitten");
            int used = before - generator.energy();
            check(used >= Math.round(ImtConfig.Repair.MACHINE_TICKS) * ImtConfig.Power.CRUSHER_COMPACTOR, "De Crusher gebruikte te weinig stroom: " + used);
            helper.assertBlockProperty(pos, CrackMachineBlock.WORKING, true);
            helper.succeed();
        });
    }

    /** Zonder stroom doet hij niets, en zegt hij waarom ("No power"). */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void crusher_needs_power(GameTestHelper helper) {
        CrackMachineBlockEntity crusher = crusher(helper, new BlockPos(6, 2, 6), false);
        crusher.setItem(CrackMachineBlockEntity.SLOT_IN, FromBlockItem.of(ModItems.CRACKED_BLOCK.get(), Blocks.OBSIDIAN, 1));
        helper.runAfterDelay(Math.round(ImtConfig.Repair.MACHINE_TICKS) + 10, () -> {
            check(crusher.getItem(CrackMachineBlockEntity.SLOT_OUT).isEmpty(), "Zonder stroom maakte de Crusher toch poeder");
            check(crusher.progress() == 0 && crusher.status() == CrackMachineBlockEntity.Status.NO_POWER,
                    "Zonder stroom zou hij moeten wachten met 'No power', niet " + crusher.status());
            helper.succeed();
        });
    }

    /**
     * Trechters (mijn invulling): een trechter erboven doet er gebarsten blokken in (gewone steen niet,
     * daar kan hij niets mee), een trechter eronder haalt het poeder eruit.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "cracks")
    public static void crusher_works_with_hoppers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 3, 6);
        crusher(helper, pos, true);
        helper.setBlock(pos.above(), Blocks.HOPPER);
        helper.setBlock(pos.below(), Blocks.HOPPER);
        HopperBlockEntity top = (HopperBlockEntity) helper.getBlockEntity(pos.above());
        HopperBlockEntity bottom = (HopperBlockEntity) helper.getBlockEntity(pos.below());
        top.setItem(0, new ItemStack(Blocks.STONE));
        top.setItem(1, FromBlockItem.of(ModItems.CRACKED_BLOCK.get(), Blocks.DEEPSLATE_BRICKS, 1));
        helper.succeedWhen(() -> {
            ItemStack powder = bottom.getItem(0);
            check(powder.is(ModItems.BLOCK_POWDER.get()) && FromBlockItem.block(powder) == Blocks.DEEPSLATE_BRICKS,
                    "Het poeder kwam (nog) niet in de onderste trechter: " + powder);
            check(top.getItem(0).is(Blocks.STONE.asItem()), "Gewone steen ging toch de Crusher in");
        });
    }

    /**
     * Hoofdstuk 76 (jouw wens: "van 1 gunpowder krijg je 10 ... met 1 gunpowder 10 9mm bullets"): twee buskruit in de
     * Crusher; na vijf seconden liggen er 10 Crushed Gunpowder (het getal uit de config) in het vakje eruit en zit er nog
     * één buskruit in. Met dat poeder, en genoeg hulzen en kogelpunten, pers je op de Reloading Bench precies zoveel
     * patronen. Crushed Gunpowder zelf neemt de Crusher niet nog eens aan, en de Compactor neemt geen buskruit.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void crusher_crushes_gunpowder(GameTestHelper helper) {
        CrackMachineBlockEntity crusher = crusher(helper, new BlockPos(6, 2, 6), true);
        CrackMachineBlockEntity compactor = machine(helper, ModBlocks.COMPACTOR.get(), new BlockPos(10, 2, 6), false);
        int per = CrushedGunpowderItem.perGunpowder();
        check(!crusher.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, new ItemStack(ModItems.CRUSHED_GUNPOWDER.get())),
                "De Crusher neemt Crushed Gunpowder aan (dan maalde hij het eindeloos fijner)");
        check(!compactor.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, new ItemStack(Items.GUNPOWDER)), "De Compactor neemt buskruit aan");
        crusher.setItem(CrackMachineBlockEntity.SLOT_IN, new ItemStack(Items.GUNPOWDER, 2));
        helper.runAfterDelay(Math.round(ImtConfig.Repair.MACHINE_TICKS) + 5, () -> {
            ItemStack out = crusher.getItem(CrackMachineBlockEntity.SLOT_OUT);
            check(out.is(ModItems.CRUSHED_GUNPOWDER.get()) && out.getCount() == per,
                    "Na vijf seconden zouden er " + per + " Crushed Gunpowder uit moeten komen, niet " + out);
            check(crusher.getItem(CrackMachineBlockEntity.SLOT_IN).getCount() == 1, "Er zou nog één buskruit in moeten zitten");
            SimpleContainer bench = new SimpleContainer(ReloadingBenchBlockEntity.SIZE);
            bench.setItem(ReloadingBenchBlockEntity.SLOT_CASING, new ItemStack(ModItems.CASING_9MM.get(), 64));
            bench.setItem(ReloadingBenchBlockEntity.SLOT_BULLET, new ItemStack(ModItems.BULLET_9MM.get(), 64));
            bench.setItem(ReloadingBenchBlockEntity.SLOT_POWDER, out.copy());
            check(ReloadingBenchBlockEntity.pressable(bench) == per,
                    "Met het poeder van één buskruit pers je " + ReloadingBenchBlockEntity.pressable(bench) + " patronen, niet " + per);
            helper.succeed();
        });
    }

    // ================================================================ Stap 3: de Compactor

    /**
     * Jouw wens: "die kun je compacten tot een volledig nieuwe sterke blok". Obsidiaanpoeder in de
     * Compactor: na vijf seconden een gewoon blok obsidiaan (er is niets bijzonders meer aan). Een
     * gebarsten blok neemt hij niet aan (dat moet eerst door de Crusher), en de Crusher geen poeder.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void compactor_presses_a_new_block(GameTestHelper helper) {
        CrackMachineBlockEntity compactor = machine(helper, ModBlocks.COMPACTOR.get(), new BlockPos(6, 2, 6), true);
        CrackMachineBlockEntity crusher = crusher(helper, new BlockPos(10, 2, 6), false);
        ItemStack powder = FromBlockItem.of(ModItems.BLOCK_POWDER.get(), Blocks.OBSIDIAN, 1);
        ItemStack cracked = FromBlockItem.of(ModItems.CRACKED_BLOCK.get(), Blocks.OBSIDIAN, 1);
        check(!compactor.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, cracked)
                && compactor.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, powder), "De Compactor zou alleen poeder moeten aannemen");
        check(!crusher.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, powder)
                && crusher.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, cracked), "De Crusher zou gebarsten blokken moeten aannemen, geen poeder");
        compactor.setItem(CrackMachineBlockEntity.SLOT_IN, powder);
        helper.runAfterDelay(Math.round(ImtConfig.Repair.MACHINE_TICKS) + 5, () -> {
            ItemStack out = compactor.getItem(CrackMachineBlockEntity.SLOT_OUT);
            check(ItemStack.isSameItemSameComponents(out, new ItemStack(Blocks.OBSIDIAN)) && out.getCount() == 1,
                    "Na vijf seconden zou er een gewoon blok obsidiaan uit moeten komen, niet " + out);
            check(compactor.getItem(CrackMachineBlockEntity.SLOT_IN).isEmpty(), "Het poeder zou op moeten zijn");
            helper.succeed();
        });
    }

    /**
     * De hele weg rond: obsidiaan met barsten, twee keer geplamuurd (nog 70% sterk), weghakken, door de
     * Crusher, door de Compactor, en het nieuwe blok terugzetten: weer helemaal sterk (20), zonder barsten.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "cracks")
    public static void repair_loop_gives_a_strong_block(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = miner(helper);
        CrackMachineBlockEntity crusher = crusher(helper, new BlockPos(3, 2, 3), true);
        CrackMachineBlockEntity compactor = machine(helper, ModBlocks.COMPACTOR.get(), new BlockPos(3, 2, 12), true);
        helper.setBlock(BLOCK.below(), Blocks.STONE);
        helper.setBlock(BLOCK, Blocks.OBSIDIAN);
        for (int i = 0; i < 2; i++) {
            dent(helper, BLOCK);
            check(paste(helper, player, BLOCK), "Plamuren lukte niet");
        }
        check(Math.abs(strength(helper, BLOCK) - 14) < 0.01f, "Twee keer geplamuurd obsidiaan zou 14 moeten kunnen hebben");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        check(ZoneGameTests.breakBlock(helper, player, BLOCK), "Hakken lukte niet");
        List<ItemStack> drops = pickUp(helper, BLOCK);
        check(drops.size() == 1 && crackedOf(drops.get(0), Blocks.OBSIDIAN), "Weghakken gaf geen gebarsten obsidiaan: " + drops);
        crusher.setItem(CrackMachineBlockEntity.SLOT_IN, drops.get(0));
        helper.startSequence()
                .thenWaitUntil(() -> check(!crusher.getItem(CrackMachineBlockEntity.SLOT_OUT).isEmpty(), "De Crusher is nog bezig"))
                .thenExecute(() -> compactor.setItem(CrackMachineBlockEntity.SLOT_IN,
                        crusher.removeItem(CrackMachineBlockEntity.SLOT_OUT, 64)))
                .thenWaitUntil(() -> check(!compactor.getItem(CrackMachineBlockEntity.SLOT_OUT).isEmpty(), "De Compactor is nog bezig"))
                .thenExecute(() -> {
                    ItemStack block = compactor.removeItem(CrackMachineBlockEntity.SLOT_OUT, 64);
                    check(block.is(Items.OBSIDIAN) && block.getCount() == 1, "Uit de Compactor kwam " + block);
                    player.setItemInHand(InteractionHand.MAIN_HAND, block);
                    BlockPos below = helper.absolutePos(BLOCK.below());
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).relative(Direction.UP, 0.5), Direction.UP, below, false);
                    check(player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                            "Het nieuwe obsidiaan neerzetten lukte niet");
                    helper.assertBlockPresent(Blocks.OBSIDIAN, BLOCK);
                    check(strength(helper, BLOCK) == 20 && Cracks.damage(level, helper.absolutePos(BLOCK)) == 0,
                            "Het nieuwe obsidiaan zou weer helemaal sterk moeten zijn, niet " + strength(helper, BLOCK));
                })
                .thenSucceed();
    }

    // ================================================================ Hoofdstuk 85: koperdraad, polymeer en plastic

    /**
     * Hoofdstuk 85 (jouw wens: "copper wire ... dit krijg je door copper te crushen in een crusher"): twee koperstaven in de
     * Crusher; na vijf seconden liggen er 3 Copper Wire (het getal uit de config) in het vakje eruit en zit er nog één
     * koperstaaf in. De Compactor neemt geen koper, en koperdraad hoort bij de tag c:wires/copper (zo telt ook de koperdraad
     * van een andere mod in de recepten van de kabels).
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void crusher_grinds_copper_into_wire(GameTestHelper helper) {
        CrackMachineBlockEntity crusher = crusher(helper, new BlockPos(6, 2, 6), true);
        CrackMachineBlockEntity compactor = machine(helper, ModBlocks.COMPACTOR.get(), new BlockPos(10, 2, 6), false);
        int per = CableMaterials.wirePerIngot();
        check(!compactor.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, new ItemStack(Items.COPPER_INGOT)), "De Compactor neemt koper aan");
        check(!crusher.canPlaceItem(CrackMachineBlockEntity.SLOT_IN, new ItemStack(ModItems.COPPER_WIRE.get())),
                "De Crusher neemt koperdraad aan");
        check(new ItemStack(ModItems.COPPER_WIRE.get()).is(net.minecraft.tags.ItemTags.create(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "wires/copper"))),
                "Copper Wire staat niet in de tag c:wires/copper");
        crusher.setItem(CrackMachineBlockEntity.SLOT_IN, new ItemStack(Items.COPPER_INGOT, 2));
        helper.runAfterDelay(Math.round(ImtConfig.Repair.MACHINE_TICKS) + 5, () -> {
            ItemStack out = crusher.getItem(CrackMachineBlockEntity.SLOT_OUT);
            check(out.is(ModItems.COPPER_WIRE.get()) && out.getCount() == per,
                    "Na vijf seconden zouden er " + per + " Copper Wire uit moeten komen, niet " + out);
            check(crusher.getItem(CrackMachineBlockEntity.SLOT_IN).getCount() == 1, "Er zou nog één koperstaaf in moeten zitten");
            helper.succeed();
        });
    }

    /** Een Polymerizer op deze plek, met (als {@code power}) een warmtegenerator vol stroom ernaast. */
    private static PolymerizerBlockEntity polymerizer(GameTestHelper helper, BlockPos pos, boolean power) {
        helper.setBlock(pos, ModBlocks.POLYMERIZER.get());
        if (power) {
            helper.setBlock(pos.west(), ModBlocks.HEAT_GENERATOR.get());
            ((ChargerBlockEntity) helper.getBlockEntity(pos.west())).fill(5_000);
        }
        return (PolymerizerBlockEntity) helper.getBlockEntity(pos);
    }

    /**
     * Hoofdstuk 85 (jouw wens: "polymers krijg je van coal met water in een nieuwe machine zoals een crusher"): een emmer
     * water in het emmervakje gaat in de tank (de lege emmer blijft liggen), en met twee kool erin liggen er na vijf seconden
     * 2 Polymer in het vakje eruit. Er ging één kool en 250 mB water uit, hij draait, en hij gebruikte stroom. Houtskool telt
     * ook als kool.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void polymerizer_makes_polymer_from_coal_and_water(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 2, 6);
        PolymerizerBlockEntity machine = polymerizer(helper, pos, true);
        ChargerBlockEntity generator = (ChargerBlockEntity) helper.getBlockEntity(pos.west());
        int before = generator.energy();
        check(machine.canPlaceItem(PolymerizerBlockEntity.SLOT_COAL, new ItemStack(Items.CHARCOAL)), "Houtskool mag er niet in");
        check(!machine.canPlaceItem(PolymerizerBlockEntity.SLOT_COAL, new ItemStack(Items.STONE)), "Steen mag in het koolvakje");
        check(!machine.canPlaceItem(PolymerizerBlockEntity.SLOT_BUCKET, new ItemStack(Items.LAVA_BUCKET)), "Lava mag in het emmervakje");
        machine.setItem(PolymerizerBlockEntity.SLOT_BUCKET, new ItemStack(Items.WATER_BUCKET));
        machine.setItem(PolymerizerBlockEntity.SLOT_COAL, new ItemStack(Items.COAL, 2));
        helper.runAfterDelay(CableMaterials.ticks() + 5, () -> {
            ItemStack out = machine.getItem(PolymerizerBlockEntity.SLOT_OUT);
            check(out.is(ModItems.POLYMER.get()) && out.getCount() == CableMaterials.polymerPerCoal(),
                    "Na vijf seconden zou er " + CableMaterials.polymerPerCoal() + " polymeer uit moeten komen, niet " + out);
            check(machine.getItem(PolymerizerBlockEntity.SLOT_COAL).getCount() == 1, "Er zou nog één kool in moeten zitten");
            check(machine.getItem(PolymerizerBlockEntity.SLOT_BUCKET).is(Items.BUCKET), "De lege emmer ligt niet in het emmervakje");
            check(machine.waterAmount() == CableMaterials.BUCKET - CableMaterials.waterPerCoal(),
                    "Er zou " + (CableMaterials.BUCKET - CableMaterials.waterPerCoal()) + " mB water over moeten zijn, niet "
                            + machine.waterAmount());
            int used = before - generator.energy();
            check(used >= CableMaterials.ticks() * ImtConfig.Power.POLYMERIZER, "De Polymerizer gebruikte te weinig stroom: " + used);
            helper.assertBlockProperty(pos, PolymerizerBlock.WORKING, true);
            helper.succeed();
        });
    }

    /**
     * Zonder water wacht hij ("No water"), en zonder stroom ook ("No power"). Rechtsklik met een emmer water vult de tank
     * (je houdt een lege emmer over), tot hij vol is: dan blijft je emmer vol. Een buis van een andere mod pompt water in
     * zijn tank (de vloeistof-capability), maar geen lava, en eruit halen kan niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void polymerizer_needs_water_and_power(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PolymerizerBlockEntity dry = polymerizer(helper, new BlockPos(6, 2, 6), true);
        dry.setItem(PolymerizerBlockEntity.SLOT_COAL, new ItemStack(Items.COAL));
        BlockPos darkPos = new BlockPos(10, 2, 6);
        PolymerizerBlockEntity dark = polymerizer(helper, darkPos, false);
        dark.setItem(PolymerizerBlockEntity.SLOT_COAL, new ItemStack(Items.COAL));
        dark.setWater(CableMaterials.BUCKET);

        // Rechtsklik met een emmer water, tot de tank vol is.
        BlockPos fillPos = new BlockPos(14, 2, 6);
        PolymerizerBlockEntity fill = polymerizer(helper, fillPos, false);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        int buckets = CableMaterials.tank() / CableMaterials.BUCKET;
        BlockPos fillAbs = helper.absolutePos(fillPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(fillAbs), Direction.UP, fillAbs, false);
        for (int i = 0; i <= buckets; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            level.getBlockState(fillAbs).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
            boolean full = i == buckets;
            check(player.getMainHandItem().is(full ? Items.WATER_BUCKET : Items.BUCKET),
                    full ? "Een volle tank nam toch nog een emmer" : "Na een emmer water hield je geen lege emmer over");
        }
        check(fill.waterAmount() == buckets * CableMaterials.BUCKET, "De tank zou vol moeten zijn, niet " + fill.waterAmount());

        // Een buis (de vloeistof-capability): water erin, lava niet, en eruit niets.
        BlockPos pipePos = new BlockPos(18, 2, 6);
        PolymerizerBlockEntity piped = polymerizer(helper, pipePos, false);
        var tank = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(pipePos), Direction.UP);
        check(tank != null, "De Polymerizer heeft geen vloeistof-capability");
        var action = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        check(tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 500), action) == 0,
                "De tank nam lava aan");
        check(tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 500), action) == 500
                && piped.waterAmount() == 500, "Een buis kon geen 500 mB water in de tank pompen");
        check(tank.drain(500, action).isEmpty() && piped.waterAmount() == 500, "Een buis haalde water uit de tank");

        helper.runAfterDelay(CableMaterials.ticks() + 10, () -> {
            check(dry.getItem(PolymerizerBlockEntity.SLOT_OUT).isEmpty() && dry.status() == PolymerizerBlockEntity.Status.NO_WATER,
                    "Zonder water zou hij moeten wachten met 'No water', niet " + dry.status());
            check(dark.getItem(PolymerizerBlockEntity.SLOT_OUT).isEmpty() && dark.status() == PolymerizerBlockEntity.Status.NO_POWER,
                    "Zonder stroom zou hij moeten wachten met 'No power', niet " + dark.status());
            helper.succeed();
        });
    }

    /**
     * De recepten van hoofdstuk 85 (jouw wens): koperdraad + plastic = 8 stroomkabels; koperdraad + stroomkabel + plastic = 4
     * netwerkkabels; stroomkabel + netwerkkabel + plastic = 2 PoE-kabels; polymeer in een oven = plastic. De oude recepten
     * (koper + redstone, koper + kwarts, groene kleurstof, slijm + kool voor polymeer) bestaan niet meer.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "cracks")
    public static void cable_recipes_use_copper_wire_and_plastic(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack wire = new ItemStack(ModItems.COPPER_WIRE.get());
        ItemStack plastic = new ItemStack(ModItems.PLASTIC.get());
        ItemStack power = new ItemStack(ModItems.CABLE.get());
        ItemStack network = new ItemStack(ModItems.NETWORK_CABLE.get());
        checkCraft(level, List.of(wire, plastic), new ItemStack(ModItems.CABLE.get(), 8));
        checkCraft(level, List.of(wire, power, plastic), new ItemStack(ModItems.NETWORK_CABLE.get(), 4));
        checkCraft(level, List.of(power, network, plastic), new ItemStack(ModItems.POE_CABLE.get(), 2));
        checkCraft(level, List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.REDSTONE), new ItemStack(Items.COPPER_INGOT)),
                ItemStack.EMPTY);
        checkCraft(level, List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.QUARTZ), new ItemStack(Items.COPPER_INGOT)),
                ItemStack.EMPTY);
        checkCraft(level, List.of(power, network, new ItemStack(Items.LIME_DYE)), ItemStack.EMPTY);
        checkCraft(level, List.of(new ItemStack(Items.SLIME_BALL), new ItemStack(Items.SLIME_BALL), new ItemStack(Items.COAL)),
                ItemStack.EMPTY);
        var smelt = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(ModItems.POLYMER.get())), level);
        check(smelt.isPresent() && smelt.get().value().getResultItem(level.registryAccess()).is(ModItems.PLASTIC.get()),
                "Polymeer smelt in een oven niet tot plastic");
        helper.succeed();
    }

    // ================================================================ Hoofdstuk 87: de Electric Furnace

    /** Een Electric Furnace op deze plek, met (als {@code power}) een warmtegenerator vol stroom ernaast. */
    private static ElectricFurnaceBlockEntity electricFurnace(GameTestHelper helper, BlockPos pos, boolean power) {
        helper.setBlock(pos, ModBlocks.ELECTRIC_FURNACE.get());
        if (power) {
            helper.setBlock(pos.west(), ModBlocks.HEAT_GENERATOR.get());
            ((ChargerBlockEntity) helper.getBlockEntity(pos.west())).fill(5_000);
        }
        return (ElectricFurnaceBlockEntity) helper.getBlockEntity(pos);
    }

    /**
     * Hoofdstuk 87 (jouw wens: "een electrische furnace zodat je net zoals een crusher dingen kunt smelten op power"): twee
     * ruw goud in een Electric Furnace tegen een generator; na de helft van de tijd van een oven (5 seconden) ligt er een
     * goudstaaf in het vakje eruit, zit er nog één ruw goud in, gloeit hij (en geeft hij licht) en gebruikte hij stroom. Hij
     * neemt alleen aan wat in een oven smelt (ook polymeer, voor plastic). Haal je de goudstaaf eruit met shift-klik, dan
     * komt de ervaring vrij (ruw goud: precies 1).
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void electric_furnace_smelts_on_power(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 2, 6);
        ElectricFurnaceBlockEntity furnace = electricFurnace(helper, pos, true);
        ChargerBlockEntity generator = (ChargerBlockEntity) helper.getBlockEntity(pos.west());
        int before = generator.energy();
        int ticks = ElectricFurnaceBlockEntity.ticksFor(200);
        check(ticks == Math.round(200 / ImtConfig.Materials.ELECTRIC_FURNACE_SPEED),
                "Een erts zou " + Math.round(200 / ImtConfig.Materials.ELECTRIC_FURNACE_SPEED) + " ticks moeten duren, niet " + ticks);
        check(furnace.canPlaceItem(ElectricFurnaceBlockEntity.SLOT_IN, new ItemStack(Items.RAW_GOLD)), "Ruw goud mag er niet in");
        check(furnace.canPlaceItem(ElectricFurnaceBlockEntity.SLOT_IN, new ItemStack(ModItems.POLYMER.get())), "Polymeer mag er niet in");
        check(!furnace.canPlaceItem(ElectricFurnaceBlockEntity.SLOT_IN, new ItemStack(Items.DIRT)), "Aarde (smelt niet) mag erin");
        check(!furnace.canPlaceItem(ElectricFurnaceBlockEntity.SLOT_OUT, new ItemStack(Items.RAW_GOLD)), "Iets mag in het vakje eruit");
        furnace.setItem(ElectricFurnaceBlockEntity.SLOT_IN, new ItemStack(Items.RAW_GOLD, 2));
        helper.runAfterDelay(ticks + 5, () -> {
            ItemStack out = furnace.getItem(ElectricFurnaceBlockEntity.SLOT_OUT);
            check(out.is(Items.GOLD_INGOT) && out.getCount() == 1, "Na " + ticks + " ticks zou er één goudstaaf uit moeten komen, niet " + out);
            check(furnace.getItem(ElectricFurnaceBlockEntity.SLOT_IN).getCount() == 1, "Er zou nog één ruw goud in moeten zitten");
            int used = before - generator.energy();
            check(used >= ticks * ImtConfig.Power.ELECTRIC_FURNACE, "De Electric Furnace gebruikte te weinig stroom: " + used);
            helper.assertBlockProperty(pos, ElectricFurnaceBlock.WORKING, true);
            check(helper.getBlockState(pos).getLightEmission() == ElectricFurnaceBlock.LIGHT, "Een werkende Electric Furnace geeft geen licht");
            check(Math.abs(furnace.experience() - 1.0f) < 0.001f, "Hij zou 1 ervaring moeten bewaren, niet " + furnace.experience());

            // Shift-klik op de goudstaaf in zijn scherm: hij gaat naar je inventaris en de ervaring komt vrij.
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            ElectricFurnaceMenu menu = new ElectricFurnaceMenu(0, player.getInventory(), furnace,
                    new net.minecraft.world.inventory.SimpleContainerData(ElectricFurnaceBlockEntity.DATA_COUNT));
            menu.quickMoveStack(player, ElectricFurnaceBlockEntity.SLOT_OUT);
            check(player.getInventory().countItem(Items.GOLD_INGOT) == 1, "De goudstaaf ging niet naar je inventaris");
            check(furnace.experience() == 0, "De ervaring bleef in de oven na het eruit halen");
            int orbs = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,
                    player.getBoundingBox().inflate(2)).stream().mapToInt(net.minecraft.world.entity.ExperienceOrb::getValue).sum();
            check(orbs == 1, "Bij het eruit halen zou er 1 ervaring vrij moeten komen, niet " + orbs);
            helper.succeed();
        });
    }

    /**
     * Zonder stroom wacht hij ("No power"), en met een vol vakje eruit ook ("Output full"). Trechters (de item-capability):
     * van boven gaat wat smelt erin, aarde niet; van onder komt het resultaat eruit, van boven niet. Breek je hem af, dan
     * vallen zijn spullen eruit en komt zijn opgespaarde ervaring vrij.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "cracks")
    public static void electric_furnace_waits_and_takes_hoppers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos darkPos = new BlockPos(6, 2, 6);
        ElectricFurnaceBlockEntity dark = electricFurnace(helper, darkPos, false);
        dark.setItem(ElectricFurnaceBlockEntity.SLOT_IN, new ItemStack(Items.RAW_IRON));
        ElectricFurnaceBlockEntity full = electricFurnace(helper, new BlockPos(10, 2, 6), true);
        full.setItem(ElectricFurnaceBlockEntity.SLOT_OUT, new ItemStack(Items.GOLD_INGOT, 64));
        full.setItem(ElectricFurnaceBlockEntity.SLOT_IN, new ItemStack(Items.RAW_GOLD));

        // Een trechter of buis: de item-capability.
        BlockPos pipePos = new BlockPos(14, 2, 6);
        ElectricFurnaceBlockEntity piped = electricFurnace(helper, pipePos, false);
        piped.setItem(ElectricFurnaceBlockEntity.SLOT_OUT, new ItemStack(Items.IRON_INGOT, 5));
        var capability = net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK;
        var top = level.getCapability(capability, helper.absolutePos(pipePos), Direction.UP);
        var side = level.getCapability(capability, helper.absolutePos(pipePos), Direction.NORTH);
        var bottom = level.getCapability(capability, helper.absolutePos(pipePos), Direction.DOWN);
        check(top != null && side != null && bottom != null, "De Electric Furnace heeft geen item-capability");
        check(top.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "Een trechter kon aarde erin doen");
        check(top.insertItem(0, new ItemStack(Items.RAW_IRON, 3), false).isEmpty()
                && piped.getItem(ElectricFurnaceBlockEntity.SLOT_IN).getCount() == 3, "Een trechter kon er van boven geen ruw ijzer in doen");
        check(side.insertItem(0, new ItemStack(Items.RAW_IRON, 2), false).isEmpty()
                && piped.getItem(ElectricFurnaceBlockEntity.SLOT_IN).getCount() == 5, "Een trechter kon er opzij geen ruw ijzer in doen");
        check(top.extractItem(0, 64, false).isEmpty(), "Een trechter haalde er van boven iets uit");
        ItemStack taken = bottom.extractItem(0, 64, false);
        check(taken.is(Items.IRON_INGOT) && taken.getCount() == 5, "Een trechter kon er van onder de ijzerstaven niet uithalen: " + taken);

        // Afbreken: de spullen vallen eruit en de ervaring komt vrij.
        BlockPos breakPos = new BlockPos(18, 2, 6);
        ElectricFurnaceBlockEntity broken = electricFurnace(helper, breakPos, false);
        broken.setItem(ElectricFurnaceBlockEntity.SLOT_IN, new ItemStack(Items.RAW_COPPER, 4));
        broken.setExperience(3.0f);
        BlockPos breakAbs = helper.absolutePos(breakPos);
        level.destroyBlock(breakAbs, true);
        AABB around = new AABB(breakAbs).inflate(2);
        check(level.getEntitiesOfClass(ItemEntity.class, around).stream()
                        .anyMatch(item -> item.getItem().is(Items.RAW_COPPER) && item.getItem().getCount() == 4),
                "Het ruwe koper viel er niet uit bij het afbreken");
        int orbs = level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, around).stream()
                .mapToInt(net.minecraft.world.entity.ExperienceOrb::getValue).sum();
        check(orbs == 3, "Bij het afbreken zou er 3 ervaring vrij moeten komen, niet " + orbs);

        helper.runAfterDelay(ElectricFurnaceBlockEntity.ticksFor(200) + 10, () -> {
            check(dark.getItem(ElectricFurnaceBlockEntity.SLOT_OUT).isEmpty() && dark.status() == ElectricFurnaceBlockEntity.Status.NO_POWER,
                    "Zonder stroom zou hij moeten wachten met 'No power', niet " + dark.status());
            helper.assertBlockProperty(darkPos, ElectricFurnaceBlock.WORKING, false);
            check(full.getItem(ElectricFurnaceBlockEntity.SLOT_OUT).getCount() == 64 && full.status() == ElectricFurnaceBlockEntity.Status.FULL,
                    "Met een vol vakje eruit zou hij moeten wachten met 'Output full', niet " + full.status());
            helper.succeed();
        });
    }

    /** Wat deze voorwerpen op een rij in een werkbank maken (of EMPTY als er geen recept is) moet {@code expected} zijn. */
    private static void checkCraft(ServerLevel level, List<ItemStack> row, ItemStack expected) {
        var input = net.minecraft.world.item.crafting.CraftingInput.of(row.size(), 1, row);
        ItemStack made = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        check(ItemStack.isSameItem(made, expected) && made.getCount() == expected.getCount(),
                row + " zou " + expected + " moeten maken, niet " + made);
    }
}
