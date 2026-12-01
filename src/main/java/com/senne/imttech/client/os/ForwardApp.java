package com.senne.imttech.client.os;

import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.security.os.SystemPassword;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: de app Forward op de Security OS-desktop (jouw wens van 21 november: "dit is een nieuwe app op de seccore
 * namelijk forward. Hier geef je dan per device een IP en PASSWORD in om het te forwarden naar een andere core").
 *
 * <pre>
 *  [This network] [Incoming (1)]                         Transmitter: on
 *  Device          Kind        Forwarded to          Status
 *  Front door      relay       end-base (10.4.2.9)   working
 *  Vault gate      laser gate  -
 *  Lab door        reader      main (10.1.0.4)       waiting for password
 *  ...
 *  [Forward...] [Stop]     Pick a device, then Forward... to send it to another system.
 *  IP [10.4.2.9   ]  Password [door42]  [OK] [Cancel]          (na Forward...)
 * </pre>
 *
 * <ul>
 *   <li><b>This network</b>: de apparaten van deze kern. Forward... vraagt het IP van de andere kern en een wachtwoord dat
 *       je voor deze forward KIEST (hoofdstuk 163, jouw antwoord: "je kiest voor elke forward een eigen wachtwoord"); Stop
 *       haalt de forward weg.</li>
 *   <li><b>Incoming</b>: wat andere kernen naar deze kern forwarden. Accept... vraagt het wachtwoord van een forward die
 *       klaarstaat (daarna werkt hij); Refuse weigert er een; On en Off zetten hem aan of uit.</li>
 * </ul>
 * Alles komt uit de momentopname van de desktop (het stuk "forward", zie Forwards.snapshot). Een wachtwoord gaat één keer naar
 * de server en wordt nergens bewaard. Het wachtwoord dat je kiest, zie je terwijl je het typt (je moet het doorgeven); het
 * wachtwoord dat je bij Accept... typt, staat er in sterretjes.
 */
final class ForwardApp {
    private static final int ROW = 11;

    /** Een knop op het scherm (bij het tekenen onthouden, zodat een klik weet wat hij raakte). */
    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private final SecurityOsScreen screen;
    private final List<Hit> hits = new ArrayList<>();
    private boolean incoming;
    private int scroll;
    private int visibleRows = 1;
    /** De gekozen regel: zijn plek en kanaal (D/P/C), zodat hij gekozen blijft als de lijst ververst. */
    private @Nullable String selected;
    /** Typ je nu (na Forward... of Change...: een IP en een wachtwoord; na Accept...: alleen een wachtwoord)? */
    private boolean typing;
    private @Nullable EditBox ipBox;
    private @Nullable EditBox passwordBox;

    ForwardApp(SecurityOsScreen screen) {
        this.screen = screen;
    }

    private CompoundTag data() {
        return screen.data().getCompound("forward");
    }

    private ListTag rows() {
        return data().getList(incoming ? "in" : "out", Tag.TAG_COMPOUND);
    }

    private static String keyOf(CompoundTag row) {
        return row.getString("D") + "|" + row.getLong("P") + "|" + row.getInt("C");
    }

    private @Nullable CompoundTag selectedRow() {
        if (selected == null) {
            return null;
        }
        for (Tag tag : rows()) {
            if (keyOf((CompoundTag) tag).equals(selected)) {
                return (CompoundTag) tag;
            }
        }
        return null;
    }

    /** Wat een stand van de server betekent (zie Networks.ForwardState), en welke kleur. */
    private static String stateText(String state) {
        return switch (state) {
            case "LIVE" -> "working";
            case "NO_SOURCE" -> "its core is gone";
            case "NO_POWER" -> "its core has no power";
            case "LEFT_NETWORK" -> "left that network";
            case "NO_SYSTEM" -> "no system at that IP";
            case "SELF" -> "same system";
            case "PASSWORD" -> "waiting for password"; // hoofdstuk 163: de andere kern nam hem (nog) niet aan
            case "NO_TRANSMITTER" -> "needs transmitters";
            default -> "";
        };
    }

    private static int stateColour(String state) {
        return switch (state) {
            case "LIVE" -> HudStyle.GREEN;
            case "NO_TRANSMITTER", "PASSWORD" -> HudStyle.ORANGE;
            case "" -> OsDraw.GREY;
            default -> HudStyle.RED;
        };
    }

    // ================================================================ Tekenen

    void render(GuiGraphics g, Font font, SecurityOsScreen.Area a, int mx, int my, float partialTick) {
        hits.clear();
        CompoundTag data = data();
        int x = a.x();
        int y = a.y();
        // De tabs, en rechts of deze kern een transmitter met stroom heeft.
        int inCount = data.getList("in", Tag.TAG_COMPOUND).size();
        int w = OsDraw.button(g, font, x, y, "This network", true, incoming ? OsDraw.GREY : HudStyle.CYAN);
        hits.add(new Hit(x, y, w, OsDraw.BUTTON_H, () -> switchTab(false)));
        String inLabel = "Incoming (" + inCount + ")";
        int w2 = OsDraw.button(g, font, x + w + 3, y, inLabel, true, incoming ? HudStyle.CYAN : OsDraw.GREY);
        hits.add(new Hit(x + w + 3, y, w2, OsDraw.BUTTON_H, () -> switchTab(true)));
        boolean tx = data.getBoolean("tx");
        String txText = "Transmitter: " + (tx ? "on" : "none");
        g.drawString(font, txText, x + a.w() - font.width(txText), y + 2, HudStyle.argb(255, tx ? HudStyle.GREEN : OsDraw.GREY), false);

        // De kolommen.
        int top = y + OsDraw.BUTTON_H + 4;
        int c1 = x + 3;
        int c2 = x + a.w() * 30 / 100;
        int c3 = x + a.w() * 50 / 100;
        int c4 = x + a.w() * 78 / 100;
        int head = HudStyle.argb(255, OsDraw.GREY);
        g.drawString(font, "Device", c1, top, head, false);
        g.drawString(font, "Kind", c2, top, head, false);
        g.drawString(font, incoming ? "From" : "Forwarded to", c3, top, head, false);
        g.drawString(font, "Status", c4, top, head, false);
        int listTop = top + ROW;
        int bottom = a.y() + a.h() - (typing ? 2 * OsDraw.BUTTON_H + 6 : OsDraw.BUTTON_H + 4);
        OsDraw.field(g, x, listTop - 1, x + a.w(), bottom + 1, false);
        ListTag rows = rows();
        visibleRows = Math.max(1, (bottom - listTop) / ROW);
        scroll = Math.max(0, Math.min(scroll, rows.size() - visibleRows));
        for (int i = scroll; i < Math.min(rows.size(), scroll + visibleRows); i++) {
            CompoundTag row = rows.getCompound(i);
            int ry = listTop + (i - scroll) * ROW;
            String key = keyOf(row);
            if (key.equals(selected)) {
                g.fill(x + 1, ry, x + a.w() - 1, ry + ROW, HudStyle.argb(255, 0x1E4A60));
            } else if (OsDraw.inside(mx, my, x, ry, a.w(), ROW)) {
                g.fill(x + 1, ry, x + a.w() - 1, ry + ROW, HudStyle.argb(255, 0x14303D));
            }
            hits.add(new Hit(x, ry, a.w(), ROW, () -> select(key)));
            g.drawString(font, OsDraw.fitRight(font, row.getString("name"), c2 - c1 - 4), c1, ry + 2, HudStyle.argb(255, HudStyle.WHITE), false);
            g.drawString(font, OsDraw.fitRight(font, row.getString("kind"), c3 - c2 - 4), c2, ry + 2, HudStyle.argb(255, 0xCFE3EA), false);
            String where = incoming ? row.getString("from")
                    : row.contains("ip") ? row.getString("host") + " (" + row.getString("ip") + ")" : "-";
            g.drawString(font, OsDraw.fitRight(font, where, c4 - c3 - 4), c3, ry + 2,
                    HudStyle.argb(255, row.contains("ip") || incoming ? HudStyle.CYAN : OsDraw.GREY), false);
            String state = row.getString("st");
            g.drawString(font, OsDraw.fitRight(font, stateText(state), x + a.w() - c4 - 2), c4, ry + 2,
                    HudStyle.argb(255, stateColour(state)), false);
        }
        if (rows.isEmpty()) {
            String hint = incoming ? "No other system forwards a device to this one yet."
                    : "No devices on this network yet.";
            g.drawString(font, hint, x + 6, listTop + 2, HudStyle.argb(255, OsDraw.GREY), false);
        }

        // Onderaan: de knoppen voor de gekozen regel, of het IP en het wachtwoord (bij Incoming alleen een wachtwoord).
        int by = a.y() + a.h() - OsDraw.BUTTON_H;
        CompoundTag pick = selectedRow();
        if (typing && (incoming || pick != null)) {
            renderTyping(g, font, a, incoming ? null : pick, mx, my, partialTick);
            return;
        }
        typing = false;
        int bx = x;
        if (!incoming) {
            boolean forwarded = pick != null && pick.contains("ip");
            bx += button(g, font, bx, by, forwarded ? "Change..." : "Forward...", pick != null, HudStyle.CYAN, this::startTyping) + 3;
            bx += button(g, font, bx, by, "Stop", forwarded, HudStyle.RED, () -> send("fwd_stop", pick)) + 6;
            String hint = pick == null ? "Pick a device, then Forward... to send it to another system."
                    : forwarded && "PASSWORD".equals(pick.getString("st")) ? "The other system types its password: Incoming > Accept..."
                    : forwarded ? "Stop: it is not forwarded anymore."
                    : "Forward...: the IP of the other system, and a password you pick for this forward.";
            g.drawString(font, OsDraw.fitRight(font, hint, x + a.w() - bx), bx, by + 2, HudStyle.argb(255, OsDraw.GREY), false);
        } else {
            // Hoofdstuk 163: hoeveel forwards hier nog op hun wachtwoord wachten (welke, zegt de kern niet).
            int waiting = data.getInt("wait");
            boolean switchable = pick != null && pick.getBoolean("sw") && "LIVE".equals(pick.getString("st"));
            bx += button(g, font, bx, by, "Accept...", true, HudStyle.GREEN, this::startTyping) + 3;
            bx += button(g, font, bx, by, "Refuse", pick != null, HudStyle.RED, () -> send("fwd_refuse", pick)) + 3;
            bx += button(g, font, bx, by, "On", switchable, HudStyle.GREEN, () -> toggle(pick, true)) + 3;
            bx += button(g, font, bx, by, "Off", switchable, HudStyle.ORANGE, () -> toggle(pick, false)) + 6;
            String hint = waiting > 0 ? waiting + (waiting == 1 ? " forward waits" : " forwards wait") + " for a password: Accept..."
                    : pick == null ? "Accept...: type the password of a forward sent to this system."
                    : "Refuse: this system does not take it anymore.";
            g.drawString(font, OsDraw.fitRight(font, hint, x + a.w() - bx), bx, by + 2,
                    HudStyle.argb(255, waiting > 0 ? HudStyle.ORANGE : OsDraw.GREY), false);
        }
    }

    /** Een knop tekenen en (als hij aan staat) onthouden. Geeft zijn breedte. */
    private int button(GuiGraphics g, Font font, int x, int y, String label, boolean enabled, int colour, Runnable action) {
        int w = OsDraw.button(g, font, x, y, label, enabled, colour);
        if (enabled) {
            hits.add(new Hit(x, y, w, OsDraw.BUTTON_H, action));
        }
        return w;
    }

    /**
     * De vakjes met OK en Cancel, onder de lijst. Met een apparaat ({@code pick}): het IP van de andere kern en het wachtwoord
     * dat je voor deze forward kiest. Zonder (Incoming, Accept...): alleen het wachtwoord van een forward die klaarstaat.
     */
    private void renderTyping(GuiGraphics g, Font font, SecurityOsScreen.Area a, @Nullable CompoundTag pick, int mx, int my,
                              float partialTick) {
        int x = a.x();
        int line1 = a.y() + a.h() - 2 * OsDraw.BUTTON_H - 3;
        int line2 = a.y() + a.h() - OsDraw.BUTTON_H;
        String title = pick == null ? "Accept a forward: type the password its owner picked for it."
                : "Forward " + pick.getString("name") + ": the IP of the other system, and a password you pick.";
        g.drawString(font, OsDraw.fitRight(font, title, a.w()), x, line1 + 2, HudStyle.argb(255, HudStyle.WHITE), false);
        EditBox ip = ipBox();
        EditBox password = passwordBox();
        int lx = x;
        if (pick != null) {
            g.drawString(font, "IP", lx, line2 + 2, HudStyle.argb(255, OsDraw.GREY), false);
            lx += font.width("IP") + 4;
            int ipW = font.width("255.255.255.255") + 8;
            OsDraw.field(g, lx, line2, lx + ipW, line2 + OsDraw.BUTTON_H, ip.isFocused());
            ip.setX(lx + 3);
            ip.setY(line2 + 2);
            ip.setWidth(ipW - 6);
            ip.render(g, mx, my, partialTick);
            int ipX = lx;
            hits.add(new Hit(ipX, line2, ipW, OsDraw.BUTTON_H, () -> focus(ip)));
            lx += ipW + 6;
        }
        g.drawString(font, "Password", lx, line2 + 2, HudStyle.argb(255, OsDraw.GREY), false);
        lx += font.width("Password") + 4;
        int pwW = font.width("********") + 10;
        OsDraw.field(g, lx, line2, lx + pwW, line2 + OsDraw.BUTTON_H, password.isFocused());
        password.setX(lx + 3);
        password.setY(line2 + 2);
        password.setWidth(pwW - 6);
        password.render(g, mx, my, partialTick);
        hits.add(new Hit(lx, line2, pwW, OsDraw.BUTTON_H, () -> focus(password)));
        lx += pwW + 6;
        boolean ready = !password.getValue().isEmpty() && (pick == null || !ip.getValue().isBlank());
        lx += button(g, font, lx, line2, "OK", ready, HudStyle.GREEN, this::submit) + 3;
        button(g, font, lx, line2, "Cancel", true, OsDraw.GREY, this::cancel);
    }

    // ================================================================ Doen

    private void switchTab(boolean toIncoming) {
        incoming = toIncoming;
        selected = null;
        scroll = 0;
        cancel();
    }

    private void select(String key) {
        if (!key.equals(selected)) {
            cancel();
        }
        selected = key;
    }

    private void startTyping() {
        if (incoming) {
            // Accept...: alleen het wachtwoord van de forward.
            typing = true;
            passwordBox().setValue("");
            focus(passwordBox());
            return;
        }
        CompoundTag pick = selectedRow();
        if (pick == null) {
            return;
        }
        typing = true;
        ipBox().setValue(pick.contains("ip") ? pick.getString("ip") : "");
        passwordBox().setValue("");
        focus(ipBox());
    }

    private void cancel() {
        typing = false;
        if (passwordBox != null) {
            passwordBox.setValue(""); // een half getypt wachtwoord niet bewaren
        }
        blurBoxes();
    }

    private void submit() {
        if (incoming) {
            // Hoofdstuk 163: het wachtwoord van een forward die hier klaarstaat.
            if (!passwordBox().getValue().isEmpty()) {
                CompoundTag args = new CompoundTag();
                args.putString("pw", passwordBox().getValue());
                screen.send("fwd_accept", args);
            }
            cancel();
            return;
        }
        CompoundTag pick = selectedRow();
        if (pick == null) {
            return;
        }
        CompoundTag args = keyArgs(pick);
        args.putString("ip", ipBox().getValue().strip());
        args.putString("pw", passwordBox().getValue());
        screen.send("fwd_set", args);
        cancel();
    }

    private void toggle(@Nullable CompoundTag pick, boolean on) {
        if (pick == null) {
            return;
        }
        CompoundTag args = keyArgs(pick);
        args.putBoolean("on", on);
        screen.send("fwd_toggle", args);
    }

    private void send(String op, @Nullable CompoundTag pick) {
        if (pick != null) {
            screen.send(op, keyArgs(pick));
        }
    }

    /** De argumenten die het apparaat aanwijzen (zie DeviceKey.save): D, P en C. */
    private static CompoundTag keyArgs(CompoundTag row) {
        CompoundTag args = new CompoundTag();
        args.putString("D", row.getString("D"));
        args.putLong("P", row.getLong("P"));
        args.putInt("C", row.getInt("C"));
        return args;
    }

    // ================================================================ Typen

    private EditBox ipBox() {
        if (ipBox == null) {
            ipBox = new EditBox(Minecraft.getInstance().font, 0, 0, 80, 10, Component.literal("IP"));
            ipBox.setBordered(false);
            ipBox.setMaxLength(com.senne.imttech.security.net.IpAddresses.MAX_LENGTH);
            ipBox.setFilter(value -> value.chars().allMatch(c -> c == '.' || c >= '0' && c <= '9'));
            ipBox.setTextColor(HudStyle.argb(255, HudStyle.WHITE));
        }
        return ipBox;
    }

    private EditBox passwordBox() {
        if (passwordBox == null) {
            passwordBox = new EditBox(Minecraft.getInstance().font, 0, 0, 60, 10, Component.literal("Password"));
            passwordBox.setBordered(false);
            passwordBox.setMaxLength(SystemPassword.MAX_LENGTH);
            passwordBox.setFilter(value -> value.chars().allMatch(c -> c >= 'a' && c <= 'z' || c >= '0' && c <= '9'));
            // Bij Accept... sterretjes in plaats van het wachtwoord (zoals het inlogscherm van de laptop). Het wachtwoord dat
            // je voor een forward kiest (This network), staat er gewoon: je moet het aan de ander doorgeven (hoofdstuk 163).
            passwordBox.setFormatter((text, start) -> FormattedCharSequence.forward(
                    incoming ? "*".repeat(text.length()) : text, Style.EMPTY));
            passwordBox.setTextColor(HudStyle.argb(255, HudStyle.WHITE));
        }
        return passwordBox;
    }

    private void focus(EditBox box) {
        blurBoxes();
        box.setFocused(true);
    }

    private void blurBoxes() {
        if (ipBox != null) {
            ipBox.setFocused(false);
        }
        if (passwordBox != null) {
            passwordBox.setFocused(false);
        }
    }

    // ================================================================ Muis en toetsen

    void mouseClicked(Font font, SecurityOsScreen.Area a, int mx, int my) {
        for (Hit hit : List.copyOf(hits)) {
            if (OsDraw.inside(mx, my, hit.x(), hit.y(), hit.w(), hit.h())) {
                hit.action().run();
                return;
            }
        }
    }

    void mouseScrolled(double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY) * 2);
    }

    boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!typing) {
            return false;
        }
        switch (keyCode) {
            case 257, 335 -> submit(); // enter
            case 256 -> cancel(); // esc: alleen het typen stoppen
            case 258 -> focus(incoming || ipBox().isFocused() ? passwordBox() : ipBox()); // tab: naar het andere vakje
            default -> {
                if (ipBox().isFocused()) {
                    ipBox().keyPressed(keyCode, scanCode, modifiers);
                } else if (passwordBox().isFocused()) {
                    passwordBox().keyPressed(keyCode, scanCode, modifiers);
                }
            }
        }
        return true;
    }

    boolean charTyped(char codePoint, int modifiers) {
        if (!typing) {
            return false;
        }
        if (ipBox().isFocused()) {
            ipBox().charTyped(codePoint, modifiers);
        } else if (passwordBox().isFocused()) {
            passwordBox().charTyped(codePoint, modifiers);
        }
        return true;
    }

    /** Een ander venster kwam bovenop, of dit venster ging dicht: stop met typen (en vergeet het wachtwoord). */
    void blur() {
        cancel();
    }

    // ================================================================ Rondleiding

    /** Alleen voor de screenshot-rondleiding: een tab kiezen, en de regel met deze naam (of niets, met null). */
    void tourSelect(boolean showIncoming, @Nullable String name) {
        incoming = showIncoming;
        selected = null;
        if (name != null) {
            for (Tag tag : rows()) {
                if (((CompoundTag) tag).getString("name").equals(name)) {
                    selected = keyOf((CompoundTag) tag);
                }
            }
        }
    }

    /** Alleen voor de rondleiding: de vakjes openen met dit IP en dit wachtwoord (bij Incoming alleen het wachtwoord). */
    void tourType(String ip, String password) {
        startTyping();
        ipBox().setValue(ip);
        passwordBox().setValue(password);
    }
}
