package com.senne.imttech.client.voice;

import com.senne.imttech.client.ImtClientEvents;
import com.senne.imttech.client.ImtClientState;
import com.senne.imttech.client.ScrollBar;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.registry.ModSounds;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.Util;
import org.jetbrains.annotations.Nullable;

/**
 * Het scherm "Spraakcommando's" (G > Systemen > Commando's): hier bewerk je het woordenboek van
 * I.M.T terwijl je speelt.
 *
 * Tabblad Commando's: links alle commando's (met zoekveld), rechts het gekozen commando:
 * - de naam
 * - de acties (klik op een actie om een andere te kiezen, × om hem weg te halen)
 * - wat I.M.T zegt (mag leeg)
 * - de zinnen die het starten, één per regel, elk met een × om hem weg te halen
 * - onderaan, altijd in beeld: het vak "nieuwe zin" met de knop Add. Een zin mag een invulplek hebben ({place}, {thing},
 *   {text}): wat je daar zegt, wordt de waarde van de actie.
 *
 * Geen dubbele zinnen (hoofdstuk 140, jouw wens: "zorg dat geen enkele voicecommande het zelfde kan zijn, add voicecommand
 * GUI beter maken, een warning geven als je zelf de zelfde voicecommands in geeft"). Terwijl je typt, staat onder het vak of
 * de zin vrij is (groen) of al bestaat (oranje, met het commando dat hem al heeft). Voeg je hem toch toe, dan weigert het
 * scherm en zegt I.M.T het erbij. "Bestaat al" beslist VoiceCheck: dezelfde routine als de test op de standaardlijst, en
 * die vraagt het aan de matcher zelf (synoniemen en vulwoorden tellen dus mee). Een zin die toch dubbel in je bestand
 * staat (met de hand bewerkt, of door een nieuw synoniem), krijgt een oranje merkje, zijn commando een uitroepteken in de
 * lijst, en opslaan kan pas als ze weg zijn.
 *
 * Tabblad Synoniemen: één regel per woord, bv. "drones = drone, swarm". Alle woorden op
 * een regel betekenen voor I.M.T hetzelfde. Daaronder de woorden die ze negeert.
 *
 * Onderaan kun je een zin testen: je ziet meteen welk commando I.M.T zou kiezen.
 * Je wijzigingen worden opgeslagen als je op Save of Done klikt (ook met Esc).
 *
 * Past het gekozen commando niet in beeld (veel acties of zinnen, een klein scherm), dan krijgt de
 * rechterkant een scrollbalk: scrollen met het wieltje of de balk slepen. De lijst links heeft
 * er ook een als er meer commando's zijn dan er passen.
 */
public class VoiceCommandsScreen extends Screen {
    private enum Tab { COMMANDS, SYNONYMS }

    private static final int ROW_H = 14;
    /** Eén tik aan het wieltje scrolt de rechterkant zoveel pixels (één regel met een actie). */
    private static final int EDITOR_STEP = 18;
    private static final int WHITE = 0xFFE8FBFF;
    private static final int CYAN = 0xFF3FD8FF;
    private static final int GREY = 0xFF8A9BA0;
    private static final int GREEN = 0xFF5CFF9D;
    private static final int ORANGE = 0xFFFFA93F;

    private final Screen parent;
    private Tab tab = Tab.COMMANDS;
    private VoiceDictionary working;
    private int selected;
    private int listScroll;
    private String filter = "";
    private String testText = "";
    private String synonymsText;
    private String ignoreText;
    private boolean dirty;
    private Component status = Component.empty();
    private int statusColour = GREEN;
    private long statusUntil;
    private VoiceMatcher testMatcher;
    private Component testResult = Component.empty();

    /** Wat er mis is in het woordenboek zoals het nu is (dubbele zinnen, zinnen die ze nooit herkent), en bij welke zin. */
    private List<VoiceCheck.Problem> problems = List.of();
    private final Map<VoiceDictionary.Command, List<VoiceCheck.Problem>> problemsOf = new IdentityHashMap<>();
    /** Een apparaat of groep van jou dat heet zoals een vast commando ("shield"): de regel die dat zegt, of null. */
    private @Nullable Component nameHint;

    /** Het vak "nieuwe zin": wat erin staat, wat de controle ervan vindt, en of het vak de aandacht moet krijgen. */
    private String addText = "";
    private Component addStatus = Component.empty();
    private int addStatusColour = GREY;
    private @Nullable EditBox addBox;
    private @Nullable Button addButton;
    private boolean focusAdd;

    // Plekken van de teksten, uitgerekend in init()
    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private int listW;
    private int rightX;
    private int rightW;
    private int nameLabelY;
    private int actionsLabelY;
    private int hintY;
    private int replyLabelY;
    private int phrasesLabelY;
    private int phraseRowsY;
    private int addStatusY;
    private int nameHintY;
    private int testY;
    private int testW;
    private final List<Integer> visible = new ArrayList<>();
    /** De lijst links: hoeveel regels er passen, en zijn scrollbalk. */
    private int listRows;
    private final ScrollBar listBar = new ScrollBar();
    /** De rechterkant (het gekozen commando): hoe ver gescrold, waar hij begint en eindigt, en zijn balk. */
    private int editorScroll;
    private int editorY0;
    private int editorY1;
    private final ScrollBar editorBar = new ScrollBar();

    public VoiceCommandsScreen(Screen parent) {
        super(Component.translatable("screen.imttech.voice_edit"));
        this.parent = parent;
        this.working = VoiceCommandStore.dictionary().copy();
        loadSynonymTexts();
        recheck();
        updateNameHint();
        updateAddStatus();
    }

    // ---------------------------------------------------------------- Opbouw

    @Override
    protected void init() {
        panelW = Math.min(width - 16, 480);
        panelH = Math.min(height - 16, 310);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        listW = Math.min(150, panelW / 3);
        rightX = left + listW + 10;
        addBox = null;
        addButton = null;

        // Tabbladen
        addRenderableWidget(Button.builder(tabLabel(Tab.COMMANDS), b -> switchTab(Tab.COMMANDS)).bounds(left, top, 100, 16).build());
        addRenderableWidget(Button.builder(tabLabel(Tab.SYNONYMS), b -> switchTab(Tab.SYNONYMS)).bounds(left + 104, top, 100, 16).build());

        // Onderaan: testen, standaard herstellen, opslaan, klaar
        int bottom = top + panelH - 20;
        testY = bottom - 24;
        testW = Math.max(80, panelW / 2 - 70);
        EditBox test = new EditBox(font, left + 70, testY, testW, 18, Component.translatable("screen.imttech.voice_edit.test"));
        test.setMaxLength(200);
        test.setValue(testText);
        test.setHint(Component.translatable("screen.imttech.voice_edit.test_hint"));
        test.setResponder(value -> {
            testText = value;
            updateTest();
        });
        addRenderableWidget(test);
        addRenderableWidget(Button.builder(Component.translatable("screen.imttech.voice_edit.reset"), b -> confirmReset())
                .bounds(left, bottom, 130, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.imttech.voice_edit.save"), b -> save(true))
                .bounds(left + panelW - 164, bottom, 80, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(left + panelW - 80, bottom, 80, 20).build());

        if (tab == Tab.COMMANDS) {
            initCommands(top + 22, testY - 6);
        } else {
            initSynonyms(top + 22, testY - 6);
        }
        if (focusAdd && addBox != null) {
            setFocused(addBox);
        }
        focusAdd = false;
    }

    private void initCommands(int y0, int y1) {
        // --- Links: zoekveld, lijst, nieuw/verwijder
        EditBox search = new EditBox(font, left, y0, listW, 16, Component.translatable("screen.imttech.voice_edit.search"));
        search.setMaxLength(50);
        search.setValue(filter);
        search.setHint(Component.translatable("screen.imttech.voice_edit.search"));
        search.setResponder(value -> {
            filter = value;
            listScroll = 0;
            rebuildWidgets();
            setFocused(findSearchBox());
        });
        addRenderableWidget(search);

        updateVisible();
        int listTop = y0 + 20;
        int rows = Math.max(1, (y1 - 22 - listTop) / ROW_H);
        listRows = rows;
        listScroll = Math.max(0, Math.min(listScroll, visible.size() - rows));
        listBar.set(left + listW - ScrollBar.WIDTH, listTop, rows * ROW_H - 1, visible.size(), rows, listScroll);
        // Is er een balk nodig, dan worden de knoppen iets smaller zodat hij ernaast past.
        int buttonW = listBar.needed() ? listW - ScrollBar.WIDTH - 2 : listW;
        for (int row = 0; row < rows && listScroll + row < visible.size(); row++) {
            int index = visible.get(listScroll + row);
            VoiceDictionary.Command command = working.commands.get(index);
            String name = command.name.isBlank() ? "?" : command.name;
            // Een uitroepteken: in dit commando staat een zin die dubbel is of die ze nooit herkent.
            Component label = Component.literal((index == selected ? "» " : "") + (problemsOf.containsKey(command) ? "! " : "") + name);
            if (problemsOf.containsKey(command)) {
                label = label.copy().withColor(ORANGE);
            }
            addRenderableWidget(Button.builder(label, b -> select(index)).bounds(left, listTop + row * ROW_H, buttonW, ROW_H - 1).build());
        }
        int half = (listW - 4) / 2;
        addRenderableWidget(Button.builder(Component.translatable("screen.imttech.voice_edit.new"), b -> addCommand())
                .bounds(left, y1 - 18, half, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.imttech.voice_edit.delete"), b -> confirmDelete())
                .bounds(left + half + 4, y1 - 18, half, 18).build());

        // --- Rechts bovenaan: heet een apparaat van jou zoals een vast commando, dan staat dat hier (één regel).
        nameHintY = y0;
        if (nameHint != null) {
            y0 += 11;
        }
        VoiceDictionary.Command command = selectedCommand();
        if (command == null) {
            editorY0 = y0;
            editorY1 = y1;
            editorBar.set(0, 0, 0, 0, 0, 0);
            return;
        }

        // --- Rechts onderaan, altijd in beeld: (de laatste zin die ze niet kende,) het vak "nieuwe zin" en wat de controle
        // ervan vindt.
        String last = VoiceControl.lastUnknown();
        int fullW = left + panelW - rightX;
        addStatusY = y1 - 9;
        int addY = addStatusY - 19;
        EditBox box = new EditBox(font, rightX, addY, fullW - 48, 16, Component.translatable("screen.imttech.voice_edit.add"));
        box.setMaxLength(100);
        box.setValue(addText);
        box.setHint(Component.translatable("screen.imttech.voice_edit.add_hint"));
        box.setResponder(value -> {
            // Geen rebuildWidgets: het vak moet zijn cursor houden terwijl je typt.
            addText = value;
            updateAddStatus();
        });
        addBox = addRenderableWidget(box);
        addButton = addRenderableWidget(Button.builder(Component.translatable("screen.imttech.voice_edit.add"), b -> addPhrase())
                .bounds(rightX + fullW - 44, addY, 44, 16).build());
        addButton.active = !addText.isBlank();
        int pinnedTop = addY - 3;
        if (!last.isEmpty()) {
            pinnedTop = addY - 20;
            String shown = last.length() > 40 ? last.substring(0, 40) + "…" : last;
            addRenderableWidget(Button.builder(Component.translatable("screen.imttech.voice_edit.use_last", shown), b -> {
                addText = last;
                updateAddStatus();
                focusAdd = true;
                rebuildWidgets();
            }).bounds(rightX, addY - 18, fullW, 16).build());
        }

        // --- Rechts: het gekozen commando, in een kolom die scrolt als hij niet in beeld past
        editorY0 = y0;
        editorY1 = pinnedTop;
        int view = editorY1 - editorY0;
        int content = 20 + command.actions.size() * 18 + (command.actions.size() < 4 ? 18 : 0)
                + (needsSlotHint(command) ? 12 : 0) + 2 + 22 + 11 + command.phrases.size() * ROW_H;
        editorScroll = Math.max(0, Math.min(editorScroll, content - view));
        editorBar.set(left + panelW - ScrollBar.WIDTH, editorY0, view, content, view, editorScroll);
        rightW = fullW - (editorBar.needed() ? ScrollBar.WIDTH + 3 : 0);
        int y = editorY0 - editorScroll; // waar de kolom op het scherm begint (boven de rand als je gescrold hebt)

        nameLabelY = y + 4;
        if (inEditor(y, 16)) {
            EditBox name = new EditBox(font, rightX + 60, y, rightW - 60, 16, Component.translatable("screen.imttech.voice_edit.name"));
            name.setMaxLength(40);
            name.setValue(command.name);
            name.setResponder(value -> {
                command.name = value;
                changed();
            });
            addRenderableWidget(name);
        }
        y += 20;

        actionsLabelY = y + 4;
        for (int i = 0; i < command.actions.size(); i++) {
            int actionIndex = i;
            VoiceDictionary.ActionRef ref = command.actions.get(i);
            int actionW = ref.action().needsValue() ? (rightW - 60) / 2 : rightW - 60 - 20;
            if (inEditor(y, 16)) {
                addRenderableWidget(Button.builder(Component.translatable(ref.action().translationKey()),
                                b -> pickAction(command, actionIndex))
                        .bounds(rightX + 60, y, actionW, 16).build());
                if (ref.action().needsValue()) {
                    EditBox value = new EditBox(font, rightX + 62 + actionW, y, rightW - 60 - actionW - 22, 16,
                            Component.translatable("screen.imttech.voice_edit.value"));
                    value.setMaxLength(100);
                    value.setValue(ref.value());
                    value.setHint(Component.translatable("screen.imttech.voice_edit.value_hint"));
                    value.setResponder(text -> {
                        command.actions.set(actionIndex, new VoiceDictionary.ActionRef(command.actions.get(actionIndex).action(), text));
                        changed();
                    });
                    addRenderableWidget(value);
                }
                addRenderableWidget(Button.builder(Component.literal("×"), b -> {
                    command.actions.remove(actionIndex);
                    changed();
                    recheck();
                    rebuildWidgets();
                }).bounds(rightX + rightW - 18, y, 18, 16).build());
            }
            y += 18;
        }
        if (command.actions.size() < 4) {
            if (inEditor(y, 16)) {
                addRenderableWidget(Button.builder(Component.translatable("screen.imttech.voice_edit.add_action"),
                        b -> pickAction(command, -1)).bounds(rightX + 60, y, 90, 16).build());
            }
            y += 18;
        }
        hintY = y + 2;
        if (needsSlotHint(command)) {
            y += 12;
        }
        y += 2;

        replyLabelY = y + 4;
        if (inEditor(y, 16)) {
            EditBox reply = new EditBox(font, rightX + 60, y, rightW - 60, 16, Component.translatable("screen.imttech.voice_edit.reply"));
            reply.setMaxLength(200);
            // Antwoorden uit het standaard-woordenboek zijn vertaalsleutels (@...): toon de echte tekst.
            reply.setValue(command.reply.startsWith("@") ? Component.translatable(command.reply.substring(1)).getString() : command.reply);
            reply.setHint(Component.translatable("screen.imttech.voice_edit.reply_hint"));
            reply.setResponder(value -> {
                command.reply = value;
                changed();
            });
            addRenderableWidget(reply);
        }
        y += 22;

        phrasesLabelY = y;
        y += 11;
        // De zinnen: de tekst tekent render(), hier alleen het kruisje van elke regel die in beeld is.
        phraseRowsY = y;
        for (int i = 0; i < command.phrases.size(); i++) {
            int phraseIndex = i;
            int rowY = y + i * ROW_H;
            if (inEditor(rowY, ROW_H - 1)) {
                addRenderableWidget(Button.builder(Component.literal("×"), b -> {
                    command.phrases.remove(phraseIndex);
                    changed();
                    recheck();
                    updateAddStatus();
                    rebuildWidgets();
                }).bounds(rightX + rightW - 14, rowY, 14, ROW_H - 1).build());
            }
        }
    }

    /** Valt dit stuk (van y, zo hoog) helemaal binnen de zichtbare kolom rechts? */
    private boolean inEditor(int y, int height) {
        return y >= editorY0 && y + height <= editorY1;
    }

    private void initSynonyms(int y0, int y1) {
        int y = y0 + 12;
        MultiLineEditBox synonyms = new MultiLineEditBox(font, left, y, panelW, Math.max(40, y1 - 40 - y),
                Component.translatable("screen.imttech.voice_edit.synonyms_hint"),
                Component.translatable("screen.imttech.voice_edit.synonyms"));
        synonyms.setCharacterLimit(50000);
        synonyms.setValue(synonymsText);
        synonyms.setValueListener(value -> {
            synonymsText = value;
            changed();
        });
        addRenderableWidget(synonyms);
        EditBox ignore = new EditBox(font, left, y1 - 18, panelW, 18, Component.translatable("screen.imttech.voice_edit.ignore"));
        ignore.setMaxLength(3000);
        ignore.setValue(ignoreText);
        ignore.setResponder(value -> {
            ignoreText = value;
            changed();
        });
        addRenderableWidget(ignore);
    }

    private EditBox findSearchBox() {
        return children().stream().filter(child -> child instanceof EditBox).map(child -> (EditBox) child)
                .filter(box -> box.getX() == left && box.getY() == top + 22).findFirst().orElse(null);
    }

    private Component tabLabel(Tab which) {
        Component label = Component.translatable(which == Tab.COMMANDS ? "screen.imttech.voice_edit.tab.commands"
                : "screen.imttech.voice_edit.tab.synonyms");
        return which == tab ? Component.literal("» ").append(label) : label;
    }

    private @Nullable VoiceDictionary.Command selectedCommand() {
        return selected >= 0 && selected < working.commands.size() ? working.commands.get(selected) : null;
    }

    // ---------------------------------------------------------------- Tekenen

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float a) {
        super.render(g, mouseX, mouseY, a);
        g.drawString(font, cut(title.getString(), left + panelW - (left + 212)), left + 212, top + 4, CYAN, true);
        if (tab == Tab.COMMANDS) {
            int fullW = left + panelW - rightX;
            if (nameHint != null) {
                g.drawString(font, cut(nameHint.getString(), fullW), rightX, nameHintY, ORANGE, false);
            }
            VoiceDictionary.Command command = selectedCommand();
            if (command != null) {
                label(g, Component.translatable("screen.imttech.voice_edit.name"), nameLabelY, GREY);
                label(g, Component.translatable("screen.imttech.voice_edit.actions"), actionsLabelY, GREY);
                if (needsSlotHint(command)) {
                    label(g, Component.translatable("screen.imttech.voice_edit.slot_hint"), hintY, ORANGE);
                }
                label(g, Component.translatable("screen.imttech.voice_edit.reply"), replyLabelY, GREY);
                label(g, Component.translatable("screen.imttech.voice_edit.phrases", command.phrases.size()), phrasesLabelY, GREY);
                renderPhrases(g, command);
                editorBar.render(g, mouseX, mouseY);
                g.drawString(font, cut(addStatus.getString(), fullW), rightX, addStatusY, addStatusColour, false);
            }
            listBar.render(g, mouseX, mouseY);
        } else {
            g.drawString(font, cut(Component.translatable("screen.imttech.voice_edit.synonyms_label").getString(), panelW), left, top + 22,
                    GREY, false);
            g.drawString(font, Component.translatable("screen.imttech.voice_edit.ignore"), left, testY - 36, GREY, false);
        }
        g.drawString(font, Component.translatable("screen.imttech.voice_edit.test"), left, testY + 5, GREY, false);
        // Rechts van het testvak: wat de test vond, of (even) een melding zoals "Saved!". Nooit over de knoppen eronder.
        int resultX = left + 76 + testW;
        int resultW = left + panelW - resultX;
        if (Util.getMillis() < statusUntil) {
            g.drawString(font, cut(status.getString(), resultW), resultX, testY + 5, statusColour, false);
        } else {
            g.drawString(font, cut(testResult.getString(), resultW), resultX, testY + 5,
                    testResult.getStyle().getColor() != null ? 0xFF000000 | testResult.getStyle().getColor().getValue() : WHITE, false);
        }
    }

    /**
     * De zinnen van het gekozen commando, één per regel. Is er iets mis met een zin, dan staat hij in het oranje, met
     * erachter waarom: "= Shield on" (dat commando heeft hem al), of "ignored" (ze herkent hem nooit).
     */
    private void renderPhrases(GuiGraphics g, VoiceDictionary.Command command) {
        List<VoiceCheck.Problem> mine = problemsOf.getOrDefault(command, List.of());
        int rowW = rightW - 18;
        for (int i = 0; i < command.phrases.size(); i++) {
            int y = phraseRowsY + i * ROW_H;
            if (!inEditor(y, ROW_H - 1)) {
                continue;
            }
            String phrase = command.phrases.get(i);
            g.fill(rightX, y, rightX + rowW, y + ROW_H - 1, i % 2 == 0 ? 0x30000000 : 0x18000000);
            VoiceCheck.Problem problem = null;
            for (VoiceCheck.Problem candidate : mine) {
                if (candidate.phrase().equals(phrase)) {
                    problem = candidate;
                    break;
                }
            }
            int textW = rowW - 6;
            if (problem != null) {
                String why = cut(problem.other() != null ? "= " + problem.other().name
                        : Component.translatable("screen.imttech.voice_edit.ignored").getString(), rowW / 2);
                int whyW = font.width(why);
                g.drawString(font, why, rightX + rowW - 3 - whyW, y + 3, ORANGE, false);
                textW -= whyW + 6;
            }
            g.drawString(font, cut(phrase, textW), rightX + 3, y + 3, problem != null ? ORANGE : WHITE, false);
        }
    }

    /** Een tekst die nooit breder wordt dan dit: te lang, dan afgekapt met "…". */
    private String cut(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("…"))) + "…";
    }

    /** Een opschrift in de kolom rechts, alleen als het (na scrollen) nog in beeld is. */
    private void label(GuiGraphics g, Component text, int y, int colour) {
        if (inEditor(y, 8)) {
            g.drawString(font, cut(text.getString(), rightW), rightX, y, colour, false);
        }
    }

    /** Heeft een actie een waarde nodig, maar staat die nergens (geen waarde en geen {..} in de zinnen)? */
    private static boolean needsSlotHint(VoiceDictionary.Command command) {
        boolean slot = command.phrases.stream().anyMatch(phrase -> phrase.contains("{"));
        return command.actions.stream().anyMatch(ref -> ref.action().needsValue() && ref.value().isBlank()) && !slot;
    }

    // ---------------------------------------------------------------- De controle: geen dubbele zinnen

    /**
     * Kijkt het hele woordenboek na zoals het nu is. Dat kost enkele tientallen milliseconden (elke zin tegen elke zin), dus
     * alleen als er echt iets verandert: een zin erbij of eraf, een andere actie, een commando weg, andere synoniemen.
     */
    private void recheck() {
        setProblems(VoiceCheck.check(working));
    }

    private void setProblems(List<VoiceCheck.Problem> found) {
        problems = found;
        problemsOf.clear();
        for (VoiceCheck.Problem problem : problems) {
            problemsOf.computeIfAbsent(problem.command(), key -> new ArrayList<>()).add(problem);
        }
    }

    /**
     * Heet een apparaat of groep van het netwerk van je bril zoals een vast commando? Een relais dat "shield" heet, bereik
     * je niet met "turn on the shield" (dat is je eigen schild): dan zegt een regel bovenaan hoe het wel moet. Er wordt
     * geen naam geweigerd: je mag je apparaten noemen zoals je wil.
     */
    private void updateNameHint() {
        nameHint = null;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        com.senne.imttech.redstone.ImtRelays relays = player.getData(ModAttachments.NETWORK_VIEW).list();
        Set<String> names = new LinkedHashSet<>();
        relays.relays().forEach(relay -> names.add(relay.name()));
        names.addAll(relays.groups());
        if (names.isEmpty()) {
            return;
        }
        // Alleen de zinnen om iets AAN te zetten: daar botst een naam het eerst ("shield on", "radar on", "music on"), en zo
        // blijft dit snel als je veel apparaten hebt.
        VoiceMatcher matcher = new VoiceMatcher(working, true);
        for (String name : names) {
            VoiceDictionary.Command taken = VoiceCheck.nameTakenBy(working, matcher, VoiceAction.REDSTONE_ON, name);
            if (taken != null) {
                nameHint = Component.translatable("screen.imttech.voice_edit.name_taken", name, taken.name, name);
                return;
            }
        }
    }

    /** Wat vindt de controle van de zin in het vak "nieuwe zin"? Bij elke toets; goedkoop (één zin tegen de rest). */
    private void updateAddStatus() {
        Component refusal = refusal(addText.strip());
        if (addText.isBlank()) {
            addStatus = Component.translatable("screen.imttech.voice_edit.status.empty");
            addStatusColour = GREY;
        } else if (refusal != null) {
            addStatus = refusal;
            addStatusColour = ORANGE;
        } else {
            addStatus = Component.translatable("screen.imttech.voice_edit.status.free");
            addStatusColour = GREEN;
        }
        if (addButton != null) {
            addButton.active = !addText.isBlank();
        }
    }

    /** Waarom deze zin niet bij het gekozen commando mag, of null als hij mag (of leeg is). */
    private @Nullable Component refusal(String phrase) {
        VoiceDictionary.Command command = selectedCommand();
        if (command == null || phrase.isEmpty()) {
            return null;
        }
        if (command.phrases.stream().anyMatch(existing -> existing.equalsIgnoreCase(phrase))) {
            return Component.translatable("screen.imttech.voice_edit.status.same");
        }
        VoiceCheck.Problem problem = VoiceCheck.checkPhrase(working, command, phrase);
        if (problem == null) {
            return null;
        }
        return switch (problem.kind()) {
            case DUPLICATE -> Component.translatable("screen.imttech.voice_edit.status.duplicate",
                    problem.other() == null ? "?" : problem.other().name, problem.otherPhrase() == null ? "" : problem.otherPhrase());
            case NO_ANCHOR -> Component.translatable("screen.imttech.voice_edit.status.no_anchor");
            case ONLY_SLOT -> Component.translatable("screen.imttech.voice_edit.status.only_slot");
        };
    }

    /**
     * Add (of Enter in het vak): de zin komt bij het gekozen commando, tenzij hij al bestaat. Dan komt hij er niet bij, en
     * zegt I.M.T dat erbij (jouw wens: "een warning geven als je zelf de zelfde voicecommands in geeft"). De regel onder het
     * vak zegt het ook: achter een scherm is de HUD wazig.
     */
    private void addPhrase() {
        String phrase = addText.strip();
        VoiceDictionary.Command command = selectedCommand();
        if (command == null || phrase.isEmpty()) {
            return;
        }
        Component refusal = refusal(phrase);
        if (refusal == null) {
            // Ook andersom: maakt deze zin een zin van een ander commando dood? Dat ziet alleen de volledige controle.
            command.phrases.add(phrase);
            List<VoiceCheck.Problem> after = VoiceCheck.check(working);
            VoiceCheck.Problem fresh = null;
            for (VoiceCheck.Problem problem : after) {
                if (!problems.contains(problem)) {
                    fresh = problem;
                    break;
                }
            }
            if (fresh != null) {
                command.phrases.removeLast();
                refusal = Component.translatable("screen.imttech.voice_edit.status.takes", fresh.phrase(), fresh.command().name);
            } else {
                setProblems(after);
            }
        }
        if (refusal != null) {
            addStatus = refusal;
            addStatusColour = ORANGE;
            ImtClientEvents.playUi(ModSounds.IMT_DENIED.get(), 1.0f);
            ImtClientState.addNotification(Component.translatable("imt.imttech.voice.phrase_refused", phrase, refusal),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        addText = "";
        changed();
        updateAddStatus();
        editorScroll = Integer.MAX_VALUE; // naar onderen: daar staat de nieuwe zin
        focusAdd = true;
        rebuildWidgets();
    }

    // ---------------------------------------------------------------- Acties van de knoppen

    private void select(int index) {
        selected = index;
        editorScroll = 0;
        updateAddStatus();
        rebuildWidgets();
    }

    private void switchTab(Tab newTab) {
        if (tab == Tab.SYNONYMS) {
            // Een nieuw synoniem kan twee zinnen hetzelfde maken: opnieuw nakijken.
            applySynonymTexts();
            recheck();
            updateNameHint();
            updateAddStatus();
        }
        tab = newTab;
        rebuildWidgets();
    }

    private void pickAction(VoiceDictionary.Command command, int index) {
        minecraft.setScreen(new ActionPickerScreen(this, action -> {
            if (index < 0) {
                command.actions.add(new VoiceDictionary.ActionRef(action, ""));
            } else {
                // De waarde blijft als de nieuwe actie er ook een nodig heeft ("front door" bij aan en bij uit).
                String value = action.needsValue() ? command.actions.get(index).value() : "";
                command.actions.set(index, new VoiceDictionary.ActionRef(action, value));
            }
            changed();
            recheck();
            updateAddStatus();
        }));
    }

    private void addCommand() {
        VoiceDictionary.Command command = new VoiceDictionary.Command(Component.translatable("screen.imttech.voice_edit.new_name").getString());
        working.commands.add(command);
        selected = working.commands.size() - 1;
        editorScroll = 0;
        filter = "";
        listScroll = Integer.MAX_VALUE; // naar het einde van de lijst
        changed();
        updateAddStatus();
        focusAdd = true;
        rebuildWidgets();
    }

    private void confirmDelete() {
        VoiceDictionary.Command command = selectedCommand();
        if (command == null) {
            return;
        }
        minecraft.setScreen(new ConfirmScreen(yes -> {
            if (yes) {
                working.commands.remove(command);
                selected = Math.min(selected, working.commands.size() - 1);
                changed();
                recheck();
                updateAddStatus();
            }
            minecraft.setScreen(this);
        }, Component.translatable("screen.imttech.voice_edit.delete_title"),
                Component.translatable("screen.imttech.voice_edit.delete_message", command.name)));
    }

    private void confirmReset() {
        minecraft.setScreen(new ConfirmScreen(yes -> {
            if (yes) {
                try {
                    working = VoiceCommandStore.resetToDefault();
                    loadSynonymTexts();
                    selected = 0;
                    listScroll = 0;
                    editorScroll = 0;
                    dirty = false;
                    testMatcher = null;
                    recheck();
                    updateNameHint();
                    updateAddStatus();
                    updateTest();
                    showStatus(Component.translatable("screen.imttech.voice_edit.reset_done"), GREEN);
                } catch (IOException e) {
                    showStatus(Component.translatable("screen.imttech.voice_edit.save_failed", e.getMessage()), ORANGE);
                }
            }
            minecraft.setScreen(this);
        }, Component.translatable("screen.imttech.voice_edit.reset_title"), Component.translatable("screen.imttech.voice_edit.reset_message")));
    }

    /**
     * Opslaan. Staat er nog een dubbele zin in (uit een bestand dat met de hand bewerkt is, of door een nieuw synoniem), dan
     * slaan we niet op: het scherm springt naar het eerste commando met zo'n zin en zegt hoeveel het er zijn.
     *
     * @return of het woordenboek opgeslagen is
     */
    private boolean save(boolean showSaved) {
        applySynonymTexts();
        recheck();
        VoiceCheck.Problem first = null;
        int doubles = 0;
        for (VoiceCheck.Problem problem : problems) {
            if (problem.kind() == VoiceCheck.Kind.DUPLICATE) {
                doubles++;
                first = first == null ? problem : first;
            }
        }
        if (first != null) {
            tab = Tab.COMMANDS;
            filter = "";
            selected = working.commands.indexOf(first.command());
            listScroll = Math.max(0, selected - 2);
            // De kolom rechts scrolt naar de zin zelf (hij staat onder de naam, de acties en het antwoord).
            VoiceDictionary.Command command = first.command();
            editorScroll = Math.max(0, command.actions.size() * 18 + (command.actions.size() < 4 ? 18 : 0)
                    + (needsSlotHint(command) ? 12 : 0) + 24 + command.phrases.indexOf(first.phrase()) * ROW_H);
            updateAddStatus();
            showStatus(Component.translatable("screen.imttech.voice_edit.not_saved", doubles), ORANGE);
            if (minecraft != null && minecraft.screen == this) {
                rebuildWidgets();
            }
            return false;
        }
        try {
            VoiceCommandStore.save(working.copy());
            dirty = false;
            if (showSaved) {
                showStatus(Component.translatable("screen.imttech.voice_edit.saved"), GREEN);
            }
            return true;
        } catch (IOException e) {
            showStatus(Component.translatable("screen.imttech.voice_edit.save_failed", e.getMessage()), ORANGE);
            return false;
        }
    }

    private void changed() {
        dirty = true;
        testMatcher = null;
        updateTest();
    }

    private void showStatus(Component message, int colour) {
        status = message;
        statusColour = colour;
        statusUntil = Util.getMillis() + 3500;
    }

    /** Test de zin uit het testveld met het woordenboek zoals het nu (onopgeslagen) is. */
    private void updateTest() {
        if (testText.isBlank()) {
            testResult = Component.empty();
            return;
        }
        if (testMatcher == null) {
            VoiceDictionary snapshot = working.copy();
            snapshot.synonyms.clear();
            snapshot.synonyms.addAll(parseSynonyms(synonymsText));
            snapshot.ignore.clear();
            snapshot.ignore.addAll(parseIgnore(ignoreText));
            testMatcher = new VoiceMatcher(snapshot);
        }
        List<VoiceMatcher.Match> matches = testMatcher.match(testText);
        if (matches.isEmpty()) {
            testResult = Component.translatable("screen.imttech.voice_edit.test_none").withColor(ORANGE);
            return;
        }
        List<String> names = new ArrayList<>();
        for (VoiceMatcher.Match match : matches) {
            names.add(match.command().name + (match.captured().isEmpty() ? "" : " (\"" + match.captured() + "\")"));
        }
        int percent = (int) Math.round(matches.getFirst().score() * 100);
        testResult = Component.literal("→ " + String.join(" + ", names) + "  " + percent + "%").withColor(GREEN);
    }

    private void updateVisible() {
        visible.clear();
        String wanted = filter.toLowerCase(Locale.ROOT).strip();
        for (int i = 0; i < working.commands.size(); i++) {
            VoiceDictionary.Command command = working.commands.get(i);
            boolean hit = wanted.isEmpty() || command.name.toLowerCase(Locale.ROOT).contains(wanted)
                    || command.phrases.stream().anyMatch(phrase -> phrase.toLowerCase(Locale.ROOT).contains(wanted));
            if (hit) {
                visible.add(i);
            }
        }
    }

    // ---------------------------------------------------------------- Synoniemen als tekst

    private void loadSynonymTexts() {
        StringBuilder text = new StringBuilder();
        for (VoiceDictionary.Synonym synonym : working.synonyms) {
            text.append(synonym.word()).append(" = ").append(String.join(", ", synonym.synonyms())).append('\n');
        }
        synonymsText = text.toString().strip();
        ignoreText = String.join(", ", working.ignore);
    }

    private void applySynonymTexts() {
        working.synonyms.clear();
        working.synonyms.addAll(parseSynonyms(synonymsText));
        working.ignore.clear();
        working.ignore.addAll(parseIgnore(ignoreText));
    }

    /** "drones = drone, zwerm" → een woord met zijn synoniemen. Regels zonder = of met # vooraan tellen niet. */
    private static List<VoiceDictionary.Synonym> parseSynonyms(String text) {
        List<VoiceDictionary.Synonym> result = new ArrayList<>();
        for (String line : text.split("\n")) {
            int equals = line.indexOf('=');
            if (line.strip().startsWith("#") || equals < 0) {
                continue;
            }
            String word = line.substring(0, equals).strip();
            List<String> others = Arrays.stream(line.substring(equals + 1).split(","))
                    .map(String::strip).filter(other -> !other.isEmpty()).toList();
            if (!word.isEmpty()) {
                result.add(new VoiceDictionary.Synonym(word, others));
            }
        }
        return result;
    }

    private static List<String> parseIgnore(String text) {
        return Arrays.stream(text.split(",")).map(String::strip).filter(word -> !word.isEmpty()).toList();
    }

    // ---------------------------------------------------------------- Toetsen, scrollen en sluiten

    /** Enter in het vak "nieuwe zin" voegt de zin toe (of weigert hem). */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if ((key == 257 || key == 335) && addBox != null && addBox.isFocused()) {
            addPhrase();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (tab == Tab.COMMANDS && x >= left && x < left + listW && scrollY != 0) {
            listScroll = Math.max(0, listScroll - (int) Math.signum(scrollY) * 3);
            rebuildWidgets();
            return true;
        }
        if (super.mouseScrolled(x, y, scrollX, scrollY)) {
            return true;
        }
        if (tab == Tab.COMMANDS && x >= rightX && editorBar.needed() && scrollY != 0) {
            editorScroll = Math.max(0, Math.min(editorBar.max(), editorScroll - (int) Math.signum(scrollY) * EDITOR_STEP));
            rebuildWidgets();
            return true;
        }
        return false;
    }

    /** Een klik op een van de scrollbalken pakt hem vast (of springt erheen). */
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (tab == Tab.COMMANDS && button == 0) {
            int list = listBar.mouseClicked(x, y);
            if (list >= 0) {
                setListScroll(list);
                return true;
            }
            int editor = editorBar.mouseClicked(x, y);
            if (editor >= 0) {
                setEditorScroll(editor);
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (listBar.isDragging()) {
            setListScroll(listBar.mouseDragged(y));
            return true;
        }
        if (editorBar.isDragging()) {
            setEditorScroll(editorBar.mouseDragged(y));
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        listBar.mouseReleased();
        editorBar.mouseReleased();
        return super.mouseReleased(x, y, button);
    }

    private void setListScroll(int rows) {
        if (rows != listScroll) {
            listScroll = rows;
            rebuildWidgets();
        }
    }

    private void setEditorScroll(int pixels) {
        if (pixels != editorScroll) {
            editorScroll = pixels;
            rebuildWidgets();
        }
    }

    /**
     * Sluiten bewaart je wijzigingen. Kan dat niet (er staat nog een dubbele zin in), dan vraagt het scherm of je zonder
     * opslaan wil sluiten; tot hoofdstuk 140 bewaarde het dan stilletjes een woordenboek met dubbele zinnen.
     */
    @Override
    public void onClose() {
        if (dirty && !save(false)) {
            minecraft.setScreen(new ConfirmScreen(yes -> minecraft.setScreen(yes ? parent : this),
                    Component.translatable("screen.imttech.voice_edit.close_title"),
                    Component.translatable("screen.imttech.voice_edit.close_message")));
            return;
        }
        minecraft.setScreen(parent);
    }

    // ---------------------------------------------------------------- Voor de fotoronde (runVisualCheck)

    /** Kiest het commando met deze naam. */
    public void tourSelect(String name) {
        for (int i = 0; i < working.commands.size(); i++) {
            if (working.commands.get(i).name.equals(name)) {
                filter = "";
                listScroll = Math.max(0, i - 2);
                select(i);
                return;
            }
        }
    }

    /** De knop "+ New". */
    public void tourNewCommand() {
        addCommand();
    }

    /** Typt een zin in het vak "nieuwe zin" (zonder Enter). */
    public void tourTypePhrase(String text) {
        if (addBox != null) {
            setFocused(addBox);
            addBox.setValue(text);
        }
    }

    /** Enter in het vak "nieuwe zin". */
    public void tourAddPhrase() {
        addPhrase();
    }

    /** De knop Save. */
    public void tourSave() {
        save(true);
    }
}
