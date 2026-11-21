package com.senne.imttech.client;

import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.network.RelayActionPayload;
import com.senne.imttech.network.RelayEditPayload;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.DeviceNames;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.redstone.RelayBlock;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.security.net.DeviceKey;
import com.senne.imttech.security.net.NetworkView;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Eén apparaat een naam geven, en (een relais) omkeren en testen.
 *
 * Dit scherm opent op twee manieren:
 * <ul>
 *   <li><b>Bij het relais</b>: rechtsklik op een I.M.T-relais dat van jou is (ook zonder bril, sinds 13 oktober). De server
 *       stuurt mee hoe het heet, in welke groep het zit en bij welk netwerk het hoort (sinds hoofdstuk 158 staan de namen op
 *       de kern). Pulse en Invert werken hier ook zonder bril en zonder netwerk: je staat ernaast.</li>
 *   <li><b>Vanuit je lijst</b> (Edit in het redstone-scherm van je bril): een apparaat van het netwerk van je bril. Pulse gaat
 *       dan via je bril; een apparaat dat een andere kern hierheen forwardt, krijgt hier een bijnaam (op zijn eigen kern heet
 *       het nog zoals daar).</li>
 * </ul>
 * <b>Group</b>: waar het nu in zit ("base › restricted › security room", of "No group"). Alleen om te lezen: een groep kies je
 * in de app Groups op de desktop van de kern (16 oktober). <b>Network</b> (hoofdstuk 112): hangt het relais aan een netwerk?
 */
public class RelayEditScreen extends Screen {
    private static final int PANEL_W = 260;
    private static final int PANEL_H = 174;

    /** Geopend bij het relais: wat de server erover zei. Null = geopend vanuit je lijst. */
    private final @Nullable RelayEditPayload atBlock;
    /** Geopend vanuit je lijst: welk apparaat (en van welke kern, "" = van het netwerk zelf). */
    private final @Nullable DeviceKey key;
    private final String via;
    private EditBox nameBox;
    private @Nullable Button invertButton;
    private int left;
    private int top;

    /** Bij het relais (de server stuurde wat erbij hoort). */
    public RelayEditScreen(RelayEditPayload payload) {
        super(Component.translatable("screen.imttech.relay_edit"));
        this.atBlock = payload;
        this.key = null;
        this.via = "";
    }

    /**
     * Voor de rondleidingen: het scherm van het apparaat op deze plek uit wat je bril van zijn netwerk ziet, of (staat het daar
     * niet in) een leeg scherm bij die plek.
     */
    public static RelayEditScreen ofViewAt(BlockPos pos) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            for (Relay relay : player.getData(ModAttachments.NETWORK_VIEW).list().relays()) {
                if (relay.pos().equals(pos) && !relay.forwarded()) {
                    return new RelayEditScreen(relay);
                }
            }
        }
        return new RelayEditScreen(new RelayEditPayload(pos, "", "", "", RelayEditPayload.UNKNOWN, false));
    }

    /** Vanuit je lijst: dit apparaat uit wat je bril van zijn netwerk ziet. */
    public RelayEditScreen(Relay entry) {
        super(Component.translatable("screen.imttech.relay_edit"));
        this.atBlock = null;
        this.key = DeviceKey.of(entry);
        this.via = entry.via();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static NetworkView view() {
        var player = Minecraft.getInstance().player;
        return player == null ? NetworkView.EMPTY : player.getData(ModAttachments.NETWORK_VIEW);
    }

    /** Vanuit je lijst: de regel zoals je bril hem nu ziet (of null: weg uit je netwerk). */
    private @Nullable Relay entry() {
        if (key == null) {
            return null;
        }
        for (Relay relay : view().list().relays()) {
            if (key.matches(relay) && relay.via().equals(via)) {
                return relay;
            }
        }
        return null;
    }

    private BlockPos pos() {
        if (atBlock != null) {
            return atBlock.pos();
        }
        return key == null ? BlockPos.ZERO : key.pos();
    }

    private String currentName() {
        if (atBlock != null) {
            return atBlock.name();
        }
        Relay relay = entry();
        return relay == null ? "" : relay.name();
    }

    /** Mag je de naam hier veranderen? Bij het relais zegt de server het; vanuit je lijst mag het (je bril is verbonden). */
    private boolean mayRename() {
        return atBlock != null ? atBlock.mayRename() : entry() != null;
    }

    /** Het blok van dit relais zoals jouw spel het ziet, of null (te ver weg, of geen echt relais). Alleen bij het relais. */
    private @Nullable BlockState relayBlock() {
        Minecraft mc = Minecraft.getInstance();
        if (atBlock == null || mc.level == null || !mc.level.hasChunkAt(atBlock.pos())) {
            return null;
        }
        BlockState state = mc.level.getBlockState(atBlock.pos());
        return state.getBlock() instanceof RelayBlock ? state : null;
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = Math.max(8, (height - PANEL_H) / 2);

        String typed = nameBox == null ? null : nameBox.getValue(); // blijft staan als het venster van grootte verandert
        nameBox = new EditBox(font, left + 10, top + 34, PANEL_W - 20, 18, Component.translatable("screen.imttech.relay_edit.name"));
        nameBox.setMaxLength(DeviceNames.MAX_NAME);
        nameBox.setValue(typed != null ? typed : currentName());
        nameBox.setHint(Component.translatable("screen.imttech.relay_edit.name_hint"));
        nameBox.setEditable(mayRename());
        addRenderableWidget(nameBox);

        // Omkeren: alleen bij een echt relais waar je naast staat.
        invertButton = null;
        if (relayBlock() != null) {
            invertButton = Button.builder(invertLabel(), button -> PacketDistributor.sendToServer(local(RelayActionPayload.Op.LOCAL_INVERT)))
                    .bounds(left + 10, top + 120, PANEL_W - 20, 20)
                    .tooltip(Tooltip.create(Component.translatable("screen.imttech.relay_edit.invert.tip")))
                    .build();
            addRenderableWidget(invertButton);
        }

        int buttons = top + 146;
        Button save = Button.builder(Component.translatable("screen.imttech.relay_edit.save"), button -> save())
                .bounds(left + 10, buttons, 100, 20).build();
        save.active = mayRename();
        addRenderableWidget(save);
        // Even testen of het werkt: een korte puls (bij het relais zonder bril, vanuit je lijst via je bril).
        addRenderableWidget(Button.builder(Component.translatable("screen.imttech.relays.pulse"), button -> pulse())
                .bounds(left + 116, buttons, 60, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(left + 180, buttons, 70, 20).build());
        setInitialFocus(nameBox);
    }

    private RelayActionPayload local(RelayActionPayload.Op op) {
        Minecraft mc = Minecraft.getInstance();
        return RelayActionPayload.local(op, mc.level == null ? net.minecraft.world.level.Level.OVERWORLD : mc.level.dimension(),
                pos(), nameBox == null ? "" : nameBox.getValue());
    }

    private void pulse() {
        if (atBlock != null) {
            PacketDistributor.sendToServer(local(RelayActionPayload.Op.LOCAL_PULSE));
        } else if (key != null) {
            PacketDistributor.sendToServer(RelayActionPayload.switchOne(key, via, ImtRedstone.Op.PULSE));
        }
    }

    /** De groep van dit apparaat: "base › restricted › security room", of "No group". */
    private String groupText() {
        String group;
        if (atBlock != null) {
            group = atBlock.group();
        } else {
            Relay relay = entry();
            List<String> path = relay == null || !relay.hasGroup() ? List.of() : view().list().pathOf(relay.group());
            group = String.join(" › ", path);
        }
        return group.isEmpty() ? Component.translatable("screen.imttech.relay_edit.no_group").getString() : group;
    }

    /** "Invert: OFF" of "Invert: ON", zoals het blok nu staat. */
    private Component invertLabel() {
        BlockState state = relayBlock();
        boolean inverted = state != null && state.getValue(RelayBlock.INVERTED);
        return Component.translatable(inverted ? "screen.imttech.relay_edit.invert.on" : "screen.imttech.relay_edit.invert.off");
    }

    /** Het blok veranderde (je drukte op "invert"): de knop laat de nieuwe stand zien. */
    @Override
    public void tick() {
        super.tick();
        if (invertButton != null) {
            invertButton.setMessage(invertLabel());
        }
    }

    /** Bewaren: de nieuwe naam (de groep verander je in de app Groups). */
    private void save() {
        if (!mayRename()) {
            return;
        }
        if (atBlock != null) {
            PacketDistributor.sendToServer(local(RelayActionPayload.Op.LOCAL_RENAME));
        } else if (key != null) {
            PacketDistributor.sendToServer(RelayActionPayload.rename(key, via, nameBox.getValue()));
        }
        onClose();
    }

    /**
     * Het paneel hoort bij de achtergrond. Minecraft tekent in render() eerst een wazige
     * achtergrond; wat daarvóór getekend was, werd dus mee vervaagd en verduisterd.
     */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float a) {
        HudStyle.dim(g, width, height);
        g.fill(left - 4, top - 4, left + PANEL_W + 4, top + PANEL_H, HudStyle.argb(210, 0x08121A));
        HudStyle.brackets(g, left - 4, top - 4, left + PANEL_W + 4, top + PANEL_H, 8, HudStyle.argb(220, HudStyle.CYAN));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float a) {
        super.render(g, mouseX, mouseY, a);

        g.drawString(font, title, left + 10, top + 8, HudStyle.argb(255, HudStyle.CYAN), true);
        BlockPos pos = pos();
        String where = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        g.drawString(font, where, left + PANEL_W - 10 - font.width(where), top + 8, HudStyle.argb(160, HudStyle.WHITE), true);
        g.drawString(font, Component.translatable("screen.imttech.relay_edit.name"), left + 10, top + 24,
                HudStyle.argb(200, HudStyle.WHITE), false);
        g.drawString(font, Component.translatable("screen.imttech.relay_edit.group"), left + 10, top + 58,
                HudStyle.argb(200, HudStyle.WHITE), false);
        // De groep alleen lezen; kiezen doe je op de desktop (16 oktober).
        g.drawString(font, font.plainSubstrByWidth(groupText(), PANEL_W - 20), left + 10, top + 71,
                HudStyle.argb(255, HudStyle.CYAN), true);
        Component hint = !via.isEmpty() ? Component.translatable("screen.imttech.relay_edit.alias_hint", via)
                : atBlock != null && atBlock.host().isEmpty() ? Component.translatable("screen.imttech.relay_edit.no_network")
                : atBlock != null && !atBlock.mayRename() ? Component.translatable("screen.imttech.relay_edit.not_your_network")
                : Component.translatable("screen.imttech.relay_edit.group_hint");
        HudStyle.wrappedCentered(g, font, hint, left + PANEL_W / 2, top + 84, PANEL_W - 20, HudStyle.argb(140, HudStyle.WHITE));
        // Bij welk netwerk het hoort, en (hoofdstuk 112) of het aan een netwerk hangt.
        if (atBlock != null && !atBlock.host().isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(Component.translatable("screen.imttech.relay_edit.network_host",
                            atBlock.host()).getString(), PANEL_W - 20), left + 10, top + 107,
                    HudStyle.argb(230, atBlock.network() == RelayEditPayload.OFFLINE ? HudStyle.ORANGE : HudStyle.GREEN), false);
        } else if (atBlock != null && atBlock.network() == RelayEditPayload.OFFLINE) {
            g.drawString(font, font.plainSubstrByWidth(Component.translatable("screen.imttech.relay_edit.network_off").getString(),
                    PANEL_W - 20), left + 10, top + 107, HudStyle.argb(240, HudStyle.ORANGE), false);
        }
    }
}
