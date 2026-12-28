package com.senne.imttech.client;

import com.senne.imttech.config.NumberStyle;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.network.PowerBankPlugPayload;
import com.senne.imttech.weapons.PowerBankItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Het scherm om een powerbank in je bril te steken (hoofdstuk 177, jouw notitie: "het inpluggen gebeurt via een GUI en je
 * moet het draadje er echt naartoe slepen"). Links de powerbank, rechts je bril, elk met een aansluiting. Sleep de draad van
 * de powerbank naar de aansluiting van de bril om hem in te steken (de bril laadt en is dan uit); sleep de stekker bij de
 * bril weg om hem eruit te halen.
 */
public class PowerBankScreen extends Screen {
    private static final int W = 240, H = 130;
    private static final int BOX_W = 70, BOX_H = 56;
    private static final int GRAB = 7;

    private final int slot;
    /** Sleep je op dit moment de draad? Vanaf de powerbank (true) of de stekker bij de bril (false)? */
    private boolean dragging;
    private double dragX, dragY;

    public PowerBankScreen(int slot) {
        super(Component.translatable("screen.imttech.power_bank.title"));
        this.slot = slot;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private int bankPortX() {
        return left() + 16 + BOX_W;
    }

    private int glassesPortX() {
        return left() + W - 16 - BOX_W;
    }

    private int portY() {
        return top() + 40 + BOX_H / 2;
    }

    private ItemStack bank() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null || slot < 0 || slot >= mc.player.getInventory().getContainerSize()
                ? ItemStack.EMPTY : mc.player.getInventory().getItem(slot);
    }

    private boolean plugged() {
        return PowerBankItem.plugged(bank());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(bank().getItem() instanceof PowerBankItem)) {
            onClose();
        }
    }

    private static boolean near(double x, double y, int px, int py) {
        return Math.abs(x - px) <= GRAB && Math.abs(y - py) <= GRAB;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            boolean plugged = plugged();
            if (!plugged && near(mouseX, mouseY, bankPortX(), portY())
                    || plugged && near(mouseX, mouseY, glassesPortX(), portY())) {
                dragging = true;
                dragX = mouseX;
                dragY = mouseY;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging) {
            dragX = mouseX;
            dragY = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging && button == 0) {
            dragging = false;
            boolean onGlasses = near(mouseX, mouseY, glassesPortX(), portY());
            if (plugged() && !onGlasses) {
                PacketDistributor.sendToServer(new PowerBankPlugPayload(slot, false));
            } else if (!plugged() && onGlasses) {
                PacketDistributor.sendToServer(new PowerBankPlugPayload(slot, true));
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Eerst alles van Screen (achtergrond, knoppen), dan pas ons paneel: anders ligt de vervaging van Minecraft eroverheen.
        super.render(g, mouseX, mouseY, partialTick);
        int l = left(), t = top();
        g.fill(l, t, l + W, t + H, 0xE0101418);
        g.renderOutline(l, t, W, H, 0xFF3FD8FF);
        g.drawCenteredString(font, title, l + W / 2, t + 8, 0xFF3FD8FF);

        ItemStack bank = bank();
        ItemStack glasses = Minecraft.getInstance().player == null ? ItemStack.EMPTY : ImtData.getWornGlasses(Minecraft.getInstance().player);
        boolean plugged = plugged();
        int boxY = t + 40;
        int bankX = l + 16, glassesX = l + W - 16 - BOX_W;

        drawBox(g, bankX, boxY, Component.translatable("screen.imttech.power_bank.bank"),
                bank.getItem() instanceof PowerBankItem item ? PowerBankItem.energy(bank) / (float) item.capacity() : 0,
                bank.getItem() instanceof PowerBankItem item2
                        ? NumberStyle.SHORT.format(PowerBankItem.energy(bank)) + " / " + NumberStyle.SHORT.format(item2.capacity()) : "");
        drawBox(g, glassesX, boxY, Component.translatable("screen.imttech.power_bank.glasses"),
                glasses.isEmpty() ? 0 : ImtData.getEnergyFraction(glasses),
                glasses.isEmpty() ? Component.translatable("screen.imttech.power_bank.no_glasses").getString()
                        : NumberStyle.SHORT.format(ImtData.getEnergy(glasses)) + " / " + NumberStyle.SHORT.format(ImtData.getMaxEnergy(glasses)));

        // De aansluitingen.
        port(g, bankPortX(), portY(), plugged ? 0xFF3FD8FF : 0xFFFFB02E);
        port(g, glassesPortX(), portY(), plugged ? 0xFF3FD8FF : 0xFF66707C);

        // De draad: ingestoken (van poort naar poort), of je sleept hem.
        if (dragging) {
            wire(g, bankPortX(), portY(), (int) dragX, (int) dragY, plugged ? 0xFF3FD8FF : 0xFFFFB02E);
            plug(g, (int) dragX, (int) dragY);
        } else if (plugged) {
            wire(g, bankPortX(), portY(), glassesPortX(), portY(), 0xFF3FD8FF);
            plug(g, glassesPortX(), portY());
        }

        String hint = glasses.isEmpty() ? "screen.imttech.power_bank.hint_no_glasses"
                : plugged ? "screen.imttech.power_bank.hint_plugged" : "screen.imttech.power_bank.hint";
        g.drawCenteredString(font, Component.translatable(hint), l + W / 2, t + H - 22, plugged ? 0xFF7CFF9B : 0xFFB8C0CC);
    }

    /** Alleen donker maken, niet vervagen (dan blijft de wereld en het paneel scherp). */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
    }

    private void drawBox(GuiGraphics g, int x, int y, Component name, float fraction, String numbers) {
        g.fill(x, y, x + BOX_W, y + BOX_H, 0xFF1C222A);
        g.renderOutline(x, y, BOX_W, BOX_H, 0xFF4A5560);
        g.drawCenteredString(font, name, x + BOX_W / 2, y + 6, 0xFFFFFFFF);
        int barX = x + 8, barY = y + 24, barW = BOX_W - 16;
        g.fill(barX, barY, barX + barW, barY + 6, 0xFF0A0D10);
        g.fill(barX, barY, barX + Math.round(barW * Math.max(0, Math.min(1, fraction))), barY + 6, 0xFF3FD8FF);
        g.drawCenteredString(font, numbers, x + BOX_W / 2, y + 36, 0xFFB8C0CC);
    }

    private static void port(GuiGraphics g, int x, int y, int colour) {
        g.fill(x - 4, y - 4, x + 4, y + 4, 0xFF0A0D10);
        g.fill(x - 3, y - 3, x + 3, y + 3, colour);
    }

    private static void plug(GuiGraphics g, int x, int y) {
        g.fill(x - 6, y - 4, x + 2, y + 4, 0xFFD8DEE6);
        g.fill(x - 2, y - 2, x + 6, y + 2, 0xFF8A94A0);
    }

    /** Een draad die een beetje doorhangt, van (x1,y1) naar (x2,y2). */
    private static void wire(GuiGraphics g, int x1, int y1, int x2, int y2, int colour) {
        double length = Math.hypot(x2 - x1, y2 - y1);
        int steps = Math.max(8, (int) length);
        for (int i = 0; i <= steps; i++) {
            double u = (double) i / steps;
            double x = x1 + (x2 - x1) * u;
            double y = y1 + (y2 - y1) * u + Math.min(14, length * 0.12) * 4 * u * (1 - u);
            g.fill((int) x - 1, (int) y - 1, (int) x + 1, (int) y + 1, colour);
        }
    }
}
