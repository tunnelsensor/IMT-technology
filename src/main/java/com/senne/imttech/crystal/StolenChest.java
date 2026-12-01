package com.senne.imttech.crystal;

import com.senne.imttech.config.ImtConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * De ender chest van een ander (hoofdstuk 164, jouw woorden: "als je dan een e-chest opent is dat niet meer de jouwe maar die
 * van die speler"). Zolang je Soul Link loopt, opent elke ender chest die je aanklikt de kist van de speler die je overneemt.
 *
 * <b>Is die speler online</b>, dan kijk je rechtstreeks in zijn kist: wat jij eruit haalt, is bij hem meteen weg. Hij merkt
 * niets (ook niet als hij zelf net in zijn kist kijkt: we raken zijn eigen scherm niet aan).
 *
 * <b>Is hij offline</b> ({@code [crystal] offlineChests}), dan lezen we de kist uit zijn spelersbestand op de server
 * (world/playerdata/nummer.dat, het vakje "EnderItems"). Elke verandering schrijven we meteen terug, op dezelfde veilige
 * manier als Minecraft zelf (eerst een nieuw bestand, dan omwisselen, het oude blijft als .dat_old). Logt hij in terwijl jij
 * erin kijkt, dan gaat jouw scherm op dat moment dicht: zijn spel leest dan het bestand zoals het is, en niets bestaat dubbel.
 *
 * Gaat de overname voorbij, dan gaat de kist dicht (zie SoulLink.end).
 */
public final class StolenChest {
    private StolenChest() {}

    private static final Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    /** Wie nu in de kist van een ander kijkt (de hacker en wat hij ziet). */
    private static final Map<UUID, View> VIEWS = new HashMap<>();
    /** De kisten van spelers die offline zijn en waar nu iemand in kijkt (per speler één, ook met twee kijkers). */
    private static final Map<UUID, OfflineChest> OFFLINE = new HashMap<>();

    // ================================================================ De klik op een ender chest

    /**
     * Rechtsklik op een ender chest tijdens een overname: jouw eigen kist blijft dicht, die van de ander gaat open. Dezelfde
     * regels als Minecraft: sneak met iets in je hand zet dat ding neer, en een dicht blok erbovenop houdt de kist dicht.
     * Alleen op de server (jouw spel denkt dat het je eigen kist is, en krijgt dan het andere scherm).
     */
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        SoulLink.Link link = SoulLink.of(player);
        if (link == null || link.target().equals(player.getUUID())) {
            return; // geen overname, of je nam jezelf over (creative): je eigen kist
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!(level.getBlockState(pos).getBlock() instanceof EnderChestBlock)
                || !(level.getBlockEntity(pos) instanceof EnderChestBlockEntity chest)) {
            return;
        }
        boolean holding = !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty();
        if (player.isSecondaryUseActive() && holding) {
            return;
        }
        BlockPos above = pos.above();
        if (level.getBlockState(above).isRedstoneConductor(level, above)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        open(player, link, chest);
    }

    /** Opent de kist van de speler die {@code hacker} overneemt, bij deze ender chest. Geeft false als dat niet kan. */
    public static boolean open(ServerPlayer hacker, SoulLink.Link link, EnderChestBlockEntity chest) {
        MinecraftServer server = hacker.server;
        OfflineChest offline = null;
        if (server.getPlayerList().getPlayer(link.target()) == null) {
            offline = ImtConfig.Crystal.OFFLINE_CHESTS ? offline(server, link.target()) : null;
            if (offline == null) {
                hacker.displayClientMessage(Component.translatable("crystal.imttech.chest.no_signal", link.targetName())
                        .withStyle(ChatFormatting.RED), true);
                return false;
            }
        }
        View view = new View(hacker, link.target(), chest, offline);
        hacker.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, view),
                Component.translatable("crystal.imttech.chest.title", link.targetName())));
        return hacker.containerMenu instanceof ChestMenu menu && menu.getContainer() == view;
    }

    /** Kijkt deze speler nu in de kist van een ander? (Voor de tests.) */
    public static boolean isViewing(ServerPlayer hacker) {
        return VIEWS.containsKey(hacker.getUUID());
    }

    /** De overname van deze speler is voorbij: zijn kist (van de ander) gaat dicht. */
    static void closeFor(ServerPlayer hacker) {
        View view = VIEWS.get(hacker.getUUID());
        if (view != null) {
            view.closed = true;
            hacker.closeContainer();
        }
    }

    /** Iedereen die in de kist van deze speler kijkt, krijgt zijn scherm nu dicht (hij logt in of uit). */
    private static void closeViewsOf(MinecraftServer server, UUID target) {
        for (View view : List.copyOf(VIEWS.values())) {
            if (view.target.equals(target)) {
                view.closed = true;
                view.hacker.closeContainer();
            }
        }
        OfflineChest offline = OFFLINE.remove(target);
        if (offline != null) {
            offline.dead = true;
        }
    }

    /**
     * De speler gaat weg: wie in zijn kist keek, krijgt zijn scherm dicht VOORDAT Minecraft hem opslaat (dit gebeurt vlak
     * daarvoor). Wat er tot nu toe uit is, is er dus echt uit. Is de hacker zelf degene die weggaat, dan stopt zijn overname.
     */
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            closeViewsOf(player.server, player.getUUID());
            SoulLink.end(player.server, player.getUUID());
            VIEWS.remove(player.getUUID());
        }
    }

    /**
     * De speler logt in en Minecraft heeft net zijn bestand gelezen: wie in zijn (offline) kist keek, krijgt zijn scherm nu
     * dicht. Elke verandering stond al in het bestand, dus zijn spel heeft de kist zoals hij is.
     */
    public static void onLoad(PlayerEvent.LoadFromFile event) {
        if (event.getEntity() instanceof ServerPlayer player && OFFLINE.containsKey(player.getUUID())) {
            closeViewsOf(player.server, player.getUUID());
        }
    }

    /** Alles vergeten (de server stopt). */
    public static void clear() {
        VIEWS.clear();
        OFFLINE.clear();
    }

    // ================================================================ Wat de hacker ziet

    /**
     * De kist zoals de hacker hem ziet: 27 vakjes die rechtstreeks die van de ander zijn. Online zoeken we zijn kist elke keer
     * opnieuw op (na respawnen heeft een speler een nieuw lichaam in het spel); offline is het de kist uit zijn bestand.
     */
    private static final class View implements Container {
        private final ServerPlayer hacker;
        private final UUID target;
        private final EnderChestBlockEntity chest;
        private final @Nullable OfflineChest offline;
        private boolean closed;

        View(ServerPlayer hacker, UUID target, EnderChestBlockEntity chest, @Nullable OfflineChest offline) {
            this.hacker = hacker;
            this.target = target;
            this.chest = chest;
            this.offline = offline;
        }

        /** De echte kist, of null als hij er niet meer bij kan (de ander ging weg of kwam net online). */
        private @Nullable Container inner() {
            if (closed) {
                return null;
            }
            if (offline != null) {
                return offline.dead ? null : offline;
            }
            ServerPlayer player = hacker.server.getPlayerList().getPlayer(target);
            return player == null ? null : player.getEnderChestInventory();
        }

        @Override
        public int getContainerSize() {
            return 27;
        }

        @Override
        public boolean isEmpty() {
            Container inner = inner();
            return inner == null || inner.isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            Container inner = inner();
            return inner == null ? ItemStack.EMPTY : inner.getItem(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            Container inner = inner();
            return inner == null ? ItemStack.EMPTY : inner.removeItem(slot, amount);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            Container inner = inner();
            return inner == null ? ItemStack.EMPTY : inner.removeItemNoUpdate(slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            Container inner = inner();
            if (inner != null) {
                inner.setItem(slot, stack);
            } else if (!stack.isEmpty()) {
                // De kist is net weg: wat de hacker er nog in wou leggen, krijgt hij terug (nooit iets kwijt).
                if (!hacker.getInventory().add(stack)) {
                    hacker.drop(stack, false);
                }
            }
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return inner() != null;
        }

        @Override
        public void setChanged() {
            Container inner = inner();
            if (inner != null) {
                inner.setChanged();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            SoulLink.Link link = SoulLink.of(player);
            return inner() != null && link != null && link.target().equals(target) && chest.stillValid(player);
        }

        /** Het deksel van de kist waar je bij staat gaat open (voor iedereen te zien), zoals bij je eigen kist. */
        @Override
        public void startOpen(Player player) {
            VIEWS.put(player.getUUID(), this);
            if (offline != null) {
                offline.viewers++;
            }
            PlayerEnderChestContainer own = player.getEnderChestInventory();
            own.setActiveChest(chest);
            own.startOpen(player);
        }

        @Override
        public void stopOpen(Player player) {
            VIEWS.remove(player.getUUID(), this);
            player.getEnderChestInventory().stopOpen(player);
            if (offline != null && --offline.viewers <= 0) {
                OFFLINE.remove(target, offline);
            }
        }

        @Override
        public void clearContent() {
            Container inner = inner();
            if (inner != null) {
                inner.clearContent();
            }
        }
    }

    // ================================================================ Een speler die offline is

    /** De kist van deze speler uit zijn bestand, of null als hij geen bestand heeft (nooit op deze server geweest) of het niet leest. */
    private static @Nullable OfflineChest offline(MinecraftServer server, UUID target) {
        OfflineChest open = OFFLINE.get(target);
        if (open != null && !open.dead) {
            return open;
        }
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(target + ".dat");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            // Een bestand van een oudere Minecraft eerst bijwerken, zoals Minecraft zelf doet bij het inloggen.
            int version = NbtUtils.getDataVersion(root, -1);
            root = DataFixTypes.PLAYER.updateToCurrentVersion(server.getFixerUpper(), root, version);
            NbtUtils.addCurrentDataVersion(root);
            OfflineChest chest = new OfflineChest(server, target, file, root);
            OFFLINE.put(target, chest);
            return chest;
        } catch (Exception e) {
            LOGGER.warn("Could not read the ender chest of offline player {}", target, e);
            return null;
        }
    }

    /**
     * De ender chest van een speler die offline is. Elke verandering gaat meteen het bestand in ({@link #setChanged}): zo
     * klopt het bestand altijd op het moment dat de speler inlogt, en hoeven we niets te onthouden.
     */
    private static final class OfflineChest extends PlayerEnderChestContainer {
        private final MinecraftServer server;
        private final UUID target;
        private final Path file;
        private final CompoundTag root;
        private boolean loading = true;
        private boolean dead;
        private int viewers;

        OfflineChest(MinecraftServer server, UUID target, Path file, CompoundTag root) {
            this.server = server;
            this.target = target;
            this.file = file;
            this.root = root;
            if (root.contains("EnderItems", Tag.TAG_LIST)) {
                fromTag(root.getList("EnderItems", Tag.TAG_COMPOUND), server.registryAccess());
            }
            loading = false;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (loading || dead) {
                return;
            }
            // Is hij intussen toch online (dat hoort onLoad al gezien te hebben), dan schrijven we nooit over zijn bestand heen.
            if (server.getPlayerList().getPlayer(target) != null) {
                dead = true;
                return;
            }
            try {
                root.put("EnderItems", createTag(server.registryAccess()));
                Path dir = file.getParent();
                Path fresh = Files.createTempFile(dir, target + "-", ".dat");
                NbtIo.writeCompressed(root, fresh);
                Util.safeReplaceFile(file, fresh, dir.resolve(target + ".dat_old"));
            } catch (Exception e) {
                LOGGER.warn("Could not save the ender chest of offline player {}", target, e);
            }
        }
    }

    /** De spelers die nu in een kist van een ander kijken (voor de tests). */
    public static List<UUID> viewers() {
        return new ArrayList<>(VIEWS.keySet());
    }
}
