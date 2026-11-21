package com.senne.imttech.security.net;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: de app Groups op de desktop van een kern (14 oktober: "deze groepen configureer je in de desktop"). Sinds dit
 * hoofdstuk zijn het de apparaten en groepen van het netwerk van DEZE kern (zijn netwerkboek), niet meer je eigen lijst: wie
 * aan de desktop zit, ziet en verandert wat iedereen op dat netwerk ziet (je bril, je diagrammen).
 *
 * Wat de app kan (de opdrachten komen van het scherm, zie SecurityOs.handleAction):
 * <ul>
 *   <li>{@code grp_new}: een nieuwe groep, in een groep of bovenaan;</li>
 *   <li>{@code grp_parent}: een groep in een andere groep zetten (geen rondjes);</li>
 *   <li>{@code grp_rename}: een groep een andere naam geven;</li>
 *   <li>{@code grp_delete}: een groep weggooien (wat erin zat, schuift een laag omhoog);</li>
 *   <li>{@code grp_dev}: een apparaat een andere naam geven en/of in een groep zetten. Een apparaat dat een andere kern
 *       hierheen forwardt, krijgt hier een bijnaam (op zijn eigen kern heet het zoals daar) en een groep van dit netwerk.</li>
 * </ul>
 * Alleen op de kern zelf en met de laptop (niet op een Computer of telefoon, zie DesktopRights).
 */
public final class GroupsDesktop {
    private GroupsDesktop() {}

    /** Het antwoord voor op de desktop: een zin, en of het een fout is. */
    public record Result(String text, boolean error) {
        static Result ok(String text) {
            return new Result(text, false);
        }

        static Result fail(String text) {
            return new Result(text, true);
        }
    }

    public static Result handle(ServerPlayer player, SecurityCoreBlockEntity core, String op, CompoundTag args) {
        UUID system = core.systemId();
        if (system == null) {
            return Result.fail("This system is still starting");
        }
        ServerLevel level = player.serverLevel();
        NetworkBooks books = NetworkBooks.get(level.getServer());
        ImtRelays tree = books.bookOf(system).devices();
        int maxName = Math.round(ImtConfig.Relays.MAX_NAME);
        return switch (op) {
            case "grp_new" -> {
                String group = ImtRedstone.clean(args.getString("name"), maxName, "");
                String parent = args.getString("parent");
                if (group.isEmpty()) {
                    yield Result.fail("Type a name for the group");
                }
                if (tree.hasGroup(group)) {
                    yield Result.fail("There is already a group called '" + tree.spelling(group) + "'");
                }
                if (tree.groups().size() >= Math.round(ImtConfig.Relays.MAX_GROUPS)) {
                    yield Result.fail("This network has the most groups it can have (" + Math.round(ImtConfig.Relays.MAX_GROUPS) + ")");
                }
                books.setTree(system, tree.withGroup(group, parent));
                yield Result.ok("Group '" + group + "' created" + (tree.hasGroup(parent) ? " in '" + tree.spelling(parent) + "'" : ""));
            }
            case "grp_parent" -> {
                String group = args.getString("group");
                String parent = args.getString("parent");
                if (!tree.hasGroup(group) || !parent.isEmpty() && !tree.hasGroup(parent)) {
                    yield Result.fail("That group does not exist anymore");
                }
                if (tree.wouldLoop(group, parent)) {
                    yield Result.fail("'" + tree.spelling(group) + "' can't go inside '" + tree.spelling(parent) + "': that would make a loop");
                }
                books.setTree(system, tree.withParent(group, parent));
                yield Result.ok("'" + tree.spelling(group) + "' is now in " + (parent.isEmpty() ? "no group" : "'" + tree.spelling(parent) + "'"));
            }
            case "grp_rename" -> {
                String group = args.getString("group");
                String fresh = ImtRedstone.clean(args.getString("name"), maxName, "");
                if (!tree.hasGroup(group) || fresh.isEmpty()) {
                    yield Result.fail("That group does not exist anymore");
                }
                if (tree.hasGroup(fresh) && !fresh.equalsIgnoreCase(group)) {
                    yield Result.fail("There is already a group called '" + tree.spelling(fresh) + "'");
                }
                String old = tree.spelling(group);
                books.setTree(system, tree.renameGroup(group, fresh));
                books.renameForeignGroup(system, group, fresh);
                yield Result.ok("Group '" + old + "' is now called '" + fresh + "'");
            }
            case "grp_delete" -> {
                String group = args.getString("group");
                if (!tree.hasGroup(group)) {
                    yield Result.fail("That group does not exist anymore");
                }
                String parent = tree.parentOf(group);
                books.setTree(system, tree.withoutGroup(group));
                books.renameForeignGroup(system, group, parent);
                yield Result.ok("Deleted '" + tree.spelling(group) + "'" + (parent.isEmpty() ? "" : ", its contents are now in '" + parent + "'"));
            }
            case "grp_dev" -> device(level, core, books, system, args);
            default -> Result.fail("");
        };
    }

    /** Een apparaat een andere naam geven en/of in een groep zetten ("name" en "group" in de argumenten, als ze er zijn). */
    private static Result device(ServerLevel level, SecurityCoreBlockEntity core, NetworkBooks books, UUID system, CompoundTag args) {
        DeviceKey key = DeviceKey.load(args);
        String via = args.getString("via");
        if (key == null) {
            return Result.fail("");
        }
        ImtRelays tree = books.bookOf(system).devices();
        String group = args.contains("group") ? args.getString("group") : null;
        if (group != null && !group.isEmpty() && !tree.hasGroup(group)) {
            return Result.fail("That group does not exist anymore");
        }
        String name = args.contains("name") ? ImtRedstone.clean(args.getString("name"), com.senne.imttech.redstone.DeviceNames.MAX_NAME, "") : null;
        if (via.isEmpty()) {
            NetworkBook book = books.book(system);
            Relay relay = book == null ? null : book.entry(key);
            if (relay == null) {
                return Result.fail("That device is not on this network anymore");
            }
            if (name != null && !name.isEmpty() && !name.equals(relay.name())) {
                books.rename(system, key, name);
                ServerLevel there = level.getServer().getLevel(key.dimension());
                if (there != null) {
                    Networks.syncBlockName(there, key.pos(), name);
                }
            }
            if (group != null) {
                books.setGroup(system, key, group);
            }
            return Result.ok(describe(name != null ? name : relay.name(), group));
        }
        // Een apparaat dat een andere kern hierheen forwardt: een bijnaam en een groep van dit netwerk.
        Relay incoming = findIncoming(level, core, key);
        if (incoming == null) {
            return Result.fail("That device is not forwarded to this network anymore");
        }
        if (name != null) {
            String original = sourceName(level, key);
            books.setForeignName(system, key, name.equals(original) ? "" : name);
        }
        if (group != null) {
            books.setForeignGroup(system, key, group);
        }
        return Result.ok(describe(name != null && !name.isEmpty() ? name : incoming.name(), group));
    }

    private static String describe(String name, @Nullable String group) {
        if (group == null) {
            return "Renamed to '" + name + "'";
        }
        return "'" + name + "' is now in " + (group.isEmpty() ? "no group" : "'" + group + "'");
    }

    /** De regel van een apparaat dat een andere kern nu (met een forward die werkt) naar deze kern forwardt, of null. */
    private static @Nullable Relay findIncoming(ServerLevel level, SecurityCoreBlockEntity core, DeviceKey key) {
        for (Relay relay : Networks.effective(level.getServer(), core.systemId(), core.ip()).relays()) {
            if (relay.forwarded() && key.matches(relay)) {
                return relay;
            }
        }
        return null;
    }

    /** Hoe het geforwarde apparaat op zijn eigen kern heet. */
    private static String sourceName(ServerLevel level, DeviceKey key) {
        NetworkBooks books = NetworkBooks.get(level.getServer());
        NetworkBook book = books.book(books.ownerOf(key));
        Relay entry = book == null ? null : book.entry(key);
        return entry == null ? "" : entry.name();
    }

    /**
     * Wat het scherm van de app Groups nodig heeft: de apparaten van dit netwerk (eigen en geforward) met de groepenboom, als
     * NBT. Met een "rev" (een vingerafdruk): de desktop stuurt het alleen opnieuw als het veranderde.
     */
    public static CompoundTag snapshot(ServerLevel level, SecurityCoreBlockEntity core) {
        CompoundTag tag = new CompoundTag();
        if (core.systemId() == null) {
            return tag;
        }
        ImtRelays list = Networks.effective(level.getServer(), core.systemId(), core.ip());
        if (list.relays().size() > NetworkView.MAX_ENTRIES) {
            list = new ImtRelays(list.relays().subList(0, NetworkView.MAX_ENTRIES), list.groupParents());
        }
        tag.putInt("rev", list.hashCode());
        tag.putString("host", core.hostname());
        ImtRelays.CODEC.codec().encodeStart(NbtOps.INSTANCE, list).result().ifPresent(nbt -> tag.put("list", nbt));
        return tag;
    }
}
