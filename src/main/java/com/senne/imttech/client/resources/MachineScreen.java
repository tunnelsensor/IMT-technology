package com.senne.imttech.client.resources;

import com.senne.imttech.ImtTech;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.resources.MachineMenu;
import com.senne.imttech.resources.SieveBlockEntity;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

/**
 * Het scherm van het zeefblok, de smelter en de gietvorm (hoofdstuk 178, "zoals Mekanism"): vakjes met een pijl die vol
 * loopt, een meter voor het water of het gesmolten ijzer (met het getal erbij als je erboven staat) en onderaan wat de
 * machine doet of waarom hij wacht. Dezelfde achtergrond en kleuren als het scherm van de Electric Furnace.
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "textures/gui/charger.png");
    private static final int FRAME = HudStyle.argb(255, 0x465460);
    private static final int WELL = HudStyle.argb(255, 0x0E1216);
    private static final int SLOT = HudStyle.argb(255, 0x141A20);
    private static final int WATER = HudStyle.argb(255, 0x3A7BD5);
    private static final int WATER_TOP = HudStyle.argb(255, 0x7FB2FF);
    private static final int IRON = HudStyle.argb(255, 0xFF8A2A);
    private static final int IRON_TOP = HudStyle.argb(255, 0xFFD25A);
    private static final int ARROW_W = 26, ARROW_H = 11;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = -1000;
    }

    /** Waar de meter staat: x, y, breedte, hoogte (relatief aan het scherm). */
    private int[] meter() {
        return switch (menu.kind()) {
            case MachineMenu.SIEVE -> new int[] {10, 18, 12, 50};
            case MachineMenu.SMELTER -> new int[] {118, 18, 20, 50};
            default -> new int[] {56, 18, 20, 50};
        };
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight, 256, 256);
        int[] m = meter();
        boolean water = menu.kind() == MachineMenu.SIEVE;
        gauge(g, x + m[0], y + m[1], m[2], m[3], menu.fraction(0), water ? WATER : IRON, water ? WATER_TOP : IRON_TOP);
        switch (menu.kind()) {
            case MachineMenu.SIEVE -> {
                slot(g, x + MachineMenu.SIEVE_IN_X, y + MachineMenu.SIEVE_IN_Y);
                slot(g, x + MachineMenu.SIEVE_MESH_X, y + MachineMenu.SIEVE_MESH_Y);
                for (int i = 0; i < SieveBlockEntity.SLOT_COUNT - SieveBlockEntity.FIRST_OUT; i++) {
                    slot(g, x + MachineMenu.SIEVE_OUT_X + (i % 4) * 18, y + MachineMenu.SIEVE_OUT_Y + (i / 4) * 18);
                }
                arrow(g, x + 60, y + 33, menu.fraction(2));
            }
            case MachineMenu.SMELTER -> {
                slot(g, x + MachineMenu.SMELTER_IN_X, y + MachineMenu.SMELTER_IN_Y);
                arrow(g, x + 74, y + 37, menu.fraction(2));
            }
            default -> {
                slot(g, x + MachineMenu.CAST_OUT_X, y + MachineMenu.CAST_OUT_Y);
                arrow(g, x + 84, y + 37, menu.fraction(2));
            }
        }
    }

    /** Een meter: een donker kokertje dat van onderaf vol loopt, met een lichte rand bovenaan de vloeistof. */
    private static void gauge(GuiGraphics g, int x, int y, int w, int h, float fill, int colour, int top) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, FRAME);
        g.fill(x, y, x + w, y + h, WELL);
        int filled = Math.round(h * fill);
        if (filled > 0) {
            g.fill(x, y + h - filled, x + w, y + h, colour);
            g.fill(x, y + h - filled, x + w, y + h - filled + 1, top);
        }
        for (int i = 1; i < 5; i++) {
            g.fill(x + w - 3, y + h * i / 5, x + w, y + h * i / 5 + 1, FRAME);
        }
    }

    private static void arrow(GuiGraphics g, int x, int y, float progress) {
        int shaft = ARROW_W - 7;
        int middle = y + ARROW_H / 2;
        g.fill(x, middle - 2, x + shaft, middle + 3, WELL);
        for (int i = 0; i < 7; i++) {
            g.fill(x + shaft + i, middle - 5 + i, x + shaft + i + 1, middle + 6 - i, WELL);
        }
        int filled = Math.round(ARROW_W * progress);
        g.fill(x, middle - 2, x + Math.min(filled, shaft), middle + 3, IRON);
        for (int i = 0; i < 7 && shaft + i < filled; i++) {
            g.fill(x + shaft + i, middle - 5 + i, x + shaft + i + 1, middle + 6 - i, IRON);
        }
    }

    private static void slot(GuiGraphics g, int itemX, int itemY) {
        g.fill(itemX - 1, itemY - 1, itemX + 17, itemY + 17, SLOT);
        g.renderOutline(itemX - 1, itemY - 1, 18, 18, FRAME);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int[] m = meter();
        if (mouseX >= leftPos + m[0] && mouseX < leftPos + m[0] + m[2] && mouseY >= topPos + m[1] && mouseY < topPos + m[1] + m[3]) {
            Component fluid = Component.translatable(menu.kind() == MachineMenu.SIEVE ? "screen.imttech.machine.water" : "screen.imttech.machine.iron");
            g.renderTooltip(font, Component.literal(fluid.getString() + ": " + menu.value(0) + " / " + menu.value(1) + " mB"), mouseX, mouseY);
        }
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, HudStyle.argb(230, HudStyle.WHITE), false);
        String key;
        int colour = HudStyle.argb(255, HudStyle.GREEN);
        switch (menu.kind()) {
            case MachineMenu.SIEVE -> {
                if (menu.value(4) == 0) {
                    key = "no_mesh";
                    colour = HudStyle.argb(230, HudStyle.ORANGE);
                } else {
                    key = menu.fraction(2) > 0 ? "sieving" : "sieve_idle";
                    colour = menu.fraction(2) > 0 ? colour : HudStyle.argb(170, HudStyle.WHITE);
                }
            }
            case MachineMenu.SMELTER -> {
                int code = menu.value(4);
                key = switch (code) {
                    case 0 -> "not_formed";
                    case 1 -> "no_nuggets";
                    case 2 -> "full";
                    case 3 -> "no_power";
                    default -> "melting";
                };
                colour = code == 4 ? colour : code == 1 ? HudStyle.argb(170, HudStyle.WHITE) : HudStyle.argb(230, HudStyle.ORANGE);
            }
            default -> {
                boolean hasIngot = !menu.stackInSlot(0).isEmpty();
                key = hasIngot ? "ingot_ready" : menu.value(2) > 0 ? "cooling" : "cast_empty";
                colour = hasIngot || menu.value(2) > 0 ? colour : HudStyle.argb(170, HudStyle.WHITE);
            }
        }
        List<FormattedCharSequence> lines = font.split(Component.translatable("screen.imttech.machine." + key), imageWidth - 16);
        int lineY = 71 - (lines.size() - 1) * 10;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, 8, lineY, colour, false);
            lineY += 10;
        }
    }
}
