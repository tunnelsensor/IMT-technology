package com.senne.imttech.howto.scenes;

import com.senne.imttech.breach.Blast;
import com.senne.imttech.breach.BlastAlarm;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.CableKind;
import com.senne.imttech.howto.HowToCue;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.logic.InputLight;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.weapons.RemoteChargeBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * How it works, categorie "Breach" (hoofdstuk 168, jouw wens: "ik wil dat je showd hoe je met frags binnen komt"): met
 * frags naar binnen (twee animaties: de zone, het alarm bij de eigenaar en waar je een frag zet; dan een gat en alles
 * tegelijk met de Frag Trigger) en de stroom eraf (een EMP naast een open kabel, een generator kapot, en de les voor de
 * eigenaar).
 *
 * Wat een frag met de blokken doet, rekent {@link Blasts} uit met dezelfde formule als het spel (Blast.points en de
 * sterktes uit [breach]): zo zegt de animatie altijd hetzelfde als het spel, ook als je de config verandert.
 */
public final class BreachFragScenes {
    private BreachFragScenes() {}

    /** Het randje dat je met de bril en een Block Reinforcer ziet om een verstevigd blok (zie ReinforcedRenderer). */
    private static final int REINFORCED = 0x9FD3FF;
    /** De kleur van stroom die door een kabel loopt (zoals in PowerScenes). */
    private static final int POWER_YELLOW = 0xFFD84A;

    // ================================================================ Wat een frag doet (één formule met het spel)

    /**
     * Hoeveel breekpunten een blok kan hebben voor het breekt, zoals Blast.baseStrength (-1 = nooit: de grondplaat). Een
     * verstevigd blok telt minstens als REINFORCED.
     */
    static float strength(BlockState state, boolean reinforced) {
        if (state.is(ModBlocks.SECURITY_CORE.get())) {
            return ImtConfig.Breach.CORE;
        }
        if (state.getBlock().defaultDestroyTime() < 0) {
            return -1;
        }
        float resistance = state.getBlock().getExplosionResistance();
        float strength = resistance >= ImtConfig.Breach.STRONG_RESISTANCE ? ImtConfig.Breach.STRONG
                : resistance >= ImtConfig.Breach.NORMAL_RESISTANCE ? ImtConfig.Breach.NORMAL : ImtConfig.Breach.WEAK;
        return reinforced ? Math.max(strength, ImtConfig.Breach.REINFORCED) : strength;
    }

    /**
     * De frags van één animatie: elk blok binnen de straal krijgt Blast.points(afstand) breekpunten bovenop zijn barsten
     * (zoals Blast.breach). Genoeg: het blok is weg (een deur met zijn andere helft); anders krijgt het barsten, en de
     * volgende klap telt erbij. Een Remote Frag in de klap laten we staan: die gaat zelf af.
     */
    static final class Blasts {
        private final HowToSceneBuilder s;
        private final Map<BlockPos, Float> damage = new HashMap<>();
        private final Set<BlockPos> reinforced = new HashSet<>();

        Blasts(HowToSceneBuilder s) {
            this.s = s;
        }

        /** Deze blokken zijn verstevigd (zo sterk als obsidiaan). */
        void reinforce(Iterable<BlockPos> positions) {
            positions.forEach(pos -> reinforced.add(pos.immutable()));
        }

        /** Waar een frag tegen de {@code side}-kant van {@code target} ontploft: zo ver als een Remote Frag (Blast.CHARGE_DISTANCE). */
        static Vec3 centre(BlockPos target, Direction side) {
            double d = Blast.CHARGE_DISTANCE;
            return Vec3.atCenterOf(target).add(side.getStepX() * d, side.getStepY() * d, side.getStepZ() * d);
        }

        /** Een frag tegen de {@code side}-kant van {@code target}: de flits, de knal, en wat er breekt of barst. */
        void frag(BlockPos target, Direction side) {
            Vec3 centre = centre(target, side);
            s.pulse(12, centre, 1.8f, GrenadeScenes.BLAST);
            s.sound(SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.0f);
            float radius = ImtConfig.Weapons.GRENADE_BREACH_RADIUS;
            int reach = Mth.ceil(radius);
            BlockPos middle = BlockPos.containing(centre);
            List<BlockPos> broken = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach))) {
                double distance = centre.distanceTo(at.getCenter());
                if (distance > radius) {
                    continue;
                }
                BlockPos here = at.immutable();
                BlockState state = s.world().get(here);
                if (state == null || state.isAir() || state.getBlock() instanceof RemoteChargeBlock) {
                    continue;
                }
                float hp = strength(state, reinforced.contains(here));
                if (hp < 0) {
                    continue;
                }
                float total = Blast.points(distance) + damage.getOrDefault(here, 0.0f);
                if (total >= hp) {
                    broken.add(here);
                } else {
                    damage.put(here, total);
                    s.crack(here, Mth.clamp((int) (total / hp * 10), 0, 9));
                }
            }
            // Een deur: de andere helft gaat mee (zoals in Minecraft).
            for (BlockPos pos : List.copyOf(broken)) {
                BlockState state = s.world().get(pos);
                if (state.getBlock() instanceof DoorBlock) {
                    BlockPos other = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
                    BlockState there = s.world().get(other);
                    if (!broken.contains(other) && there != null && there.getBlock() instanceof DoorBlock) {
                        broken.add(other);
                    }
                }
            }
            for (BlockPos pos : broken) {
                s.crack(pos, -1);
                damage.remove(pos);
                reinforced.remove(pos);
            }
            if (!broken.isEmpty()) {
                s.clear(broken.toArray(BlockPos[]::new));
            }
        }
    }

    /**
     * Een Sticky Frag van {@code from} (je voeten) naar de zuidkant van {@code target}: hij vliegt, plakt, piept en gaat af.
     * De klok staat daarna net na de klap.
     */
    private static void stickyFrag(HowToSceneBuilder s, Blasts blasts, String key, Vec3 from, BlockPos target) {
        Vec3 face = HowToSceneBuilder.face(target, Direction.SOUTH);
        float aim = RobotScenes.yawTo(from, face);
        int fuse = Math.round(ImtConfig.Weapons.STICKY_FUSE_SECONDS * 20) + 14;
        GrenadeScenes.lob(s, key, ModEntities.STICKY_FRAG_GRENADE.get(), new CompoundTag(), 14, fuse,
                GrenadeScenes.arc(WeaponScenes.muzzle(from, aim), face.add(0, 0, 0.05), 0.6));
        blasts.frag(target, Direction.SOUTH);
    }

    /** Een Remote Frag op de zuidkant van {@code wall} (het blokje zelf staat er vlak voor). */
    private static BlockState remoteFrag() {
        return GrenadeScenes.charge(ModBlocks.REMOTE_FRAG.get(), AttachFace.WALL, Direction.SOUTH);
    }

    /** Alle stenen blokken (en de deur) van de muur van SecurityItemScenes.doorWall op {@code z}. */
    private static List<BlockPos> wallBlocks(HowToSceneBuilder s, int z) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 1, z), new BlockPos(5, 3, z))) {
            BlockState state = s.world().get(pos);
            if (state != null && !state.isAir()) {
                out.add(pos.immutable());
            }
        }
        return out;
    }

    // ================================================================ Met frags naar binnen

    public static List<HowToScene> frags() {
        return List.of(fragsIn(), fragsWayIn());
    }

    /**
     * Een kleine basis (een muur met een ijzeren deur en een lezer, de kern erachter, een schuurtje van hout en glas) in de
     * zone van een ander: hakken lukt niet, een frag wel; het alarm van een Remote Frag en de schaar; en waar je een frag
     * zet (hout en glas, steen, verstevigd en obsidiaan).
     */
    private static HowToScene fragsIn() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_frags", "Breaking in with frags").plate(9, 7).height(4);
        Blasts blasts = new Blasts(s);
        int z = 2;
        BlockPos reader = new BlockPos(4, 2, z + 1);
        BlockPos core = new BlockPos(4, 1, 0);
        s.idle(6);
        SecurityItemScenes.doorWall(s, z);
        s.idle(6);
        Map<BlockPos, BlockState> base = new LinkedHashMap<>();
        base.put(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        base.put(core, SecurityScenes.core(Direction.SOUTH, true));
        base.put(core.east(), SecurityScenes.heat(Direction.SOUTH));
        // Een schuurtje van hout met een raam, naast de muur (ook in de zone).
        base.putAll(HowToSceneBuilder.box(new BlockPos(7, 1, z), new BlockPos(8, 2, z),
                pos -> pos.getY() == 1 ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.GLASS.defaultBlockState()));
        s.place(base, HowToSceneBuilder.DROP);
        s.idle(10);

        // --- 1. In een zone hak je niets, maar een frag werkt.
        s.chapter("A zone doesn't stop a frag");
        Vec3 start = new Vec3(2.5, 1.0, 5.8);
        Vec3 close = new Vec3(1.6, 1.0, 3.6);
        Vec3 back = new Vec3(1.8, 1.0, 4.9);
        BlockPos stone = new BlockPos(1, 2, z);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        ItemStack sticky = new ItemStack(ModItems.STICKY_FRAG_GRENADE.get(), 4);
        s.outline(180, new BlockPos(1, 1, 0), new BlockPos(8, 3, z), HowToSceneBuilder.CYAN);
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 180.0f, Map.of(EquipmentSlot.MAINHAND, pick), start, close);
        s.idle(32);
        s.click(30, List.of(HowToSceneBuilder.face(stone, Direction.SOUTH)), HowToCue.Button.LEFT, true, false, pick);
        s.idle(30);
        s.outline(20, stone, stone, HowToSceneBuilder.RED);
        s.sound(ModSounds.IMT_DENIED.get(), 0.4f, 1.0f);
        s.text(110, HowToSceneBuilder.face(stone, Direction.SOUTH), Side.RIGHT,
                "This wall is in someone else's *zone*: you can't break or place a block in it, as long as its core has"
                        + " power.");
        s.idle(115);
        s.player("you", HowToSceneBuilder.UNTIL_END, 14, 180.0f, Map.of(EquipmentSlot.MAINHAND, sticky), close, back);
        s.idle(16);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, RobotScenes.yawTo(back, HowToSceneBuilder.face(stone, Direction.SOUTH)),
                Map.of(EquipmentSlot.MAINHAND, sticky), back);
        s.idle(4);
        stickyFrag(s, blasts, "frag1", back, stone);
        s.idle(6);
        s.text(110, HowToSceneBuilder.face(stone, Direction.SOUTH), Side.RIGHT,
                "But a zone doesn't stop a blast: a *frag grenade* or a *Remote Frag* works in every zone. That's how you"
                        + " break in.");
        s.idle(115);

        // --- 2. De eigenaar hoort het: de markering FRAG!, het logboek, de schaar.
        s.chapter("The owner hears it");
        BlockPos chargeWall = new BlockPos(5, 2, z);
        BlockPos charge = chargeWall.south();
        Vec3 atCharge = new Vec3(5.2, 1.0, 4.4);
        ItemStack remote = new ItemStack(ModItems.REMOTE_FRAG.get(), 3);
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 180.0f, Map.of(EquipmentSlot.MAINHAND, remote), back, atCharge);
        s.idle(32);
        s.rightClick(HowToSceneBuilder.face(chargeWall, Direction.SOUTH), remote);
        s.idle(10);
        s.place(charge, remoteFrag());
        s.sound(ModSounds.EMP_GRENADE_STICK.get(), 0.5f, 0.8f);
        s.outline(240, charge, charge, HowToSceneBuilder.RED);
        s.sound(ModSounds.IMT_ALERT.get(), 0.4f, 1.0f);
        s.text(115, Vec3.atCenterOf(charge).add(0, 0.4, 0), Side.RIGHT,
                "A *Remote Frag* on someone's zone (or up to %s blocks from it) warns the owner and his trusted friends at once:"
                        + " a red *FRAG!* marks the spot. Not who it was.", HowToSceneBuilder.number(BlastAlarm.NEAR));
        s.idle(120);
        Vec3 shears = Vec3.atCenterOf(charge).add(0.9, 0.3, 0.3);
        s.item(118, shears, new ItemStack(Items.SHEARS), 0.5f);
        s.text(115, shears.add(0, 0.4, 0), Side.RIGHT,
                "Every blast in his zone goes in his *log*, with how many blocks are gone. And with *shears* he cuts the wire"
                        + " of a Remote Frag: then whoever stuck it hears that it was found.");
        s.idle(70);
        s.clear(charge);
        s.sound(SoundEvents.SHEEP_SHEAR, 0.5f, 1.0f);
        s.idle(50);

        // --- 3. Waar je een frag zet: hout en glas, steen, verstevigd en obsidiaan.
        s.chapter("Choose your spot");
        Vec3 shedSpot = new Vec3(7.4, 1.0, 5.0);
        BlockPos plank = new BlockPos(7, 1, z);
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 180.0f, Map.of(EquipmentSlot.MAINHAND, sticky), atCharge, shedSpot);
        s.idle(32);
        stickyFrag(s, blasts, "frag2", shedSpot, plank);
        s.idle(6);
        s.text(125, HowToSceneBuilder.top(new BlockPos(7, 1, z)), Side.RIGHT,
                "Wood, glass and dirt fly out at once, a few blocks per frag. Stone or an iron door: only the block the frag"
                        + " sits against, with cracks around it.");
        s.idle(130);

        // Verstevigd: je ziet het alleen met de bril op en een Block Reinforcer in je hand (ook die van een ander).
        Vec3 look = new Vec3(4.5, 1.0, 5.4);
        ItemStack glasses = new ItemStack(ModItems.IMT_GLASSES.get());
        ItemStack reinforcer = new ItemStack(ModItems.BLOCK_REINFORCER.get());
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 180.0f,
                Map.of(EquipmentSlot.HEAD, glasses, EquipmentSlot.MAINHAND, reinforcer), shedSpot, look);
        s.idle(32);
        List<BlockPos> wall = wallBlocks(s, z);
        blasts.reinforce(wall);
        s.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 1.4f);
        for (BlockPos pos : wall) {
            s.outline(125, pos, pos, REINFORCED);
        }
        s.text(120, HowToSceneBuilder.top(new BlockPos(5, 3, z)), Side.RIGHT,
                "A reinforced wall looks just the same. With your *glasses* on and a *Block Reinforcer* in your hand you see a"
                        + " thin blue outline round reinforced blocks, also someone else's.");
        s.idle(130);

        // Obsidiaan waar het schuurtje stond: zoveel frags op dezelfde plek als de formule zegt.
        BlockPos obsidian = new BlockPos(7, 1, z);
        s.place(HowToSceneBuilder.box(obsidian, new BlockPos(8, 2, z), pos -> Blocks.OBSIDIAN.defaultBlockState()),
                HowToSceneBuilder.DROP);
        s.idle(10);
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 180.0f, Map.of(EquipmentSlot.MAINHAND, sticky), look, shedSpot);
        s.idle(32);
        int strong = Blast.fragsToBreak(ImtConfig.Breach.STRONG);
        s.text(60 + 26 * Math.min(strong, 10), HowToSceneBuilder.top(new BlockPos(8, 2, z)), Side.RIGHT,
                "Obsidian or a reinforced block: %s frags in the same spot. A security core: %s.",
                HowToSceneBuilder.number(strong), HowToSceneBuilder.number(Blast.fragsToBreak(ImtConfig.Breach.CORE)));
        Vec3 face = HowToSceneBuilder.face(obsidian, Direction.SOUTH).add(0, 0, 0.05);
        for (int i = 0; i < Math.min(strong, 10); i++) {
            // Elke keer een nieuwe sticky op dezelfde plek (hier kort: hij plakt al, en gaat zo af).
            CompoundTag stuck = new CompoundTag();
            stuck.putInt("FuseLeft", 14);
            s.actor("stuck" + i, ModEntities.STICKY_FRAG_GRENADE.get(), 14, 0, 0.0f, stuck, face);
            s.sound(ModSounds.EMP_GRENADE_BEEP.get(), 0.25f, 1.0f);
            s.idle(14);
            blasts.frag(obsidian, Direction.SOUTH);
            s.idle(12);
        }
        s.idle(40);
        s.text(110, HowToSceneBuilder.face(obsidian.east(), Direction.SOUTH), Side.RIGHT,
                "The cracks stay until the owner repairs them, and every next blast counts on top.");
        s.idle(115);
        return s.build();
    }

    /**
     * Een gat om door te lopen (de deur eruit, of twee frags onder elkaar) en alles tegelijk: een paar Remote Frags op de
     * muur en één klik met de Frag Trigger, van ver weg.
     */
    private static HowToScene fragsWayIn() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_frags_way", "A way in with frags").plate(8, 8).height(4);
        Blasts blasts = new Blasts(s);
        int z = 2;
        BlockPos door = new BlockPos(3, 1, z);
        s.idle(6);
        SecurityItemScenes.doorWall(s, z);
        s.idle(6);
        s.place(new BlockPos(4, 2, z + 1), SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        s.idle(10);

        // --- 4. Een gat: de deur zelf eruit.
        s.chapter("A hole to walk through");
        Vec3 you = new Vec3(3.5, 1.0, 5.2);
        ItemStack sticky = new ItemStack(ModItems.STICKY_FRAG_GRENADE.get(), 4);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, sticky), you);
        s.idle(8);
        s.text(100, HowToSceneBuilder.face(door.above(), Direction.SOUTH), Side.RIGHT,
                "The quickest way in is often the door itself: an iron door takes %s frag, a reinforced one %s.",
                HowToSceneBuilder.number(Blast.fragsToBreak(ImtConfig.Breach.NORMAL)),
                HowToSceneBuilder.number(Blast.fragsToBreak(ImtConfig.Breach.REINFORCED)));
        s.idle(20);
        stickyFrag(s, blasts, "door", you, door);
        s.idle(30);
        s.text(110, HowToSceneBuilder.face(door.above(), Direction.SOUTH), Side.RIGHT,
                "In a stone wall: two frags, one above the other, make a hole you can walk through.");
        s.idle(115);

        // --- 5. Alles tegelijk: drie Remote Frags en één klik.
        s.chapter("All at once");
        ItemStack remote = new ItemStack(ModItems.REMOTE_FRAG.get(), 3);
        ItemStack trigger = new ItemStack(ModItems.FRAG_TRIGGER.get());
        Vec3 atWall = new Vec3(1.6, 1.0, 3.9);
        List<BlockPos> targets = List.of(new BlockPos(1, 1, z), new BlockPos(1, 2, z), new BlockPos(5, 1, z));
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 180.0f, Map.of(EquipmentSlot.MAINHAND, remote), you, atWall);
        s.idle(32);
        for (int i = 0; i < targets.size(); i++) {
            BlockPos target = targets.get(i);
            if (i == 2) {
                Vec3 right = new Vec3(5.4, 1.0, 3.9);
                s.player("you", HowToSceneBuilder.UNTIL_END, 24, 180.0f, Map.of(EquipmentSlot.MAINHAND, remote), atWall, right);
                s.idle(26);
            }
            s.rightClick(HowToSceneBuilder.face(target, Direction.SOUTH), remote);
            s.idle(10);
            s.place(target.south(), remoteFrag());
            s.sound(ModSounds.EMP_GRENADE_STICK.get(), 0.5f, 0.8f);
            s.idle(8);
        }
        Vec3 far = new Vec3(6.8, 1.0, 7.0);
        s.player("you", HowToSceneBuilder.UNTIL_END, 36, RobotScenes.yawTo(far, new Vec3(3.0, 1.5, 2.5)),
                Map.of(EquipmentSlot.MAINHAND, trigger), new Vec3(5.4, 1.0, 3.9), far);
        s.text(120, HowToSceneBuilder.face(new BlockPos(1, 2, z), Direction.SOUTH).add(0, 0.6, 0), Side.LEFT,
                "Stick a few *Remote Frags* on the wall, walk away, and one click with the *Frag Trigger* (up to %s blocks"
                        + " away) sets them all off, one after another.", HowToSceneBuilder.number(ImtConfig.Weapons.TRIGGER_RANGE));
        s.idle(110);
        s.rightClick(far.add(-0.3, 1.4, -0.3), trigger);
        s.idle(12);
        // De trigger laat ze kort na elkaar afgaan (TriggerItem: 1 tick, en dan telkens 3 later).
        for (BlockPos target : targets) {
            s.clear(target.south());
            blasts.frag(target, Direction.SOUTH);
            s.idle(3);
        }
        s.idle(14);
        s.text(110, HowToSceneBuilder.face(new BlockPos(1, 1, z), Direction.SOUTH), Side.RIGHT,
                "A Remote Frag caught in another blast goes off too. Each one is as strong as a Sticky Frag.");
        s.idle(115);
        return s.build();
    }

    // ================================================================ De stroom eraf

    /**
     * Een zone beschermt alleen zolang de kern stroom heeft: een EMP naast de open kabel (de zone en het torentje uit, en je
     * hakt je naar binnen), een generator kapot, en de les voor de eigenaar (kabels in de muur, een batterij bij de kern).
     */
    public static List<HowToScene> power() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_power", "Cutting the power").plate(9, 7).height(4);
        Blasts blasts = new Blasts(s);
        BlockPos gen = new BlockPos(1, 1, 2);
        BlockPos core = new BlockPos(7, 1, 2);
        BlockPos turret = new BlockPos(6, 1, 0);
        s.idle(6);
        // De muur van de basis op x = 4, de kern en een lasertorentje erachter, de generator buiten.
        s.place(HowToSceneBuilder.box(new BlockPos(4, 1, 0), new BlockPos(4, 3, 4), pos -> Blocks.STONE_BRICKS.defaultBlockState()),
                HowToSceneBuilder.DROP);
        s.idle(6);
        Map<BlockPos, BlockState> base = new LinkedHashMap<>();
        base.put(core, SecurityScenes.core(Direction.SOUTH, true));
        base.put(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), true, true));
        base.put(gen, SecurityScenes.heat(Direction.SOUTH));
        s.place(base, HowToSceneBuilder.DROP);
        s.idle(8);
        // De kabel ligt buiten open op de grond, gaat door de muur (een volledig blok) en loopt binnen naar de kern en het
        // torentje.
        Vec3[] line = {new Vec3(2.0, 1.05, 2.5), new Vec3(6.0, 1.05, 2.5), new Vec3(7.0, 1.05, 2.5)};
        Vec3[] branch = {new Vec3(6.0, 1.05, 2.5), new Vec3(6.5, 1.05, 2.5), new Vec3(6.5, 1.05, 1.0)};
        s.cable(CableKind.POWER, 16, line);
        s.idle(16);
        s.cable(CableKind.POWER, 8, branch);
        s.idle(10);

        // --- 1. Geen stroom, geen zone.
        s.chapter("No power, no zone");
        int zoneOn = 110 + 40 + 24 + Math.round(ImtConfig.Weapons.ROLLING_FUSE_SECONDS * 20);
        s.outline(zoneOn, new BlockPos(4, 1, 0), new BlockPos(8, 3, 4), HowToSceneBuilder.CYAN);
        s.signal(30, POWER_YELLOW, line);
        s.text(110, HowToSceneBuilder.top(core), Side.RIGHT,
                "A zone only protects while its *Security Core* has power. This one gets it from a generator outside,"
                        + " through a cable.");
        s.idle(40);
        s.signal(30, POWER_YELLOW, line);
        s.idle(70);

        // --- 2. Een EMP naast de open kabel.
        s.chapter("An EMP by the cable");
        Vec3 you = new Vec3(1.5, 1.0, 5.6);
        Vec3 land = new Vec3(2.9, 1.0, 3.3);
        float aim = RobotScenes.yawTo(you, land);
        ItemStack emp = new ItemStack(ModItems.EMP_GRENADE.get(), 4);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, aim, Map.of(EquipmentSlot.MAINHAND, emp), you);
        s.idle(40);
        int fuse = Math.round(ImtConfig.Weapons.ROLLING_FUSE_SECONDS * 20);
        GrenadeScenes.lob(s, "emp", ModEntities.ROLLING_EMP_GRENADE.get(), new CompoundTag(), 24, fuse,
                GrenadeScenes.arc(WeaponScenes.muzzle(you, aim), land, 0.9));
        int empTicks = Math.round(ImtConfig.Weapons.EMP_SECONDS * 20);
        s.pulse(18, land.add(0, 0.4, 0), (float) ImtConfig.Weapons.EMP_RADIUS, GrenadeScenes.EMP_BLUE);
        s.sound(ModSounds.EMP_BLAST.get(), 0.5f, 1.0f);
        s.outline(Math.min(empTicks, 300), new BlockPos(2, 1, 2), new BlockPos(3, 1, 2), HowToSceneBuilder.RED);
        s.change(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), false, true));
        s.outline(30, new BlockPos(4, 1, 0), new BlockPos(8, 3, 4), HowToSceneBuilder.RED);
        s.sound(ModSounds.IMT_ALERT.get(), 0.3f, 0.8f);
        s.idle(8);
        s.text(130, new Vec3(3.0, 1.2, 2.5), Side.LEFT,
                "An EMP next to a cable lying *in the open*: for %s seconds it carries no power. The core loses its zone (the"
                        + " owner gets a message), and the turrets behind it stop.",
                HowToSceneBuilder.number(ImtConfig.Weapons.EMP_SECONDS));
        s.idle(135);
        BlockPos hole = new BlockPos(4, 1, 1);
        Vec3 atWall = new Vec3(3.3, 1.0, 1.5);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 90.0f + 180.0f, Map.of(EquipmentSlot.MAINHAND, pick), you, atWall);
        s.idle(32);
        s.click(24, List.of(HowToSceneBuilder.face(hole, Direction.WEST)), HowToCue.Button.LEFT, true, false, pick);
        s.idle(24);
        s.remove(hole);
        s.click(24, List.of(HowToSceneBuilder.face(hole.above(), Direction.WEST)), HowToCue.Button.LEFT, true, false, pick);
        s.idle(24);
        s.remove(hole.above());
        s.text(100, HowToSceneBuilder.face(hole.above(), Direction.WEST), Side.LEFT,
                "While the pulse lasts, the wall is just a wall: mine your way in.");
        s.idle(105);

        // De puls is voorbij: de kabel geeft weer stroom, de zone en het torentje staan weer aan.
        s.change(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), true, true));
        s.sound(ModSounds.ROBOT_POWER_ON.get(), 0.4f, 1.0f);
        s.outline(60, new BlockPos(4, 1, 0), new BlockPos(8, 3, 4), HowToSceneBuilder.CYAN);
        s.place(hole, Blocks.STONE_BRICKS.defaultBlockState());
        s.place(hole.above(), Blocks.STONE_BRICKS.defaultBlockState());
        s.idle(20);

        // --- 3. Of de generator kapot.
        s.chapter("Or blow up the generator");
        ItemStack sticky = new ItemStack(ModItems.STICKY_FRAG_GRENADE.get(), 4);
        Vec3 near = new Vec3(1.5, 1.0, 5.0);
        s.player("you", HowToSceneBuilder.UNTIL_END, 24, 180.0f, Map.of(EquipmentSlot.MAINHAND, sticky), atWall, near);
        s.idle(26);
        stickyFrag(s, blasts, "frag", near, gen);
        s.change(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), false, true));
        s.outline(30, new BlockPos(4, 1, 0), new BlockPos(8, 3, 4), HowToSceneBuilder.RED);
        s.idle(8);
        s.text(110, HowToSceneBuilder.top(gen), Side.RIGHT,
                "Blow up the generator and the zone stays off until the owner gets power to the core again.");
        s.idle(115);

        // --- 4. De les voor de eigenaar.
        s.chapter("The owner's lesson");
        s.place(gen, SecurityScenes.heat(Direction.SOUTH));
        s.idle(6);
        s.place(HowToSceneBuilder.box(new BlockPos(2, 1, 2), new BlockPos(3, 1, 2), pos -> Blocks.STONE_BRICKS.defaultBlockState()),
                HowToSceneBuilder.DROP);
        s.change(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), true, true));
        s.outline(150, new BlockPos(4, 1, 0), new BlockPos(8, 3, 4), HowToSceneBuilder.CYAN);
        s.idle(8);
        Vec3 battery = Vec3.atCenterOf(core).add(-0.2, 1.1, 1.2);
        s.item(140, battery, new ItemStack(ModItems.BATTERY_PORT.get()), 0.5f);
        s.text(140, HowToSceneBuilder.top(new BlockPos(3, 1, 2)), Side.LEFT,
                "For the owner: lay cables *inside* walls and floors (a cable in a full block doesn't notice an EMP), and keep"
                        + " a *battery* on the core's side of the cable: it keeps the zone up when the line is cut.");
        s.idle(145);
        return List.of(s.build());
    }
}
