package com.senne.imttech.security;

import com.senne.imttech.ImtTech;
import com.senne.imttech.security.zone.ZoneData;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Wie mag een apparaat in een basis instellen? Eén regel voor de laserzender (zijn instelscherm) en de
 * keycardlezer en het codepaneel (hun naam), allemaal van 13 oktober: "enkel de persoon die het heeft geplaatst (of trusted
 * players in zone)" en "dit kan enkel de owner doen of trusted players in zone".
 * <ul>
 *   <li>Wie het apparaat neerzette.</li>
 *   <li>Wie vertrouwd is in de basis waar het staat: de eigenaar van de beveiligingskern, zijn team en de
 *       spelers die hij vertrouwt (Access op de desktop). Dat geldt in zijn zone én in de rest van het
 *       gebied van de kern (daar lopen die spelers ook gewoon door een laserwand).</li>
 *   <li>Een apparaat van niemand (neergezet vóór 13 oktober) wordt van wie het als eerste opent, net als
 *       een oud relais. Behalve in iemands basis (dan alleen de vertrouwde spelers daar) en in een gebouw
 *       van deze mod (de Biebia's Industries Tower, de Biebia's Industries-bunker): dat kun je niet zomaar overnemen.</li>
 * </ul>
 * Geen uitzondering voor creative.
 */
public final class BaseTrust {
    private BaseTrust() {}

    /** Een apparaat dat onthoudt wie het neerzette (de blok-entiteit van de laserzender, de laserbrug, de lezer of het paneel). */
    public interface Placed {
        /** Wie het neerzette, of null (van vóór 13 oktober, of uit een gebouw). */
        @Nullable UUID owner();

        /** De naam van wie het neerzette (leeg als niemand). */
        String ownerName();

        void setOwner(ServerPlayer player);

        BlockPos getBlockPos();
    }

    /**
     * Mag deze speler het apparaat instellen? Is het nog van niemand en staat het niet in iemands basis of in
     * een gebouw, dan wordt het meteen van deze speler (zie de uitleg bovenaan).
     */
    public static boolean mayEdit(ServerPlayer player, Placed device) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = device.getBlockPos();
        // Tijdens een oefening (hoofdstuk 27) is de trainee een indringer: ook wat hij zelf neerzette, stelt hij niet in.
        if (com.senne.imttech.training.Training.isDrillTraineeAt(level, pos, player.getUUID())) {
            return false;
        }
        if (com.senne.imttech.crystal.SoulLink.is(player, device.owner()) || trustedHere(level, pos, player)) {
            return true;
        }
        // De bouwwereld: wie daar met cheats in creative bouwt, stelt elk apparaat op een kavel in (naam, kleur, ...), ook als het
        // in een gebouw of van een ander staat; het wordt van niemand.
        if (com.senne.imttech.bouwwereld.Bouwwereld.mayNameDevices(player, pos)) {
            return true;
        }
        if (device.owner() == null && baseOwnerAt(level, pos) == null && !inBuilding(level, pos)) {
            device.setOwner(player);
            return true;
        }
        return false;
    }

    /**
     * Zou deze speler het apparaat mogen instellen ({@link #mayEdit}), zonder dat er iets verandert? {@link #mayEdit}
     * maakt een apparaat van niemand meteen van wie het opent; dat hoort alleen als je er zelf bij staat. Wie van een
     * afstand iets vraagt (een Router die de apparaten in zijn buurt verbindt, hoofdstuk 112), gebruikt deze: een
     * apparaat van niemand mag dan wel, maar blijft van niemand. (Gevonden door de nalezing: een router neerzetten nam
     * anders relais en apparaten zonder eigenaar tot 32 blokken ver over.)
     */
    public static boolean wouldAllow(ServerPlayer player, Placed device) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = device.getBlockPos();
        if (com.senne.imttech.training.Training.isDrillTraineeAt(level, pos, player.getUUID())) {
            return false;
        }
        if (com.senne.imttech.crystal.SoulLink.is(player, device.owner()) || trustedHere(level, pos, player)) {
            return true;
        }
        return device.owner() == null && baseOwnerAt(level, pos) == null && !inBuilding(level, pos);
    }

    /**
     * Van wie het apparaat is, voor de melding als je het niet mag instellen: wie het neerzette, anders de
     * eigenaar van de basis waar het staat. Leeg als het van niemand is (dan zit het op slot).
     */
    public static String belongsTo(ServerLevel level, Placed device) {
        if (device.owner() != null) {
            return device.ownerName();
        }
        String base = baseOwnerAt(level, device.getBlockPos());
        return base == null ? "" : base;
    }

    /** Is deze speler vertrouwd in de basis waar deze plek in ligt (zijn zone, of het gebied van zijn kern)? */
    public static boolean trustedHere(ServerLevel level, BlockPos pos, Player player) {
        ZoneData.Zone zone = ZoneData.get(level).at(level.dimension(), pos);
        if (zone != null && zone.isBuilder(level, player)) {
            return true;
        }
        SecurityCoreBlockEntity core = SecurityCores.coreAt(level, pos);
        return core != null && SecurityCores.isFriend(level, core, player);
    }

    /**
     * Zoals {@link #trustedHere(ServerLevel, BlockPos, Player)}, op nummer en naam: de speler hoeft niet online te zijn.
     * Voor de regels van het opslagsysteem (hoofdstuk 113): wie iets bestelde bij een Storage Interface, de eigenaar van
     * de interface, van een Chest Sensor of van een RC Car. Null = niemand.
     */
    public static boolean trustedHere(ServerLevel level, BlockPos pos, @Nullable UUID id, String name) {
        if (id == null) {
            return false;
        }
        ZoneData.Zone zone = ZoneData.get(level).at(level.dimension(), pos);
        if (zone != null && zone.isBuilder(level, id, name)) {
            return true;
        }
        SecurityCoreBlockEntity core = SecurityCores.coreAt(level, pos);
        if (core == null || core.ownerId() == null
                || com.senne.imttech.training.Training.isDrillTrainee(level, core.getBlockPos(), id)) {
            return false;
        }
        return core.ownerId().equals(id) || core.isTrusted(id) || TeamFriends.allied(level, core.ownerName(), name);
    }

    /** Zoals {@link #wouldAllow(ServerPlayer, Placed)}, op nummer en naam (zie hierboven): er verandert niets. */
    public static boolean wouldAllow(ServerLevel level, Placed device, @Nullable UUID id, String name) {
        BlockPos pos = device.getBlockPos();
        if (id != null && com.senne.imttech.training.Training.isDrillTraineeAt(level, pos, id)) {
            return false;
        }
        if (id != null && id.equals(device.owner()) || trustedHere(level, pos, id, name)) {
            return true;
        }
        return device.owner() == null && baseOwnerAt(level, pos) == null && !inBuilding(level, pos);
    }

    /** De naam van de basis waar deze plek in ligt ("" als die van niemand is), of null als hij nergens in ligt. */
    public static @Nullable String baseOwnerAt(ServerLevel level, BlockPos pos) {
        ZoneData.Zone zone = ZoneData.get(level).at(level.dimension(), pos);
        if (zone != null) {
            return zone.ownerName();
        }
        SecurityCoreBlockEntity core = SecurityCores.coreAt(level, pos);
        if (core != null) {
            return core.ownerId() == null ? "" : core.ownerName();
        }
        return null;
    }

    /** Ligt deze plek in een gebouw van deze mod (de Biebia's Industries Tower, de Biebia's Industries-bunker...)? */
    public static boolean inBuilding(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, holder -> holder.unwrapKey()
                .map(key -> key.location().getNamespace().equals(ImtTech.MODID)).orElse(false)).isValid();
    }
}
