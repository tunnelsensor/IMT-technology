package com.senne.imttech.logic;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.program.Op;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.os.EventLog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Toegangsverzoeken (hoofdstuk 49, 4 november). Jouw wens: "een blok waar de code requests binnenkomen, en dan kun je
 * ze accepteren of weigeren" (zoals in Star Wars: "should I hold them?" "no, leave them to me"). De {@link AuthConsoleBlock}
 * is dat blok: wie erop drukt, vraagt toegang. Het verzoek komt op de desktop (ook via de laptop en de GSM) in de app
 * Requests, met Accept en Deny; na {@code [security] authRequestSeconds} zonder antwoord is het geweigerd. Het antwoord
 * start je diagram: {@code when request("Gate"):} met {@code request.accepted} (en {@code player.name}).
 *
 * De verzoeken staan hier in het geheugen per kern (ze leven maar een halve minuut); de kern zelf doet elke tick
 * {@link #tick} (de tijd, en het oranje lampje van de console blijft branden zolang het verzoek loopt).
 */
public final class AuthRequests {
    private AuthRequests() {}

    /**
     * Eén verzoek: van wie, bij welke console, en sinds wanneer (speltijd). Hoofdstuk 158: {@code consoleDim} is de wereld van
     * de console, en {@code also} de kern waar de console naartoe geforward wordt (of null): het verzoek staat dan ook in
     * diens app Requests, met de naam {@code alias} die de console daar heeft. Het eerste antwoord telt, voor allebei.
     */
    public record Request(int id, UUID player, String playerName, BlockPos console, String consoleName, long since,
                          ResourceKey<Level> consoleDim, net.minecraft.core.@Nullable GlobalPos also, String alias) {}

    /** Per wereld, per kern: de verzoeken die nog op een antwoord wachten. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, List<Request>>> PENDING = new HashMap<>();
    private static int nextId = 1;

    /** Zoveel ticks wacht een verzoek op een antwoord (uit de config). */
    public static int timeoutTicks() {
        return Math.max(20, Math.round(ImtConfig.Security.AUTH_REQUEST_SECONDS * 20));
    }

    private static List<Request> pending(ServerLevel level, BlockPos core) {
        return PENDING.computeIfAbsent(level.dimension(), key -> new HashMap<>()).computeIfAbsent(core.immutable(), key -> new ArrayList<>());
    }

    /**
     * De verzoeken die bij deze kern wachten (de oudste eerst): die van zijn eigen consoles, en (hoofdstuk 158) die van
     * consoles die een andere kern hierheen forwardt.
     */
    public static List<Request> pendingAt(ServerLevel level, SecurityCoreBlockEntity core) {
        List<Request> list = new ArrayList<>(pending(level, core.getBlockPos()));
        net.minecraft.core.GlobalPos here = net.minecraft.core.GlobalPos.of(level.dimension(), core.getBlockPos());
        PENDING.values().forEach(perCore -> perCore.values().forEach(open -> {
            for (Request request : open) {
                if (here.equals(request.also()) && !list.contains(request) && stillForwarded(level, request)) {
                    list.add(request);
                }
            }
        }));
        return list;
    }

    /**
     * Wordt de console van dit verzoek nu nog naar de kern van {@code also} geforward (met een forward die werkt)? Een forward
     * die intussen stopte (een nieuw wachtwoord, Stop, Refuse, een transmitter zonder stroom), stuurt niets meer door
     * (gevonden door de nalezing).
     */
    private static boolean stillForwarded(ServerLevel level, Request request) {
        return request.also() != null && request.also().equals(com.senne.imttech.security.net.Networks.forwardTarget(
                level.getServer(), new com.senne.imttech.security.net.DeviceKey(request.consoleDim(), request.console(), -1)));
    }

    /**
     * Hoort de console van dit verzoek nog bij deze kern? Bij zijn eigen kern altijd. Stond het verzoek bij een kern waar de
     * console naartoe geforward wordt (omdat zijn eigen kern niet draaide), dan alleen zolang die forward werkt (nalezing).
     */
    private static boolean stillHere(ServerLevel level, SecurityCoreBlockEntity core, Request request) {
        net.minecraft.core.GlobalPos here = net.minecraft.core.GlobalPos.of(level.dimension(), core.getBlockPos());
        if (here.equals(com.senne.imttech.security.net.Networks.forwardTarget(level.getServer(),
                new com.senne.imttech.security.net.DeviceKey(request.consoleDim(), request.console(), -1)))) {
            return true;
        }
        if (request.consoleDim() != level.dimension()) {
            return false; // een eigen console staat altijd in de wereld van zijn kern
        }
        return !level.isLoaded(request.console()) || SecurityCores.controllerOf(level, request.console()) == core;
    }

    // ================================================================ Vragen

    /**
     * Iemand drukt op een Auth Console: zijn verzoek gaat naar de kern (als de console stroom, een netwerk en een draaiende
     * server heeft, net als een codepaneel). Eén open verzoek per speler per kern. Geeft true als het verzoek loopt.
     */
    public static boolean ask(ServerLevel level, BlockPos console, ServerPlayer player) {
        if (!(level.getBlockEntity(console) instanceof InputDeviceBlockEntity device)
                || !(level.getBlockState(console).getBlock() instanceof AuthConsoleBlock)
                || com.senne.imttech.weapons.Emp.deadDevice(level, console, player)
                || com.senne.imttech.lan.DevicePower.dead(level, console, player)) {
            return false;
        }
        // Hoofdstuk 158: de kernen die op deze console luisteren (zijn eigen kern, en de kern waar hij naartoe geforward wordt).
        List<LogicEvents.Listener> listeners = LogicEvents.listenersFor(level, console, player);
        if (listeners.isEmpty()) {
            return false;
        }
        SecurityCoreBlockEntity core = listeners.getFirst().core();
        ServerLevel home = listeners.getFirst().level();
        LogicEvents.Listener other = listeners.size() > 1 ? listeners.get(1) : null;
        long now = level.getGameTime();
        for (Request open : pending(home, core.getBlockPos())) {
            if (open.player().equals(player.getUUID())) {
                int left = (int) Math.max(1, (timeoutTicks() - (now - open.since()) + 19) / 20);
                player.displayClientMessage(Component.translatable("auth.imttech.console.waiting", left).withStyle(ChatFormatting.YELLOW), true);
                return false;
            }
        }
        String name = player.getGameProfile().getName();
        Request request = new Request(nextId++, player.getUUID(), name, console.immutable(), listeners.getFirst().name(device), now,
                level.dimension(), other == null ? null
                : net.minecraft.core.GlobalPos.of(other.level().dimension(), other.core().getBlockPos()),
                other == null ? "" : other.name(device));
        pending(home, core.getBlockPos()).add(request);
        InputDeviceBlock.flash(level, console, InputLight.BUSY);
        com.senne.imttech.lan.CableTraffic.signal(level, console, true);
        level.playSound(null, console, ModSounds.IMT_NOTIFY.get(), SoundSource.BLOCKS, 0.7f, 1.0f);
        core.logEvent(EventLog.Type.ENTRY, name + " asked for access at " + listeners.getFirst().name(device),
                listeners.getFirst().name(device), java.util.List.of());
        player.displayClientMessage(Component.translatable("auth.imttech.console.sent", Math.round(ImtConfig.Security.AUTH_REQUEST_SECONDS))
                .withStyle(ChatFormatting.AQUA), true);
        for (LogicEvents.Listener listener : listeners) {
            SecurityCoreBlockEntity each = listener.core();
            String consoleName = listener.name(device);
            if (each != core) {
                each.logEvent(EventLog.Type.ENTRY, name + " asked for access at " + consoleName, consoleName, java.util.List.of());
            }
            each.addMessage(name + " asks for access at " + consoleName, false);
            // De eigenaar hoort het meteen (ook zonder desktop open): in de app Requests kan hij antwoorden.
            ServerPlayer owner = each.ownerId() == null ? null : level.getServer().getPlayerList().getPlayer(each.ownerId());
            if (owner != null && owner != player) {
                owner.displayClientMessage(Component.translatable("auth.imttech.console.owner_notice", name, consoleName,
                        each.hostname()).withStyle(ChatFormatting.AQUA), false);
            }
        }
        return true;
    }

    // ================================================================ Antwoorden

    /** Het antwoord van de desktop (of de laptop, of de GSM): accepteren of weigeren. Geeft false als het verzoek weg is. */
    public static boolean answer(ServerLevel level, SecurityCoreBlockEntity core, int id, boolean accepted, @Nullable ServerPlayer by) {
        List<Request> open = pending(level, core.getBlockPos());
        for (Request request : open) {
            if (request.id() == id) {
                if (!stillHere(level, core, request)) {
                    return false; // een geforwarde console waarvan de forward intussen stopte
                }
                open.remove(request);
                finish(level, core, request, accepted, by == null ? null : by.getGameProfile().getName());
                return true;
            }
        }
        // Hoofdstuk 158: een verzoek van een console die een andere kern hierheen forwardt. Het staat bij die andere kern; het
        // eerste antwoord telt (voor allebei).
        net.minecraft.core.GlobalPos here = net.minecraft.core.GlobalPos.of(level.dimension(), core.getBlockPos());
        for (Map.Entry<ResourceKey<Level>, Map<BlockPos, List<Request>>> perLevel : PENDING.entrySet()) {
            for (Map.Entry<BlockPos, List<Request>> perCore : perLevel.getValue().entrySet()) {
                for (Request request : perCore.getValue()) {
                    if (request.id() != id || !here.equals(request.also()) || !stillForwarded(level, request)) {
                        continue;
                    }
                    ServerLevel homeLevel = level.getServer().getLevel(perLevel.getKey());
                    if (homeLevel == null || !homeLevel.isLoaded(perCore.getKey())
                            || !(homeLevel.getBlockEntity(perCore.getKey()) instanceof SecurityCoreBlockEntity home)) {
                        return false;
                    }
                    perCore.getValue().remove(request);
                    finish(homeLevel, home, request, accepted, by == null ? null : by.getGameProfile().getName());
                    return true;
                }
            }
        }
        return false;
    }

    // ================================================================ Het signaal opvangen (hoofdstuk 173)

    /** Wacht deze speler op een antwoord bij deze console (in deze wereld)? */
    public static boolean hasPending(ServerLevel level, BlockPos console, UUID player) {
        Map<BlockPos, List<Request>> perCore = PENDING.get(level.dimension());
        if (perCore != null) {
            for (List<Request> open : perCore.values()) {
                for (Request request : open) {
                    if (request.player().equals(player) && request.console().equals(console)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Hoofdstuk 173 (jouw wens: "het signaal opvangen"): een hacker ving met de Bypass Kit het antwoord op zijn eigen verzoek
     * bij deze console op. Gelukt = geaccepteerd, mislukt = geweigerd, door "an intercepted signal" (dat staat zo in het
     * logboek). Het diagram ziet het als elk ander antwoord ({@code request.accepted}). Geeft false als er geen verzoek was.
     */
    public static boolean spoof(ServerLevel level, BlockPos console, UUID player, boolean accepted) {
        Map<BlockPos, List<Request>> perCore = PENDING.get(level.dimension());
        if (perCore == null) {
            return false;
        }
        for (Map.Entry<BlockPos, List<Request>> entry : perCore.entrySet()) {
            for (Request request : new ArrayList<>(entry.getValue())) {
                if (!request.player().equals(player) || !request.console().equals(console)) {
                    continue;
                }
                if (!(level.getBlockEntity(entry.getKey()) instanceof SecurityCoreBlockEntity core)) {
                    return false;
                }
                entry.getValue().remove(request);
                finish(level, core, request, accepted, "An intercepted signal");
                return true;
            }
        }
        return false;
    }

    /** Elke tick (vanuit de kern): te lang gewacht = geweigerd; intussen blijft het lampje van de console oranje. */
    public static void tick(ServerLevel level, SecurityCoreBlockEntity core) {
        Map<BlockPos, List<Request>> perCore = PENDING.get(level.dimension());
        List<Request> open = perCore == null ? null : perCore.get(core.getBlockPos());
        if (open == null || open.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        int timeout = timeoutTicks();
        for (Request request : new ArrayList<>(open)) {
            long waited = now - request.since();
            if (waited >= timeout) {
                open.remove(request);
                finish(level, core, request, false, null);
            } else if (waited % 20 == 0) {
                // Hoofdstuk 158: de console staat misschien in een andere wereld dan deze kern (nalezing).
                ServerLevel at = level.getServer().getLevel(request.consoleDim());
                if (at != null && at.isLoaded(request.console())) {
                    InputDeviceBlock.flash(at, request.console(), InputLight.BUSY);
                }
            }
        }
    }

    /**
     * Het verzoek is beantwoord (of de tijd is om): het lampje groen of rood, een regel in het logboek, de vrager hoort
     * het, en je diagram gaat aan het werk met {@code when request("Gate"):} en {@code request.accepted}.
     */
    private static void finish(ServerLevel level, SecurityCoreBlockEntity core, Request request, boolean accepted, @Nullable String by) {
        // Hoofdstuk 158: de console staat misschien in een andere wereld dan deze kern (een geforwarde console).
        ServerLevel at = level.getServer().getLevel(request.consoleDim());
        if (at != null && at.isLoaded(request.console())) {
            InputDeviceBlock.flash(at, request.console(), accepted ? InputLight.OK : InputLight.DENIED);
            com.senne.imttech.lan.CableTraffic.signal(at, request.console(), false);
            at.playSound(null, request.console(), accepted ? ModSounds.IMT_CONFIRM.get() : ModSounds.IMT_DENIED.get(),
                    SoundSource.BLOCKS, 0.8f, 1.0f);
        }
        String verdict = by == null ? "Nobody answered " + request.playerName()
                : by + (accepted ? " accepted " : " denied ") + request.playerName();
        if (!stillHere(level, core, request)) {
            // De forward van deze console naar deze kern stopte intussen: deze kern hoort er niets meer van (nalezing). De vrager
            // hoort dat er geen antwoord kwam.
            ServerPlayer asker = level.getServer().getPlayerList().getPlayer(request.player());
            if (asker != null) {
                asker.displayClientMessage(Component.translatable("auth.imttech.console.no_answer", request.consoleName())
                        .withStyle(ChatFormatting.RED), true);
            }
            return;
        }
        core.logEvent(EventLog.Type.ENTRY, verdict + " at " + request.consoleName(), request.consoleName(), java.util.List.of());
        ServerPlayer asker = level.getServer().getPlayerList().getPlayer(request.player());
        if (asker != null) {
            asker.displayClientMessage(Component.translatable(by == null ? "auth.imttech.console.no_answer"
                    : accepted ? "auth.imttech.console.accepted" : "auth.imttech.console.denied", request.consoleName())
                    .withStyle(accepted ? ChatFormatting.GREEN : ChatFormatting.RED), true);
        }
        boolean trusted = asker != null && SecurityCores.isFriend(level, core, asker);
        boolean owner = asker != null && LogicEvents.isOwner(level, core, asker);
        LogicRunner.Context context = new LogicRunner.Context(Op.REQUEST, request.consoleName(), request.console(), request.player(),
                request.playerName(), trusted, owner, null, false, "").withRequest(accepted)
                .withSourceDim(request.consoleDim() == level.dimension() ? null : request.consoleDim());
        LogicRunner.fire(level, core, Op.REQUEST, request.consoleName(), context);
        // Hoofdstuk 158: ook de kern waar de console naartoe geforward wordt (in zijn eigen wereld, met de naam die hij daar heeft).
        if (request.also() != null && stillForwarded(level, request)) {
            ServerLevel there = level.getServer().getLevel(request.also().dimension());
            if (there != null && there.isLoaded(request.also().pos())
                    && there.getBlockEntity(request.also().pos()) instanceof SecurityCoreBlockEntity receiver && receiver != core) {
                String alias = request.alias().isEmpty() ? request.consoleName() : request.alias();
                receiver.logEvent(EventLog.Type.ENTRY, verdict + " at " + alias, alias, java.util.List.of());
                boolean friend = asker != null && SecurityCores.isFriend(there, receiver, asker);
                boolean boss = asker != null && LogicEvents.isOwner(there, receiver, asker);
                LogicRunner.fire(there, receiver, Op.REQUEST, alias, new LogicRunner.Context(Op.REQUEST, alias, request.console(),
                        request.player(), request.playerName(), friend, boss, null, false, "").withRequest(accepted)
                        .withSourceDim(request.consoleDim() == there.dimension() ? null : request.consoleDim()));
            }
        }
    }

    // ================================================================ Voor de desktop

    /** De open verzoeken van deze kern voor de app Requests: per verzoek het nummer, wie, waar en hoeveel seconden nog. */
    public static ListTag snapshot(ServerLevel level, SecurityCoreBlockEntity core) {
        ListTag list = new ListTag();
        long now = level.getGameTime();
        // Hoofdstuk 158 (nalezing): ook de verzoeken van een console die een andere kern hierheen forwardt (met de naam die hij
        // hier heeft); anders zag deze kern ze nooit in Requests, terwijl de eigenaar hoorde dat hij er kon antwoorden.
        net.minecraft.core.GlobalPos here = net.minecraft.core.GlobalPos.of(level.dimension(), core.getBlockPos());
        for (Request request : pendingAt(level, core)) {
            boolean foreign = here.equals(request.also()) && !pending(level, core.getBlockPos()).contains(request);
            CompoundTag entry = new CompoundTag();
            entry.putInt("id", request.id());
            entry.putString("p", request.playerName());
            entry.putString("d", foreign && !request.alias().isEmpty() ? request.alias() : request.consoleName());
            entry.putInt("s", (int) Math.max(0, (timeoutTicks() - (now - request.since()) + 19) / 20));
            list.add(entry);
        }
        return list;
    }

    public static void clear() {
        PENDING.clear();
    }
}
