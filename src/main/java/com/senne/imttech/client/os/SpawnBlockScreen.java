package com.senne.imttech.client.os;

import com.senne.imttech.bouwwereld.SpawnKind;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptChecker;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.network.SpawnBlockSavePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Het scherm van een spawnblok (hoofdstuk 165a, stap 5; jouw wens: "de robotspawns met welke code ze hebben kunnen zetten").
 *
 * <pre>
 *  Spawn Block  [Guard robot]                               facing north
 *  Name [Bunker guard     ]  Squad [Bunker guards   ]  Program [Patrol     ]
 *  Modules [scan, face_recognition, laser, pathfinding]          [Dock: no]
 *  ┌──────────────────────────────────────────────────────────────────┐
 *  │ when started:                                                    │
 *  │     ...                                                          │
 *  └──────────────────────────────────────────────────────────────────┘
 *  No problems                                      [Check] [Save] [Cancel]
 * </pre>
 * Een soldaat of bewaker heeft geen code maar een route ("0,0,5; 4,0,5": stappen vanaf het blok, zoals de wereld nu ligt);
 * een bewaker ook zijn kaart (groepen en kleur). Save stuurt alles naar de server, die het opnieuw nakijkt.
 */
public class SpawnBlockScreen extends Screen {
    private static final int MARGIN = 8;
    private static final String[] COLOURS = {"default (green)", "white", "green", "blue", "purple", "gold", "red", "orange", "black"};

    private final BlockPos pos;
    private final String facing;
    private final String defaultRobot;
    private final String defaultDrone;
    private final CodeEditor editor;
    private SpawnKind kind;
    private String label;
    private String squad;
    private String programName;
    private String modules;
    private String route;
    private String cardGroups;
    private int cardColour;
    private boolean dock;
    private String status = "";
    private boolean statusError;
    private EditBox labelBox;
    private EditBox squadBox;
    private EditBox programBox;
    private EditBox modulesBox;
    private EditBox routeBox;
    private EditBox groupsBox;
    private int left;
    private int top;
    private int panelW;
    private int panelH;

    public SpawnBlockScreen(BlockPos pos, CompoundTag data) {
        super(Component.literal("Spawn Block"));
        this.pos = pos;
        this.kind = SpawnKind.of(data.getString("Kind"));
        this.facing = data.getString("Facing");
        this.defaultRobot = data.getString("DefaultRobot");
        this.defaultDrone = data.getString("DefaultDrone");
        this.label = data.getString("Label");
        this.squad = data.getString("Squad");
        this.programName = data.getString("ProgName");
        List<String> pins = new ArrayList<>();
        for (Tag pin : data.getList("Pins", Tag.TAG_STRING)) {
            if (!pin.getAsString().isEmpty()) {
                pins.add(pin.getAsString());
            }
        }
        this.modules = pins.isEmpty() ? "scan, face_recognition, laser, pathfinding" : String.join(", ", pins);
        List<String> steps = new ArrayList<>();
        for (Tag element : data.getList("Route", Tag.TAG_INT_ARRAY)) {
            int[] xyz = ((IntArrayTag) element).getAsIntArray();
            if (xyz.length == 3) {
                steps.add(xyz[0] + "," + xyz[1] + "," + xyz[2]);
            }
        }
        this.route = String.join("; ", steps);
        this.cardGroups = data.getString("CardGroups");
        this.cardColour = Math.max(0, Math.min(8, data.getInt("CardColour")));
        this.dock = data.getBoolean("Dock");
        this.editor = new CodeEditor(net.minecraft.client.Minecraft.getInstance().font);
        String code = data.getString("Code");
        editor.setText(code.isBlank() && kind.isBot() ? defaultCode() : code);
        setCompletion();
    }

    private String defaultCode() {
        return kind == SpawnKind.SECURITY_DRONE ? defaultDrone : defaultRobot;
    }

    private ProgramKind programKind() {
        return kind == SpawnKind.SECURITY_DRONE ? ProgramKind.DRONE : ProgramKind.ROBOT;
    }

    private void setCompletion() {
        editor.setCompletionData(() -> new CodeCompletion.Data(List.of(), List.of(), List.of(), programKind(), List.of()));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Wat er in de velden staat, voor het scherm opnieuw opgebouwd wordt (een andere soort). */
    private void remember() {
        if (labelBox != null) {
            label = labelBox.getValue();
        }
        if (squadBox != null) {
            squad = squadBox.getValue();
        }
        if (programBox != null) {
            programName = programBox.getValue();
        }
        if (modulesBox != null) {
            modules = modulesBox.getValue();
        }
        if (routeBox != null) {
            route = routeBox.getValue();
        }
        if (groupsBox != null) {
            cardGroups = groupsBox.getValue();
        }
    }

    private EditBox box(int x, int y, int w, String value, int max, String hint) {
        EditBox box = new EditBox(font, x, y, w, 16, Component.literal(hint));
        box.setMaxLength(max);
        box.setValue(value);
        box.setHint(Component.literal(hint).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        addRenderableWidget(box);
        return box;
    }

    @Override
    protected void init() {
        labelBox = squadBox = programBox = modulesBox = routeBox = groupsBox = null;
        panelW = Math.min(width - 20, 480);
        panelH = Math.min(height - 20, 300);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        int x = left + MARGIN;
        int inner = panelW - 2 * MARGIN;
        addRenderableWidget(Button.builder(Component.literal(kind.label()), b -> {
            remember();
            kind = kind.next();
            if (kind.isBot() && editor.text().isBlank()) {
                editor.setText(defaultCode());
            }
            setCompletion();
            rebuildWidgets();
        }).bounds(x + font.width("Spawn Block") + 10, top + 3, 110, 18).build());
        int row1 = top + 26;
        int row2 = top + 46;
        int third = (inner - 2 * 6) / 3;
        labelBox = box(x, row1, third, label, 24, kind == SpawnKind.BIEBIA_GUARD ? "Card label" : "Name");
        if (kind.isBot()) {
            squadBox = box(x + third + 6, row1, third, squad, 24, "Squad");
            programBox = box(x + 2 * (third + 6), row1, third, programName, 24, "Program name");
            modulesBox = box(x, row2, inner - 96, modules, 120, "Modules, pin 1 to 8");
            addRenderableWidget(Button.builder(Component.literal(dock ? "Dock: yes" : "Dock: no"), b -> {
                remember();
                dock = !dock;
                rebuildWidgets();
            }).bounds(x + inner - 90, row2 - 1, 90, 18).build());
            editor.setBounds(x, top + 68, inner, panelH - 68 - 32);
            editor.setFocused(true);
        } else if (kind.hasRoute()) {
            if (kind == SpawnKind.BIEBIA_GUARD) {
                groupsBox = box(x + third + 6, row1, third, cardGroups, 120, "Card groups (a, b)");
                addRenderableWidget(Button.builder(Component.literal("Card: " + COLOURS[cardColour]), b -> {
                    remember();
                    cardColour = (cardColour + 1) % COLOURS.length;
                    rebuildWidgets();
                }).bounds(x + 2 * (third + 6), row1 - 1, third, 18).build());
            }
            routeBox = box(x, row2, inner, route, 400, "Route: x,y,z; x,y,z (steps from this block)");
        }
        int y = top + panelH - 26;
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(left + panelW - MARGIN - 60, y, 60, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save"), b -> save())
                .bounds(left + panelW - MARGIN - 126, y, 60, 20).build());
        if (kind.isBot()) {
            addRenderableWidget(Button.builder(Component.literal("Check"), b -> check())
                    .bounds(left + panelW - MARGIN - 192, y, 60, 20).build());
        }
        check();
    }

    /** Klopt de code? (Alleen voor een robot of drone; de rest kijkt de server na.) */
    private boolean check() {
        if (!kind.isBot()) {
            status = switch (kind) {
                case RAVEN_ENTRY -> "Raven backup comes in here when a soldier calls the alarm";
                case BIEBIA_GUARD -> "Drops a keycard in these groups when he dies";
                default -> "Walks this route (empty = stays here)";
            };
            statusError = false;
            return true;
        }
        try {
            var script = ScriptParser.parse(editor.text(), programKind());
            var problems = ScriptChecker.check(script, programKind());
            if (!problems.isEmpty()) {
                throw new LogicException(Math.max(1, problems.getFirst().ref()), problems.getFirst().message());
            }
            editor.setErrorLine(0);
            status = "No problems";
            statusError = false;
            return true;
        } catch (LogicException e) {
            editor.setErrorLine(e.line());
            status = e.describe();
            statusError = true;
            return false;
        }
    }

    private void save() {
        remember();
        if (kind.isBot() && !check()) {
            return; // eerst de fout oplossen
        }
        CompoundTag data = new CompoundTag();
        data.putString("Kind", kind.name());
        data.putString("Label", label);
        data.putString("Squad", squad);
        data.putString("ProgName", programName);
        data.putString("Code", kind.isBot() ? editor.text() : "");
        data.putString("Modules", modules);
        data.putBoolean("Dock", dock);
        data.putString("CardGroups", cardGroups);
        data.putInt("CardColour", cardColour);
        data.putString("Route", route);
        PacketDistributor.sendToServer(new SpawnBlockSavePayload(pos, data));
        onClose();
    }

    // ---------------------------------------------------------------- Toetsen en muis

    private boolean typingInBox() {
        return getFocused() instanceof EditBox box && box.isFocused();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 256) { // Esc: dicht (zonder bewaren)
            onClose();
            return true;
        }
        if (!typingInBox() && kind.isBot() && editor.keyPressed(key, scan, modifiers)) {
            editor.setErrorLine(0);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!typingInBox() && kind.isBot() && editor.charTyped(c, modifiers)) {
            return true;
        }
        return super.charTyped(c, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            editor.setFocused(false);
            return true;
        }
        if (kind.isBot() && editor.mouseClicked((int) mx, (int) my, button)) {
            setFocused(null);
            editor.setFocused(true);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return (kind.isBot() && editor.mouseDragged((int) mx, (int) my)) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        editor.mouseReleased();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (kind.isBot()) {
            editor.mouseScrolled(scrollY);
        }
        return true;
    }

    // ---------------------------------------------------------------- Tekenen

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float a) {
        HudStyle.dim(g, width, height);
        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, HudStyle.argb(215, 0x08121A));
        HudStyle.brackets(g, left - 4, top - 4, left + panelW + 4, top + panelH + 4, 8, HudStyle.argb(220, HudStyle.GREEN));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float a) {
        super.render(g, mouseX, mouseY, a);
        g.drawString(font, "Spawn Block", left + MARGIN, top + 8, HudStyle.argb(255, HudStyle.GREEN), true);
        String hint = "facing " + facing;
        g.drawString(font, hint, left + panelW - MARGIN - font.width(hint), top + 8, HudStyle.argb(180, 0x9FC9D6), false);
        if (kind.isBot()) {
            editor.render(g, mouseX, mouseY);
        } else {
            int y = top + 72;
            for (String line : explanation()) {
                g.drawString(font, line, left + MARGIN, y, HudStyle.argb(200, 0x9FC9D6), false);
                y += 11;
            }
        }
        g.drawString(font, OsDraw.fitLeft(font, status, panelW - 2 * MARGIN - 200), left + MARGIN, top + panelH - 20,
                HudStyle.argb(255, statusError ? HudStyle.RED : HudStyle.GREEN), false);
    }

    private List<String> explanation() {
        return switch (kind) {
            case RAVEN_SOLDIER -> List.of("A Raven soldier appears here when the building generates.",
                    "Route: the points he walks, as steps from this block (x east, z south).",
                    "In a building that is turned, the route turns with it.");
            case BIEBIA_GUARD -> List.of("A guard with a keycard of the building: when he dies, his card",
                    "is written on the building's core, in these keycard groups (new groups are added).",
                    "Card label: the name on his card. Route: like a soldier's.");
            default -> List.of("Raven backup teams come in here when a soldier calls the alarm.",
                    "Put one near the front door of the building, at the same depth as the soldiers.");
        };
    }
}
