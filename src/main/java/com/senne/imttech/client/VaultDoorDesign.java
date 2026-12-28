package com.senne.imttech.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.senne.imttech.ImtTech;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Het ontwerp van een security door van een bepaalde maat: een eigen blastdeur in de stijl van sciencefictionfilms. Gemaakt
 * per maat (16 pixels per blok) en onthouden. Getekend wordt de linkerhelft (muur links, middennaad rechts); de rechterhelft
 * is het spiegelbeeld. Een grotere deur krijgt een groter slot, meer ribben, schuine schoren en een gestreepte voet.
 */
final class VaultDoorDesign {
    private VaultDoorDesign() {}

    private static final int DARK = 0x1E2126, GROOVE = 0x30343B, BASE = 0x5C626C, PLATE = 0x747B85, LIGHT = 0xA2AAB4,
            YELLOW = 0xC89A28, RED = 0xD83428;
    private static final Map<Long, ResourceLocation> MADE = new HashMap<>();

    static ResourceLocation texture(int gap, int rows) {
        return MADE.computeIfAbsent((long) gap << 16 | rows, key -> {
            int w = gap * 8, h = rows * 16;
            NativeImage image = new NativeImage(w, h, false);
            int[][] pixels = draw(w, h);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int rgb = pixels[y][x];
                    image.setPixelRGBA(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF);
                }
            }
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "dynamic/security_door_" + gap + "x" + rows);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
            return id;
        });
    }

    /** De linkerhelft: {@code w} breed (van de muur tot de naad), {@code h} hoog. */
    private static int[][] draw(int w, int h) {
        int[][] p = new int[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                p[y][x] = shade(BASE, (x * 31 + y * 17 + x * y * 7) % 7 - 3);
            }
        }
        // Buitenrand.
        rect(p, 0, 0, w - 1, 1, DARK);
        rect(p, 0, h - 2, w - 1, h - 1, DARK);
        rect(p, 0, 0, 1, h - 1, DARK);
        rect(p, 0, 2, w - 1, 2, LIGHT);
        // Eén grote plaat per helft, met afgeschuinde hoeken.
        int x1 = w - 4;
        plate(p, 3, 4, x1, h - 5, Math.max(1, Math.min(w, h) / 4), PLATE);
        // Schuine schoren naar het midden.
        int mid = h / 2;
        if (w >= 24 && h >= 32) {
            brace(p, 5, 7, x1, mid);
            brace(p, 5, h - 8, x1, mid);
        }
        // Ribben: meer bij een hogere deur.
        if (h >= 32) {
            for (int y : new int[] {h / 4, h * 3 / 4}) {
                rect(p, 6, y, w - 7, y + 1, DARK);
                rect(p, 6, y + 2, w - 7, y + 2, LIGHT);
            }
        }
        // Verticale stijlen bij een brede deur.
        for (int x = w - 28; x > 10; x -= 24) {
            rect(p, x, 6, x + 1, h - 7, GROOVE);
            rect(p, x + 2, 6, x + 2, h - 7, LIGHT);
        }
        // Gestreepte voet.
        if (h >= 32) {
            for (int y = h - 9; y <= h - 5; y++) {
                for (int x = 5; x < w - 5; x++) {
                    p[y][x] = (x + y) / 4 % 2 == 0 ? YELLOW : DARK;
                }
            }
        }
        // Het slot op de naad: een halve achthoek die met de deur meegroeit.
        int r = Math.max(3, Math.min(40, (int) (Math.min(w, h / 2) * 0.62f)));
        for (int y = mid - r; y < mid + r; y++) {
            for (int x = w - r; x < w; x++) {
                if (x < 0 || y < 0 || y >= h) {
                    continue;
                }
                int dx = w - 1 - x, dy = Math.abs(y < mid ? mid - 1 - y : y - mid);
                int d = Math.max(Math.max(dx, dy), (int) ((dx + dy) * 0.72f));
                if (d < r) {
                    p[y][x] = d >= r - 1 ? DARK : d >= r - 3 ? LIGHT : d >= r * 0.55f ? PLATE : d >= r * 0.4f ? DARK : GROOVE;
                }
            }
        }
        // Rood licht in het slot, en de middennaad.
        int bar = Math.max(1, r / 4);
        rect(p, w - 1 - bar * 2, mid - (r > 8 ? 2 : 1), w - 2, mid + (r > 8 ? 1 : 0), RED);
        rect(p, w - 2, 0, w - 2, h - 1, LIGHT);
        rect(p, w - 1, 0, w - 1, h - 1, DARK);
        return p;
    }

    private static int shade(int rgb, int by) {
        int r = Math.max(0, Math.min(255, (rgb >> 16 & 0xFF) + by));
        int g = Math.max(0, Math.min(255, (rgb >> 8 & 0xFF) + by));
        int b = Math.max(0, Math.min(255, (rgb & 0xFF) + by));
        return r << 16 | g << 8 | b;
    }

    private static void rect(int[][] p, int x0, int y0, int x1, int y1, int colour) {
        for (int y = Math.max(0, y0); y <= Math.min(p.length - 1, y1); y++) {
            for (int x = Math.max(0, x0); x <= Math.min(p[0].length - 1, x1); x++) {
                p[y][x] = colour;
            }
        }
    }

    /** Een verhoogde plaat: licht boven en links, donker onder en rechts. */
    private static void plate(int[][] p, int x0, int y0, int x1, int y1, int cut, int fill) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (!inside(x, y, x0, y0, x1, y1, cut)) {
                    continue;
                }
                boolean lit = !inside(x, y - 1, x0, y0, x1, y1, cut) || !inside(x - 1, y, x0, y0, x1, y1, cut);
                boolean shadow = !inside(x, y + 1, x0, y0, x1, y1, cut) || !inside(x + 1, y, x0, y0, x1, y1, cut);
                p[y][x] = lit ? LIGHT : shadow ? DARK : shade(fill, (x * 13 + y * 29) % 5 - 2);
            }
        }
    }

    private static boolean inside(int x, int y, int x0, int y0, int x1, int y1, int cut) {
        return x >= x0 && x <= x1 && y >= y0 && y <= y1 && Math.min(x - x0, x1 - x) + Math.min(y - y0, y1 - y) >= cut;
    }

    private static void brace(int[][] p, int x0, int y0, int x1, int y1) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / Math.max(1, steps), y = y0 + (y1 - y0) * i / Math.max(1, steps);
            rect(p, x, y - 1, x + 1, y - 1, LIGHT);
            rect(p, x, y, x + 1, y + 1, GROOVE);
            rect(p, x, y + 2, x + 1, y + 2, DARK);
        }
    }
}
