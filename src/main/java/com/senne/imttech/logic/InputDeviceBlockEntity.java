package com.senne.imttech.logic;

import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.security.BaseTrust;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * De "binnenkant" van een keycardlezer of codepaneel: zijn naam ("Lab door"), en wie hem neerzette. Met die
 * naam noem je hem in je diagram: {@code when keycard("Lab door"):}.
 *
 * De naam komt uit een aambeeld, of krijgt hij bij het neerzetten ("Reader 2"); je verandert hem in
 * de app Logic of Devices op de desktop, of met sneak + rechtsklik (13 oktober, zie InputDevices). Breek je
 * hem af, dan houdt het item de naam (zoals een camera).
 *
 * Wie hem neerzette (13 oktober) bepaalt mee wie hem zo mag hernoemen (zie security/BaseTrust). Een lezer of
 * paneel van vóór die dag heeft nog geen eigenaar.
 */
public class InputDeviceBlockEntity extends BlockEntity implements BaseTrust.Placed, com.senne.imttech.lan.NamedDevice {
    /** Zo lang mag de naam hooguit zijn. */
    public static final int MAX_NAME = 24;

    private String name = "";
    private @Nullable UUID owner;
    private String ownerName = "";

    // Hoofdstuk 163: de code die nu op een codepaneel ingetikt wordt (zie CodePanelBlock). Alleen in het geheugen, nooit
    // bewaard, en de cijfers zelf alleen op de server.
    /** Op de server: de cijfers tot nu toe. In het spel van een speler altijd leeg. */
    private String typed = "";
    /** Hoeveel cijfers er staan (op de server en, via een blokbericht, in het spel van wie in de buurt is). */
    private int typedCount;
    /** De toets die het laatst ingedrukt werd (alleen in het spel van een speler: hij licht even op), of -1. */
    private int lastKey = -1;
    /** Wanneer de laatste toets ingedrukt werd (speltijd van deze kant); -1 = nog nooit. */
    private long lastKeyTime = -1;

    public InputDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INPUT_DEVICE.get(), pos, state);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void setName(String name) {
        this.name = cleanName(name);
        setChanged();
    }

    @Override
    public @Nullable UUID owner() {
        return owner;
    }

    @Override
    public String ownerName() {
        return ownerName;
    }

    @Override
    public void setOwner(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    // ================================================================ Het codepaneel (hoofdstuk 163)

    /** Op de server: de cijfers die nu op dit paneel staan ("" als er te lang niets bijkwam, zie CodePanelBlock.timeoutTicks). */
    public String typedCode(long now) {
        if (lastKeyTime < 0 || now - lastKeyTime > CodePanelBlock.timeoutTicks()) {
            typed = "";
            typedCount = 0;
        }
        return typed;
    }

    /** Op de server: dit staat er nu, en er werd net een toets ingedrukt. */
    public void setTypedCode(String code, long now) {
        typed = code;
        typedCount = code.length();
        lastKeyTime = now;
    }

    /** Hoeveel sterretjes het schermpje van het paneel nu toont (0 als er te lang niets bijkwam). */
    public int shownDigits(long now) {
        return lastKeyTime < 0 || now - lastKeyTime > CodePanelBlock.timeoutTicks() ? 0 : typedCount;
    }

    /** De toets die nu nog oplicht (in het spel van een speler: {@code ticks} lang na het indrukken), of -1. */
    public int litKey(long now, int ticks) {
        return lastKey >= 0 && lastKeyTime >= 0 && now - lastKeyTime < ticks ? lastKey : -1;
    }

    /**
     * Het blokbericht van CodePanelBlock.press: welke toets, en hoeveel cijfers er nu staan. Op de server zeggen we alleen
     * "ja, stuur het door"; in het spel van een speler onthouden we het voor de tekenaar (client/CodePanelRenderer).
     */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != CodePanelBlock.EVENT_KEY) {
            return super.triggerEvent(id, param);
        }
        if (level != null && level.isClientSide) {
            lastKey = param & 15;
            typedCount = param >> 4;
            lastKeyTime = level.getGameTime();
        }
        return true;
    }

    /** Een naam zonder rare tekens of kleurcodes, zonder spaties eromheen, en niet te lang. */
    public static String cleanName(String name) {
        StringBuilder clean = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (c >= ' ' && c != 127 && c != '§' && c != '"' && c != '\\') {
                clean.append(c);
            }
        }
        String result = clean.toString().strip();
        return result.length() > MAX_NAME ? result.substring(0, MAX_NAME).strip() : result;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Name", name);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        name = tag.getString("Name");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        // Alleen voor de animaties van How it works (die vullen een block entity met gegevens in plaats van blokberichten):
        // zoveel cijfers staan er nu op het codepaneel, en deze toets werd net ingedrukt. Een echt paneel bewaart dit nooit.
        if (tag.contains("ShownDigits")) {
            typedCount = tag.getInt("ShownDigits");
            lastKey = tag.contains("LitKey") ? tag.getInt("LitKey") : -1;
            lastKeyTime = level == null ? 0 : level.getGameTime();
        }
    }

    /** Breek je hem af, dan krijgt het item zijn naam mee (zie de loot table: copy_components). */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!name.isEmpty()) {
            components.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Name");
    }
}
