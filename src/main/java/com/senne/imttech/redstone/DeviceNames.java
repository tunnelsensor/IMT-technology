package com.senne.imttech.redstone;

import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.Networks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

/**
 * De naam van een apparaat in zijn netwerk (hoofdstuk 39, jouw wens van 29 oktober: "zorg dat elke device een eigen naam krijgt
 * die je kunt on/off/pulse/toggle net zoals een relay ... poort1 is dan de naam die je in de GUI van de rayshield hebt
 * ingesteld"): laserpoorten, laserbruggen, torentjes, camera's en speakers.
 *
 * Sinds hoofdstuk 158 staat die naam in het netwerkboek van de kern waar het apparaat bij hoort (zie security/net/Networks),
 * niet meer in de lijst van wie het neerzette (jouw antwoord van 21 november: de namen staan op de kern). Zo werkt het:
 * <ul>
 *   <li>Wie zo'n apparaat neerzet, zet het in het netwerk van zijn kern ("Gate 3", "Bridge 2", "Turret 4", "Camera 1"). Een poort
 *       of brug van meer zenders staat er <b>één keer</b> in: zet je er een zender tegenaan, dan komt er geen tweede regel bij.
 *       De regel wijst naar één zender; schakelen geldt voor de hele poort (zie LaserEmitterBlock.setSwitched).</li>
 *   <li>Hak je juist die zender weg, dan schuift de regel naar een zender ernaast die er nog staat; was het de laatste,
 *       dan verdwijnt de regel.</li>
 *   <li>Een andere naam geef je in het scherm van het apparaat (sneak + rechtsklik), of op de desktop (Rename in Devices, of
 *       de app Groups). Dat is de naam voor iedereen op dat netwerk: in je diagrammen ({@code on("poort1")}), voor je bril en
 *       voor de desktop. Alleen wie namen in dat netwerk mag schrijven (zie Networks.mayName), kan dat.</li>
 * </ul>
 */
public final class DeviceNames {
    private DeviceNames() {}

    /** Zo lang mag de naam van een apparaat hooguit zijn (net als die van een relais). */
    public static final int MAX_NAME = 32;

    /**
     * Net neergezet: dit apparaat ({@code members}: de zenders van een poort, of alleen het blok zelf) in het netwerk van zijn
     * kern, met een standaardnaam ("Gate 3"), tenzij het er al in staat.
     */
    public static void register(ServerPlayer player, List<BlockPos> members, BlockPos pos, String defaultNameKey) {
        Networks.placed(player, player.serverLevel(), pos, members);
    }

    /** Het blok op {@code pos} is weg: zijn regel schuift naar een blok van dezelfde soort ernaast, of verdwijnt. */
    public static void removed(ServerLevel level, BlockPos pos, Block block) {
        Networks.removedPart(level, pos, block);
    }

    /** De naam van dit apparaat in zijn netwerk (van welk blok ervan ook), of "" als het in geen netwerk staat. */
    public static String nameOf(ServerLevel level, List<BlockPos> members) {
        return Networks.nameOf(level, members);
    }

    /** Hetzelfde, in de wereld waar deze speler is (zijn scherm staat bij het apparaat). */
    public static String nameOf(ServerPlayer player, List<BlockPos> members) {
        return Networks.nameOf(player.serverLevel(), members);
    }

    /**
     * Geeft dit apparaat een andere naam in zijn netwerk (en, bij een camera of speaker, ook in het blok zelf). Staat het nog
     * in geen boek, dan komt het erin met deze naam (als het een kern heeft). Geeft false als de naam leeg is, het boek vol is,
     * of deze speler geen namen in dat netwerk mag schrijven (zie Networks.mayName). Een camera of speaker zonder netwerk krijgt
     * de naam alleen in zijn blok.
     */
    public static boolean rename(ServerPlayer player, List<BlockPos> members, BlockPos pos, String name, String defaultNameKey) {
        ServerLevel level = player.serverLevel();
        String clean = ImtRedstone.clean(name, MAX_NAME, "");
        if (clean.isEmpty()) {
            return false;
        }
        SecurityCoreBlockEntity core = Networks.coreOf(level, pos);
        // Hoofdstuk 165a stap 3: in de bouwwereld gaat de naam ook in het blok zelf, zodat hij meegaat in het kamerbestand (op een
        // kavel staat de kern meestal in een andere kamer).
        if (com.senne.imttech.bouwwereld.Bouwwereld.isRoomPlot(level, pos) && player.hasPermissions(2)) {
            Networks.carry(level, members, clean, null);
            if (core != null) {
                Networks.rename(level, members, pos, clean);
            } else {
                Networks.syncBlockName(level, pos, clean);
            }
            return true;
        }
        if (core == null) {
            Networks.syncBlockName(level, pos, clean);
            return level.getBlockEntity(pos) instanceof com.senne.imttech.security.CameraBlockEntity
                    || level.getBlockEntity(pos) instanceof com.senne.imttech.alarm.AlarmSpeakerBlockEntity;
        }
        if (!Networks.mayName(player, core)) {
            return false;
        }
        return Networks.rename(level, members, pos, clean);
    }

    /**
     * Hetzelfde, op de desktop van deze kern (Rename in Devices): wie daar zit, mag namen in dit netwerk schrijven (de
     * desktop kijkt zelf na wat er op die computer of telefoon mag). Het apparaat moet bij deze kern horen.
     */
    public static boolean renameOnDesktop(ServerLevel level, SecurityCoreBlockEntity core, List<BlockPos> members, BlockPos pos,
                                          String name) {
        String clean = ImtRedstone.clean(name, MAX_NAME, "");
        SecurityCoreBlockEntity owner = Networks.coreOf(level, pos);
        if (clean.isEmpty() || owner == null || owner != core) {
            return false;
        }
        return Networks.rename(level, members, pos, clean);
    }
}
