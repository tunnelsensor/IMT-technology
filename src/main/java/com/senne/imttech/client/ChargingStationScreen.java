package com.senne.imttech.client;

import com.senne.imttech.weapons.PowerBankItem;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.ImtTech;
import com.senne.imttech.config.NumberStyle;
import com.senne.imttech.config.Numbers;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.station.ChargingStationMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Het scherm van het laadstation. De achtergrond is een plaatje (textures/gui/charging_station.png); de balk tekenen
 * we er zelf overheen. Sinds hoofdstuk 54 (jouw notitie) is het kaal: links de balk met wat het station heeft, in het
 * midden het vakje voor de bril (of een energiecel) met ernaast hoe vol die is. Geen redstone-vakje, geen balk onder
 * de bril en geen upgrade-pijl meer: upgrades bouw je in aan de harnas-werkbank. Sinds hoofdstuk 83 (jouw wens) zegt het
 * scherm daar ook niets meer over: de oranje regel "Upgrades: on the Suit Workbench" is weg. Sinds hoofdstuk 84 staat er
 * niets naast een leeg vakje, en staat "GLASSES OR CELL" in het midden onder het vakje.
 */
public class ChargingStationScreen extends AbstractContainerScreen<ChargingStationMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "textures/gui/charging_station.png");

    // De plek van de balk (moet kloppen met het plaatje).
    private static final int STATION_BAR_X = 10, STATION_BAR_Y = 17, STATION_BAR_W = 10, STATION_BAR_H = 52;

    public ChargingStationScreen(ChargingStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    /** De achtergrond: eerst het plaatje, dan onze eigen balk erover. */
    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight, 256, 256);

        // Energie van het station: verticale balk die van onder naar boven vult.
        int stationFill = Math.round(STATION_BAR_H * menu.getStationEnergyFraction());
        if (stationFill > 0) {
            g.fillGradient(x + STATION_BAR_X, y + STATION_BAR_Y + STATION_BAR_H - stationFill,
                    x + STATION_BAR_X + STATION_BAR_W, y + STATION_BAR_Y + STATION_BAR_H,
                    HudStyle.argb(255, 0x7FEBFF), HudStyle.argb(255, 0x1283B5));
        }
    }

    /** Titels in I.M.T-blauw, onder het vakje wat erin kan, en naast het vakje hoe vol de bril (of de cel) is. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, HudStyle.argb(255, HudStyle.CYAN), false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, HudStyle.argb(255, 0x9FC9D6), false);
        int dim = HudStyle.argb(170, HudStyle.WHITE);
        // "GLASSES OR CELL" mooi in het midden onder het vakje (hoofdstuk 84, jouw wens). Het midden van het vakje is
        // GLASSES_X + 8 (een vakje is 16 breed); de tekst is klein (75%), dus we schuiven hem de helft van zijn kleine
        // breedte naar links. Min 1: font.width telt na de laatste letter nog een lege kolom mee.
        String slotLabel = Component.translatable("screen.imttech.station.slot_glasses").getString().toUpperCase();
        small(g, slotLabel, ChargingStationMenu.GLASSES_X + 8 - (font.width(slotLabel) - 1) * 0.75f / 2.0f,
                ChargingStationMenu.GLASSES_Y + 20, dim);
        ItemStack glasses = menu.getGlasses();
        int textX = ChargingStationMenu.GLASSES_X + 24;
        if (ImtData.isGlasses(glasses)) {
            // Twee regels (hoofdstuk 66): het kopje erboven, de getallen eronder, zoals je getallen wilt zien. Op één regel liep
            // "I.M.T energy: 10000 / 10000 FE" rechts buiten het scherm; past het getal nog niet, dan kort ("100k / 100k").
            small(g, Component.translatable("screen.imttech.station.glasses_label").getString().toUpperCase(), textX,
                    ChargingStationMenu.GLASSES_Y - 5, dim);
            int energy = ImtData.getEnergy(glasses);
            int max = ImtData.getMaxEnergy(glasses);
            String numbers = Numbers.amount(energy) + " / " + Numbers.amount(max);
            if (font.width(numbers) * 0.75f > imageWidth - 7 - textX) {
                numbers = NumberStyle.SHORT.format(energy) + " / " + NumberStyle.SHORT.format(max);
            }
            small(g, numbers, textX, ChargingStationMenu.GLASSES_Y + 2, HudStyle.argb(230, HudStyle.WHITE));
            HudStyle.bar(g, textX, ChargingStationMenu.GLASSES_Y + 11, 60, 3, ImtData.getEnergyFraction(glasses), HudStyle.CYAN);
        } else if (glasses.getItem() instanceof com.senne.imttech.weapons.PowerBankItem bank) {
            String numbers = NumberStyle.SHORT.format(PowerBankItem.energy(glasses)) + " / " + NumberStyle.SHORT.format(bank.capacity());
            small(g, numbers, textX, ChargingStationMenu.GLASSES_Y + 2, HudStyle.argb(230, HudStyle.WHITE));
            HudStyle.bar(g, textX, ChargingStationMenu.GLASSES_Y + 11, 60, 3,
                    PowerBankItem.energy(glasses) / (float) bank.capacity(), HudStyle.CYAN);
        } else if (glasses.getItem() instanceof com.senne.imttech.weapons.EnergyCellItem) {
            small(g, glasses.getHoverName().getString(), textX, ChargingStationMenu.GLASSES_Y + 2, HudStyle.argb(230, HudStyle.WHITE));
        }
        // Is het vakje leeg, dan staat er niets naast (hoofdstuk 84): "Put your glasses (or an energy cell) here" liep
        // rechts buiten het scherm, en het opschrift onder het vakje zegt al wat erin kan.
    }

    /** Kleine tekst (75%). De plek mag een kommagetal zijn, zodat tekst precies in het midden kan staan. */
    private void small(GuiGraphics g, String text, float x, float y, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1.0f);
        g.drawString(font, text, 0, 0, colour, false);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (isHovering(STATION_BAR_X, STATION_BAR_Y, STATION_BAR_W, STATION_BAR_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("screen.imttech.station.energy",
                    Numbers.amount(menu.getStationEnergy()), Numbers.amount(menu.getStationCapacity())), mouseX, mouseY);
        }
    }
}
