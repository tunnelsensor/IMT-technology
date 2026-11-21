package com.senne.imttech.breach;

import com.senne.imttech.registry.ModDataComponents;
import com.senne.imttech.registry.ModItems;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Een Reinforcement Plate blijft bij zijn blok (hoofdstuk 159). Jouw wens: "Zorg dat reinforcemnt plates blijven op blokken
 * die verplaatsen, denk maar een piston, stickypiston, blokken die je voor een piston door gebruikt... als je een reinforce
 * block hakt moet die ook reinforce blijven".
 *
 * Wat een blok heeft (versteviging, barsten, plamuurbeurten) staat per plek in {@link CrackData}. Tot nu toe was dat weg
 * zodra er op die plek even iets anders stond, en dat doet een zuiger altijd: wat hij duwt of trekt, is twee ticks lang een
 * "bewegend blok", en een zuiger die inschuift ook zichzelf. Nu gaat het mee:
 * <ul>
 *   <li><b>Zuigers</b> (een piston door, een zuiger die een zuiger duwt...): vlak voor een zuiger begint, halen we weg wat
 *       de geduwde blokken hadden, en zodra hij alles heeft weggeduwd, staat het op hun nieuwe plek (zie
 *       mixin/PistonBaseBlockMixin). Een zuiger die inschuift, houdt het zijne (zie {@link Cracks#blockChanged}).</li>
 *   <li><b>Vallende blokken</b> (zand, grind, een aambeeld): het vallende blok draagt het mee en zet het neer waar het
 *       landt (zie mixin/FallingBlockEntityMixin).</li>
 *   <li><b>Hakken</b>: valt het blok zelf eruit, dan is één ervan een <b>verstevigd blok</b> (het item onthoudt de plaat,
 *       zie {@link ModDataComponents#REINFORCED}); zet je dat neer, dan is het meteen weer verstevigd (zie
 *       mixin/BlockItemMixin). Valt er iets anders uit (steen geeft keien, glas zonder zijdezacht niets, verkeerd
 *       gereedschap niets, een gebarsten blok een "Cracked ..."), dan krijg je de plaat zelf terug (mijn invulling).</li>
 *   <li>Een <b>explosie</b> (een frag, TNT, een creeper) is de plaat kwijt: die is mee kapot (mijn invulling), ook die van
 *       een zuiger waarvan de kop wegvliegt (de zuiger gaat dan mee).</li>
 * </ul>
 * Nooit twee platen uit één: daarom geen algemene "wat er net weg is"-lijst, maar alleen wat een speler of een RC Car
 * zo meteen breekt ({@link #BREAKING}), en een neergezet blok krijgt zijn plaat pas als NeoForge het neerzetten goedkeurt
 * ({@link #PLACING}).
 */
public final class ReinforcedMoves {
    private ReinforcedMoves() {}

    /**
     * Wat een speler (of een RC Car) deze tick breekt en een plaat had. Minecraft haalt het blok eerst weg en laat het
     * pas daarna vallen, dus het drop-event vindt het hier. {@code plateOnly}: hij hakt met verkeerd gereedschap, er valt
     * niets uit, dus alleen de plaat (zie {@link #removed}).
     */
    private record Breaking(CrackData.Crack crack, boolean plateOnly) {}

    private static final Map<GlobalPos, Breaking> BREAKING = new HashMap<>();

    /**
     * Een verstevigd blok dat net neergezet is, terwijl NeoForge nog moet zeggen of het mag (het plaats-event; in de zone
     * van een ander draait het alles terug). {@code merge}: het kwam bij een blok van dezelfde soort dat al verstevigd
     * was (een plaat op een plaat).
     */
    private record Placing(Block block, boolean merge) {}

    private static final Map<GlobalPos, Placing> PLACING = new HashMap<>();

    /** Onder deze naam draagt een vallend blok mee wat het had (in de eigen gegevens van NeoForge, die mee bewaard worden). */
    private static final String FALLING_TAG = "imttech_crack";

    /** Wat deze tick niet gebruikt werd (er viel niets uit, het neerzetten kwam nooit langs het event), vergeten we. */
    public static void onServerTick(ServerTickEvent.Post event) {
        BREAKING.clear();
        PLACING.clear();
    }

    private static GlobalPos at(ServerLevel level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos.immutable());
    }

    private static void popPlate(ServerLevel level, BlockPos pos) {
        Block.popResource(level, pos, new ItemStack(ModItems.REINFORCEMENT_PLATE.get()));
    }

    // ================================================================ Zuigers

    /** Een verhuizing: dit blok gaat naar die plek, met wat het had (of null: het had niets). */
    public record Move(BlockPos to, @Nullable CrackData.Crack crack) {}

    /**
     * Een zuiger gaat deze blokken verschuiven in deze richting (PistonBaseBlockMixin, vlak voor hij begint). Wat ze hadden,
     * halen we nu van hun plek; {@link #afterPush} zet het op de nieuwe plek als de zuiger alles heeft weggeduwd. In twee
     * stappen, want in een rij komt elk blok op de plek van het blok vóór hem, en wat een zuiger kapotduwt (een fakkel)
     * gaat eerst nog weg.
     */
    public static List<Move> beforePush(ServerLevel level, List<BlockPos> toPush, Direction direction) {
        CrackData data = CrackData.get(level);
        if (!data.any(level.dimension())) {
            return List.of();
        }
        List<Move> moves = new ArrayList<>(toPush.size());
        for (BlockPos from : toPush) {
            CrackData.Crack crack = data.at(level, from);
            if (crack != null) {
                data.remove(level, from);
                if (crack.damage() > 0) {
                    Cracks.hideCracks(level, from);
                }
            }
            moves.add(new Move(from.relative(direction).immutable(), crack));
        }
        return moves;
    }

    /**
     * De zuiger heeft alles weggeduwd: op de nieuwe plekken staat nu een bewegend blok. Daar zetten we wat de blokken
     * hadden; stond er nog iets oud (van een blok dat er niet meer is), dan gaat dat weg, anders kreeg een gewoon blok dat
     * daar landt die plaat. Over twee ticks landen ze, en dan hoort het erbij (Cracks.blockChanged).
     */
    public static void afterPush(ServerLevel level, List<Move> moves) {
        CrackData data = CrackData.get(level);
        for (Move move : moves) {
            if (move.crack() != null) {
                data.put(level, move.to(), move.crack());
            } else if (data.stored(level, move.to()) != null) {
                data.remove(level, move.to());
            }
        }
    }

    // ================================================================ Vallende blokken

    /** Een blok gaat vallen (FallingBlockEntityMixin, het staat er nog): wat het had, halen we van die plek. */
    public static @Nullable CrackData.Crack liftForFall(ServerLevel level, BlockPos pos) {
        CrackData data = CrackData.get(level);
        if (!data.any(level.dimension())) {
            return null;
        }
        CrackData.Crack crack = data.at(level, pos);
        if (crack != null) {
            Cracks.forget(level, pos);
        }
        return crack;
    }

    /** Het vallende blok bestaat nu (FallingBlockEntityMixin): het draagt mee wat er op zijn plek stond. */
    public static void startFalling(@Nullable FallingBlockEntity falling, @Nullable CrackData.Crack crack) {
        if (falling == null || crack == null || crack.block() != falling.getBlockState().getBlock()) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Damage", crack.damage());
        tag.putInt("Patches", crack.patches());
        tag.putBoolean("Reinforced", crack.reinforced());
        falling.getPersistentData().put(FALLING_TAG, tag);
    }

    /**
     * Wat dit vallende blok meedraagt (of null). Niets voor het origineel van een blok dat door een End-portaal viel: dat
     * tikt nog één keer verder en wordt zo een tweede blok (een bekende truc van Minecraft); de kopie aan de overkant
     * heeft de plaat al.
     */
    public static @Nullable CrackData.Crack carried(FallingBlockEntity falling) {
        CompoundTag data = falling.getPersistentData();
        if (falling.forceTickAfterTeleportToDuplicate || !data.contains(FALLING_TAG, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag tag = data.getCompound(FALLING_TAG);
        return new CrackData.Crack(tag.getFloat("Damage"), falling.getBlockState().getBlock(), tag.getInt("Patches"),
                tag.getBoolean("Reinforced"));
    }

    /** Het vallende blok staat weer (FallingBlockEntityMixin): wat het meedroeg, hoort nu bij die plek. */
    public static void landed(ServerLevel level, BlockPos pos, FallingBlockEntity falling) {
        CrackData.Crack crack = carried(falling);
        if (crack == null || level.getBlockState(pos).getBlock() != crack.block()) {
            return;
        }
        falling.getPersistentData().remove(FALLING_TAG);
        CrackData.get(level).put(level, pos.immutable(), crack);
        Cracks.showCracks(level, pos, crack);
    }

    /**
     * Het vallende blok kon niet blijven staan (het viel op een fakkel, of te lang) en valt eruit als item
     * (FallingBlockEntityMixin): was het verstevigd, dan is dat item een verstevigd blok.
     */
    public static void fellApart(FallingBlockEntity falling, @Nullable ItemEntity dropped) {
        CrackData.Crack crack = carried(falling);
        if (crack == null || !(falling.level() instanceof ServerLevel level)) {
            return;
        }
        falling.getPersistentData().remove(FALLING_TAG);
        if (!crack.reinforced()) {
            return;
        }
        if (dropped != null && dropped.getItem().is(crack.block().asItem())) {
            dropped.setItem(withPlate(dropped.getItem().copyWithCount(1)));
        } else {
            ItemEntity plate = new ItemEntity(level, falling.getX(), falling.getY() + 0.5, falling.getZ(),
                    new ItemStack(ModItems.REINFORCEMENT_PLATE.get()));
            plate.setDefaultPickUpDelay();
            level.addFreshEntity(plate);
        }
    }

    // ================================================================ Hakken

    /**
     * Een speler breekt een blok (BreakEvent, als laatste: niemand hield het tegen). Had het een plaat, dan onthouden we dat
     * even, want het blok is weg voor er iets uitvalt. In creative valt er niets uit, en dan is de plaat ook weg.
     */
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getPlayer() == null || event.getPlayer().isCreative()) {
            return;
        }
        Player player = event.getPlayer();
        CrackData.Crack crack = CrackData.get(level).at(level, event.getPos());
        if (crack != null && crack.reinforced()) {
            boolean harvest = event.getState().canHarvestBlock(level, event.getPos(), player);
            BREAKING.put(at(level, event.getPos()), new Breaking(crack, !harvest));
        }
    }

    /** Een RC Car breekt dit blok zo meteen (CarWork, vóór het weg is): hetzelfde als een speler. */
    public static void breaking(ServerLevel level, BlockPos pos) {
        CrackData.Crack crack = CrackData.get(level).at(level, pos);
        if (crack != null && crack.reinforced()) {
            BREAKING.put(at(level, pos), new Breaking(crack, false));
        }
    }

    /**
     * Cracks.blockChanged: het blok met dit record is net weg. Hakte een speler het met verkeerd gereedschap (er valt niets
     * uit), dan krijgt hij de plaat terug, net als bij glas zonder zijdezacht.
     */
    static void removed(ServerLevel level, BlockPos pos, CrackData.Crack crack) {
        if (BREAKING.isEmpty()) {
            return;
        }
        GlobalPos where = at(level, pos);
        Breaking breaking = BREAKING.get(where);
        if (breaking != null && breaking.plateOnly() && breaking.crack().block() == crack.block()) {
            BREAKING.remove(where);
            popPlate(level, pos);
        }
    }

    /**
     * Wat er uit een blok valt (BlockDropsEvent, na de gebarsten blokken van hoofdstuk 11): was het verstevigd, dan gaat de
     * plaat mee. Valt het blok zelf eruit, dan wordt één ervan een verstevigd blok (een dubbele plaat geeft twee platen
     * steen: één verstevigd, want er zat maar één Reinforcement Plate op). Anders valt de Reinforcement Plate zelf eruit.
     * Wie het blok brak, maakt niet uit: een speler, een RC Car, een raiddrone die een gat boort (Level.destroyBlock laat
     * het blok eerst vallen, dus dan staat het record er nog). Alleen een explosie neemt de plaat mee: Blast vergeet hem
     * vóór het blok breekt, en een explosie van Minecraft zelf komt hier niet langs.
     */
    public static void onDrops(BlockDropsEvent event) {
        ServerLevel level = event.getLevel();
        if (level.restoringBlockSnapshots) {
            return; // NeoForge draait een neerzetten terug: dan valt er niets uit (zoals bij Minecraft zelf)
        }
        BlockPos pos = event.getPos();
        Block block = event.getState().getBlock();
        CrackData data = CrackData.get(level);
        CrackData.Crack crack = null;
        boolean stillThere = false;
        if (data.any(level.dimension())) {
            CrackData.Crack here = data.at(level, pos);
            if (here != null && here.block() == block) {
                crack = here;
                stillThere = true;
            }
        }
        if (crack == null && !BREAKING.isEmpty()) {
            Breaking breaking = BREAKING.remove(at(level, pos));
            if (breaking != null && !breaking.plateOnly() && breaking.crack().block() == block) {
                crack = breaking.crack();
            }
        }
        if (crack == null || !crack.reinforced() || event.isCanceled()) {
            return;
        }
        if (stillThere) {
            Cracks.forget(level, pos); // de plaat zit nu in wat eruit valt, niet meer op deze plek
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            return;
        }
        List<ItemEntity> drops = event.getDrops();
        Item own = block.asItem();
        ItemEntity itself = null;
        for (ItemEntity drop : drops) {
            if (own != Items.AIR && drop.getItem().is(own) && !isReinforced(drop.getItem())) {
                itself = drop;
                break;
            }
        }
        if (itself == null) {
            ItemEntity plate = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(ModItems.REINFORCEMENT_PLATE.get()));
            plate.setDefaultPickUpDelay();
            drops.add(plate);
            return;
        }
        ItemStack stack = itself.getItem();
        if (stack.getCount() > 1) {
            ItemEntity rest = new ItemEntity(level, itself.getX(), itself.getY(), itself.getZ(), stack.copyWithCount(stack.getCount() - 1));
            rest.setDefaultPickUpDelay();
            drops.add(rest);
        }
        itself.setItem(withPlate(stack.copyWithCount(1)));
    }

    // ================================================================ Explosies

    /**
     * Een explosie van Minecraft (ExplosionEvent.Detonate, na de zones: dit zijn de blokken die echt kapotgaan). Breekt ze
     * de kop van een zuiger, dan breekt Minecraft de zuiger mee, en die zou als verstevigd blok op de grond vallen. Zijn
     * plaat is mee kapot.
     */
    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level && CrackData.get(level).any(level.dimension())) {
            explosionBreaks(level, event.getAffectedBlocks());
        }
    }

    /** Deze blokken vliegen weg: is er een zuigerkop bij, dan is de plaat van zijn zuiger kapot. */
    public static void explosionBreaks(ServerLevel level, Collection<BlockPos> blocks) {
        for (BlockPos pos : blocks) {
            BlockPos base = Cracks.pistonBaseOf(level, pos);
            if (base != null) {
                Cracks.forget(level, base);
            }
        }
    }

    // ================================================================ Neerzetten

    /**
     * BlockItemMixin, vlak vóór het neerzetten: komt dit verstevigde blok bij een blok van dezelfde soort dat al een plaat
     * heeft (een verstevigde plaat steen op een verstevigde plaat steen)? Daar past maar één plaat op.
     */
    public static boolean mergesIntoReinforced(BlockPlaceContext context, BlockState placing) {
        if (!(context.getLevel() instanceof ServerLevel level) || !isReinforced(context.getItemInHand())) {
            return false;
        }
        CrackData.Crack here = CrackData.get(level).at(level, context.getClickedPos());
        return here != null && here.reinforced() && here.block() == placing.getBlock();
    }

    /**
     * BlockItemMixin, net na het neerzetten (het item is nog niet opgebruikt): droeg het een plaat, dan krijgt het blok
     * die. Neerzetten met de hand loopt via NeoForge, dat daarna nog vraagt of het mag (het plaats-event; in de zone van een
     * ander draait het alles terug): dan wachten we op dat antwoord ({@link #onPlaced}). Anders (een dispenser) meteen.
     */
    public static void placed(BlockPlaceContext context, BlockState placed, boolean merge) {
        if (!(context.getLevel() instanceof ServerLevel level) || !isReinforced(context.getItemInHand())) {
            return;
        }
        BlockPos pos = context.getClickedPos().immutable();
        if (!level.getBlockState(pos).is(placed.getBlock())) {
            return;
        }
        if (level.captureBlockSnapshots) {
            PLACING.put(at(level, pos), new Placing(placed.getBlock(), merge));
        } else {
            apply(level, pos, placed.getBlock(), merge);
        }
    }

    /**
     * Het plaats-event van NeoForge, als laatste en ook als iemand het weigerde. Mocht het: het neergezette blok krijgt zijn
     * plaat. Mocht het niet: NeoForge zet alles terug zoals het was, en je houdt je verstevigde blok.
     */
    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (PLACING.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<BlockSnapshot> snapshots = event instanceof BlockEvent.EntityMultiPlaceEvent multi
                ? multi.getReplacedBlockSnapshots() : List.of(event.getBlockSnapshot());
        for (BlockSnapshot snapshot : snapshots) {
            Placing placing = PLACING.remove(at(level, snapshot.getPos()));
            if (placing != null && !event.isCanceled()) {
                apply(level, snapshot.getPos(), placing.block(), placing.merge());
            }
        }
    }

    private static void apply(ServerLevel level, BlockPos pos, Block block, boolean merge) {
        if (!level.getBlockState(pos).is(block)) {
            return;
        }
        if (merge) {
            popPlate(level, pos); // er zat al een plaat op dit blok: de tweede krijg je terug
        } else {
            Cracks.reinforce(level, pos);
        }
    }

    /** Draagt dit item een Reinforcement Plate (een verstevigd blok dat je hakte)? */
    public static boolean isReinforced(ItemStack stack) {
        return stack.has(ModDataComponents.REINFORCED.get());
    }

    /** Dit item, met de plaat erop. */
    public static ItemStack withPlate(ItemStack stack) {
        stack.set(ModDataComponents.REINFORCED.get(), Unit.INSTANCE);
        return stack;
    }
}
