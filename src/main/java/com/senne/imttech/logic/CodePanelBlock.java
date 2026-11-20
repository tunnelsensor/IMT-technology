package com.senne.imttech.logic;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.network.CodePanelPayload;
import com.senne.imttech.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Het codepaneel (jouw wens, 7 oktober): een toetsenbordje aan de muur. Rechtsklik opent de toetsen
 * (0-9, wissen, OK); de code die je intypt gaat naar de server van je beveiligingskern.
 *
 * Welke code goed is, staat NIET in het paneel maar in je diagram:
 * <pre>
 * when codepanel("Front door"):
 *     if code == "4321":
 *         accept()
 *         pulse("Front door lock", 3)
 *     else:
 *         deny()
 * </pre>
 * Zo kan een hacker die het paneel openbreekt de code er niet uit halen.
 *
 * Wie de code intikt, weet het paneel niet (hoofdstuk 139, jouw wens: "als je een code ingeeft mag je niet kunnen cheken wie die ingeeft
 * want dit haald het hele nut van een code weg als je gewoon weet wie het deed"): in het logboek staat "Someone entered a code at
 * Front door", en {@code player.name} bestaat na {@code when codepanel} niet (net als na een keycard, hoofdstuk 115). Zo
 * heeft het zin om een code af te kijken of te kraken. Zie LogicEvents.enter.
 *
 * Een andere naam geven: sneak + rechtsklik met een lege hand (13 oktober), voor wie het neerzette of wie
 * vertrouwd is in de basis (zie InputDevices). Of op de desktop, in de app Devices of Logic.
 */
public class CodePanelBlock extends InputDeviceBlock {
    public static final MapCodec<CodePanelBlock> CODEC = simpleCodec(CodePanelBlock::new);
    /** Zo lang mag een code hooguit zijn (cijfers). */
    public static final int MAX_CODE = 8;
    /** Zo dicht moet je erbij staan om een code in te typen. */
    public static final double REACH = 6.0;

    public CodePanelBlock(Properties properties) {
        // 8 breed, 12 hoog, 2 diep, tegen de muur.
        super(properties, 4, 2, 14, 12, 14, 16);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected String defaultNamePrefix() {
        return "Panel";
    }

    @Override
    public com.senne.imttech.logic.program.Op trigger() {
        return com.senne.imttech.logic.program.Op.CODEPANEL;
    }

    /** Hoofdstuk 38: stroom die het paneel elke twee seconden gebruikt (zonder stroom doen de toetsen niets). */
    @Override
    public float upkeep() {
        return com.senne.imttech.config.ImtConfig.Power.CODE_PANEL_UPKEEP;
    }

    /**
     * Rechtsklik: de toetsen openen (op jouw scherm). Sneak + rechtsklik met een lege hand (13 oktober): het
     * naamscherm, als jij het paneel neerzette of vertrouwd bent in de basis (zie InputDevices). Mag je dat
     * niet, dan krijg je gewoon de toetsen: iedereen moet een code kunnen typen, ook als hij sluipt.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device) {
            // Hernoemen kan altijd (ook zonder stroom).
            if (player.isSecondaryUseActive() && InputDevices.tryOpen(serverPlayer, pos)) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // Uitgeschakeld door een EMP-granaat (hoofdstuk 35), of zonder stroom (hoofdstuk 38): de toetsen doen niets.
            if (com.senne.imttech.weapons.Emp.deadDevice(serverPlayer.serverLevel(), pos, player)
                    || com.senne.imttech.lan.DevicePower.dead(serverPlayer.serverLevel(), pos, player)) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            ModNetwork.sendTo(serverPlayer, new CodePanelPayload(pos, device.name()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Is dit een code die je kunt intypen (alleen cijfers, 1 tot MAX_CODE lang)? */
    public static boolean isValidCode(String code) {
        return !code.isEmpty() && code.length() <= MAX_CODE && code.chars().allMatch(c -> c >= '0' && c <= '9');
    }
}
