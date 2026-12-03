package com.senne.imttech.bypass;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.KeycardReaderBlock;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.registry.ModDataComponents;
import com.senne.imttech.registry.ModItems;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Een gekraakte keycardlezer (hoofdstuk 171, jouw wens: "dat je door wat kabels te verbinden zoals nu toegang krijgt tot een
 * trigger zodat je die reader meerdere keren kunt triggeren zonder opnieuw te moeten hacken").
 *
 * <ul>
 *   <li><b>De verborgen knop</b>: lukt het kraken, dan zit er in een hoek van de voorkant een knop (welke hoek, kiest het
 *       circuit). Sneak + rechtsklik op die hoek: de lezer leest een geldige kaart van de groep die de hacker koos, zo vaak
 *       als je wil (hooguit eens per seconde). Iedereen die de knop vindt, kan hem gebruiken (jouw keuze): ook een andere
 *       inbreker, of de eigenaar zelf.</li>
 *   <li><b>De Remote</b>: had de hacker een Reader Receiver bij zich en sloot hij RECEIVER ook aan, dan zit die Receiver nu
 *       in de lezer. Klik er met een Reader Remote op om hem te koppelen; daarna opent de Remote de lezer van ver weg, zoals
 *       de Frag Trigger een lading laat afgaan (bereik TRIGGER_RANGE).</li>
 *   <li><b>Repareren</b>: de eigenaar (of wie de lezer mag instellen) speelt het circuit met een Bypass Kit en sluit de
 *       draden weer juist aan (zie Bypass). Dan werkt de knop niet meer, valt de Receiver eruit, en doet de Remote niets.</li>
 * </ul>
 * Wat de lezer leest, gaat zoals bij een echte kaart naar het diagram van de eigenaar, met een kaartnummer dat niet in zijn
 * Keycards-app staat (LogicEvents.forgedKeycard): zonder stroom of tijdens een EMP gebeurt er dus ook niets.
 */
public final class ReaderTamper {
    private ReaderTamper() {}

    /** Zo lang (ticks) moet je wachten tussen twee keer openen met de knop of de Remote. */
    public static final int TRIGGER_GAP = 20;

    /** De voorkant van een lezer in pixels: van links 5 tot 11, van boven 3 tot 13. De knop is een hoekje van 2 bij 2. */
    private static final double LEFT = 5.0;
    private static final double RIGHT = 11.0;
    private static final double TOP = 3.0;
    private static final double BOTTOM = 13.0;
    private static final double CORNER = 2.0;

    /** De namen van de hoeken (Engels: de hacker leest het in zijn scherm). */
    public static String cornerName(int corner) {
        return switch (Math.floorMod(corner, 4)) {
            case 0 -> "top left";
            case 1 -> "top right";
            case 2 -> "bottom left";
            default -> "bottom right";
        };
    }

    /** In welke hoek van de voorkant zit deze klik (0 tot 3), of -1 (niet in een hoek, of niet op de voorkant)? */
    public static int cornerAt(BlockState state, BlockPos pos, BlockHitResult hit) {
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return -1;
        }
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        if (hit.getDirection() != facing) {
            return -1;
        }
        Vec3 at = hit.getLocation();
        Direction right = facing.getCounterClockWise();
        double across = (at.x - (pos.getX() + 0.5)) * right.getStepX() + (at.z - (pos.getZ() + 0.5)) * right.getStepZ();
        double u = 8.0 + across * 16.0;
        double v = 16.0 - (at.y - pos.getY()) * 16.0;
        boolean left = u >= LEFT && u < LEFT + CORNER;
        boolean rightSide = u > RIGHT - CORNER && u <= RIGHT;
        boolean top = v >= TOP && v < TOP + CORNER;
        boolean bottom = v > BOTTOM - CORNER && v <= BOTTOM;
        if (top && left) {
            return 0;
        }
        if (top && rightSide) {
            return 1;
        }
        if (bottom && left) {
            return 2;
        }
        if (bottom && rightSide) {
            return 3;
        }
        return -1;
    }

    /** Een klik midden in deze hoek van de voorkant (voor de tests en de rondleidingen). */
    public static BlockHitResult cornerHit(BlockState state, BlockPos pos, int corner) {
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        Direction right = facing.getCounterClockWise();
        double u = (corner % 2 == 0 ? LEFT : RIGHT - CORNER) + CORNER / 2;
        double v = (corner < 2 ? TOP : BOTTOM - CORNER) + CORNER / 2;
        double across = (u - 8.0) / 16.0;
        double depth = -6.0 / 16.0;
        Vec3 at = new Vec3(pos.getX() + 0.5 + right.getStepX() * across + facing.getStepX() * depth,
                pos.getY() + (16.0 - v) / 16.0,
                pos.getZ() + 0.5 + right.getStepZ() * across + facing.getStepZ() * depth);
        return new BlockHitResult(at, facing, pos, false);
    }

    /**
     * Sneak + rechtsklik op een gekraakte lezer: zat de klik op de verborgen knop, dan opent hij (geeft true). Anders
     * gebeurt er niets bijzonders (geeft false: dan doet de lezer wat hij altijd doet).
     */
    public static boolean press(ServerLevel level, BlockPos pos, ServerPlayer player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device) || !device.tampered()
                || cornerAt(level.getBlockState(pos), pos, hit) != device.tamperButton()) {
            return false;
        }
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 1.8f);
        fire(level, pos, player);
        return true;
    }

    /** De gekraakte lezer leest een kaart van zijn groep (hooguit eens per seconde). Geeft true als hij las. */
    public static boolean fire(ServerLevel level, BlockPos pos, ServerPlayer player) {
        if (!(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device) || device.tamperGroup() == null
                || !device.mayTrigger(level.getGameTime(), TRIGGER_GAP)) {
            return false;
        }
        LogicEvents.forgedKeycard(level, pos, player, device.tamperGroup());
        return true;
    }

    // ================================================================ Kraken en repareren (vanuit Bypass)

    /**
     * Het kraken lukte: de lezer is vanaf nu gekraakt, met zijn knop in deze hoek. Sloot de hacker RECEIVER aan, dan gaat
     * één Reader Receiver uit zijn inventaris de lezer in.
     */
    static void cracked(ServerLevel level, BlockPos pos, ServerPlayer player, String group, int corner, boolean receiver) {
        if (!(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device)) {
            return;
        }
        boolean installed = receiver && takeReceiver(player);
        device.setTamper(group, corner, installed);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4f, 1.6f);
    }

    /** Heeft deze speler een Reader Receiver bij zich? */
    public static boolean carriesReceiver(ServerPlayer player) {
        return player.getInventory().contains(new ItemStack(ModItems.READER_RECEIVER.get()));
    }

    private static boolean takeReceiver(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.READER_RECEIVER.get())) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return true;
            }
        }
        return false;
    }

    /** De eigenaar repareerde de lezer: weer heel, en een Receiver die erin zat, valt eruit. */
    static void repaired(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device)) {
            return;
        }
        boolean receiver = device.hasReceiver();
        device.clearTamper();
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4f, 1.2f);
        if (receiver) {
            Vec3 at = Vec3.atCenterOf(pos);
            ItemEntity drop = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(ModItems.READER_RECEIVER.get()));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
    }

    // ================================================================ De Reader Remote

    /** Het nummer van deze Remote (een nieuwe krijgt er nu een). */
    public static ReaderLinks links(ItemStack remote) {
        ReaderLinks links = remote.get(ModDataComponents.READER_LINKS.get());
        if (links == null) {
            links = new ReaderLinks(UUID.randomUUID(), java.util.List.of());
            remote.set(ModDataComponents.READER_LINKS.get(), links);
        }
        return links;
    }

    /**
     * Met de Remote op een lezer geklikt: zit er een Receiver in die nog aan geen andere Remote hangt, dan hangt hij nu aan
     * deze. Geeft wat de speler te horen krijgt.
     */
    public static Component link(ServerPlayer player, ItemStack remote, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        if (!(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device)
                || !(level.getBlockState(pos).getBlock() instanceof KeycardReaderBlock) || !device.hasReceiver()) {
            return Component.translatable("bypass.imttech.remote.no_receiver").withStyle(ChatFormatting.GRAY);
        }
        ReaderLinks links = links(remote);
        if (device.tamperRemote() != null && !device.tamperRemote().equals(links.id())) {
            return Component.translatable("bypass.imttech.remote.taken").withStyle(ChatFormatting.RED);
        }
        device.setTamperRemote(links.id());
        remote.set(ModDataComponents.READER_LINKS.get(), links.with(GlobalPos.of(level.dimension(), pos.immutable())));
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.5f, 1.8f);
        return Component.translatable("bypass.imttech.remote.linked", device.name()).withStyle(ChatFormatting.GREEN);
    }

    /**
     * Rechtsklik met de Remote: elke lezer waar hij aan hangt, binnen bereik en in deze dimensie, leest een kaart. Geeft
     * hoeveel er lazen.
     */
    public static int use(ServerPlayer player, ItemStack remote) {
        ReaderLinks links = remote.get(ModDataComponents.READER_LINKS.get());
        if (links == null) {
            return 0;
        }
        ServerLevel level = player.serverLevel();
        double range = ImtConfig.Weapons.TRIGGER_RANGE;
        int fired = 0;
        for (GlobalPos reader : links.readers()) {
            BlockPos pos = reader.pos();
            if (reader.dimension() != level.dimension() || !level.isLoaded(pos)
                    || player.distanceToSqr(Vec3.atCenterOf(pos)) > range * range
                    || !(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device)
                    || !links.id().equals(device.tamperRemote()) || !device.hasReceiver()) {
                continue;
            }
            if (fire(level, pos, player)) {
                fired++;
            }
        }
        return fired;
    }
}
