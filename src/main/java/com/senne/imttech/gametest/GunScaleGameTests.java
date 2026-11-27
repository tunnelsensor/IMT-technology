package com.senne.imttech.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.senne.imttech.ImtTech;
import com.senne.imttech.guns.FirearmType;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hoofdstuk 105, jouw melding: "de verhouding van de guns is niet super, de glock zeker met barrel is veel te groot, maak
 * die kleiner, de ander guns zijn redelijk klein maak die groter". Sindsdien wordt elk vuurwapen op dezelfde maat
 * getekend (FirearmType.DRAWN_SCALE): elk model is op ware grootte, dus zo kloppen de verhoudingen vanzelf. Deze test
 * kijkt in de modellen (models/item/*.json, gemaakt door tools/generate_gun_models.py en generate_weapon_models.py) of
 * dat zo blijft: past iemand later één wapen aan, dan zie je het hier.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class GunScaleGameTests {
    private GunScaleGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** De houdingen ("display") van het model van dit item. */
    private static JsonObject display(String item) {
        String path = "/assets/" + ImtTech.MODID + "/models/item/" + item + ".json";
        try (InputStream in = GunScaleGameTests.class.getResourceAsStream(path)) {
            check(in != null, "Het model " + path + " is er niet");
            JsonObject model = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            check(model.has("display"), "Het model van " + item + " heeft geen houdingen (display)");
            return model.getAsJsonObject("display");
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Het model van " + item + " kon niet gelezen worden: " + e.getMessage());
        }
    }

    /** Hoe groot het item in deze houding is (de drie getallen van "scale" moeten gelijk zijn). */
    private static float scale(JsonObject display, String item, String context) {
        check(display.has(context), "Het model van " + item + " heeft geen houding " + context);
        var scale = display.getAsJsonObject(context).getAsJsonArray("scale");
        float x = scale.get(0).getAsFloat();
        check(scale.get(1).getAsFloat() == x && scale.get(2).getAsFloat() == x,
                "De " + item + " is in " + context + " niet in alle richtingen even groot: " + scale);
        return x;
    }

    /**
     * Elk vuurwapen in de hand (derde persoon, links en rechts) op FirearmType.DRAWN_SCALE (0,37), en op de grond 0,8 keer
     * zo groot. Vroeger was de Glock 0,75 (met een demper even lang als een MP5) en de lange wapens 0,30 tot 0,36. De
     * lasergeweren (geen modellen op ware grootte): het laserpistool 0,5 (ongeveer zo lang als de Glock), de drie lange
     * 0,75.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "gunscale")
    public static void every_firearm_is_drawn_on_one_ruler(GameTestHelper helper) {
        for (FirearmType type : FirearmType.values()) {
            JsonObject display = display(type.id);
            for (String hand : new String[]{"thirdperson_righthand", "thirdperson_lefthand"}) {
                float drawn = scale(display, type.id, hand);
                check(Math.abs(drawn - FirearmType.DRAWN_SCALE) < 1.0e-4f, "De " + type.id + " is in " + hand + " " + drawn
                        + " groot in plaats van " + FirearmType.DRAWN_SCALE + " (zoals elk vuurwapen)");
            }
            float ground = scale(display, type.id, "ground");
            check(Math.abs(ground - FirearmType.DRAWN_SCALE * 0.8f) < 2.0e-3f, "De " + type.id + " is op de grond " + ground
                    + " groot in plaats van " + FirearmType.DRAWN_SCALE * 0.8f);
        }
        String[] lasers = {"laser_pistol", "laser_rifle", "laser_sniper", "laser_shotgun"};
        float[] sizes = {0.5f, 0.75f, 0.75f, 0.75f};
        for (int i = 0; i < lasers.length; i++) {
            float drawn = scale(display(lasers[i]), lasers[i], "thirdperson_righthand");
            check(Math.abs(drawn - sizes[i]) < 1.0e-4f, "De " + lasers[i] + " is in je hand " + drawn + " groot in plaats van "
                    + sizes[i]);
        }
        helper.succeed();
    }

    /** De hoekpunten van een OBJ-model van de AWP (models/firearm/awp), in pixels van het model (16 per blok). */
    private static List<float[]> vertices(String obj) {
        String path = "/assets/" + ImtTech.MODID + "/models/firearm/awp/" + obj + ".obj";
        List<float[]> points = new ArrayList<>();
        try (InputStream in = GunScaleGameTests.class.getResourceAsStream(path)) {
            check(in != null, "Het model " + path + " is er niet");
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (line.startsWith("v ")) {
                    String[] parts = line.trim().split("\\s+");
                    points.add(new float[]{Float.parseFloat(parts[1]) * 16.0f, Float.parseFloat(parts[2]) * 16.0f,
                            Float.parseFloat(parts[3]) * 16.0f});
                }
            }
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Het model " + path + " kon niet gelezen worden: " + e.getMessage());
        }
        check(!points.isEmpty(), "Het model " + path + " heeft geen hoekpunten");
        return points;
    }

    /**
     * Hoofdstuk 140, jouw melding: "de sniper zonder scope zen ironsite is net iets te dik waardoor je te weinig ziet".
     *
     * Je oog zit bij de AWP maar 10 pixels achter de keep (bij de AK-47 21), dus de keep is op je scherm twee keer zo dik
     * als hij in het model is. Hij was 1,6 pixels breed en stak 0,32 boven de vizierlijn uit; nu 1,0 en 0,22. De gleuf
     * ertussen (0,44) blijft: daar kijk je doorheen. De keep is het enige van de kast dat boven y = 16,2 uitkomt.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "gunscale")
    public static void awp_iron_sight_stays_thin(GameTestHelper helper) {
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        // De binnenkanten van de twee paaltjes: het dichtst bij het midden (x = 8) aan elke kant.
        float leftInner = -Float.MAX_VALUE;
        float rightInner = Float.MAX_VALUE;
        int count = 0;
        for (float[] p : vertices("frame")) {
            if (p[1] < 16.2f || p[2] < 7.4f || p[2] > 8.0f) {
                continue;
            }
            count++;
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            maxY = Math.max(maxY, p[1]);
            if (p[0] < 8.0f) {
                leftInner = Math.max(leftInner, p[0]);
            } else {
                rightInner = Math.min(rightInner, p[0]);
            }
        }
        check(count > 0, "De keep van de AWP staat niet meer waar de test hem zoekt (boven y = 16,2, z van 7,4 tot 8,0)");
        check(maxX - minX <= 1.05f, "De keep van de AWP is " + (maxX - minX) + " pixels breed: breder dan 1,05 bedekt hij je doel");
        check(maxY <= 16.85f, "De keep van de AWP komt tot y = " + maxY + ": hoger dan 16,85 bedekt hij je doel");
        check(rightInner - leftInner >= 0.4f, "De gleuf in de keep van de AWP is nog maar " + (rightInner - leftInner)
                + " pixels breed: daar kijk je doorheen");
        helper.succeed();
    }

    /**
     * Hoe breed en hoe hoog dit model in een vakje van je inventaris staat, in pixels van dat vakje (16 bij 16), en waar zijn
     * midden ligt: {breedte, hoogte, midden x, midden y}. Minecraft doet met elk hoekpunt: verschuiving + draaiing *
     * (schaal * (punt - 8)), met de schaal dus langs de assen van het model, voor de draaiing (ItemTransform.apply).
     */
    private static float[] inSlot(JsonObject pose, List<float[]> points) {
        var rotation = pose.getAsJsonArray("rotation");
        var translation = pose.getAsJsonArray("translation");
        var scale = pose.getAsJsonArray("scale");
        org.joml.Quaternionf turn = new org.joml.Quaternionf().rotationXYZ(
                (float) Math.toRadians(rotation.get(0).getAsFloat()), (float) Math.toRadians(rotation.get(1).getAsFloat()),
                (float) Math.toRadians(rotation.get(2).getAsFloat()));
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        org.joml.Vector3f point = new org.joml.Vector3f();
        for (float[] p : points) {
            point.set(scale.get(0).getAsFloat() * (p[0] - 8.0f), scale.get(1).getAsFloat() * (p[1] - 8.0f),
                    scale.get(2).getAsFloat() * (p[2] - 8.0f));
            turn.transform(point);
            float x = point.x + translation.get(0).getAsFloat();
            float y = point.y + translation.get(1).getAsFloat();
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        return new float[]{maxX - minX, maxY - minY, (minX + maxX) / 2.0f, (minY + maxY) / 2.0f};
    }

    /**
     * Hoofdstuk 140, jouw melding: "de awp mags zijn niet even breed in de inventory, de breedste ziet er het beste uit".
     *
     * Elk magazijn kreeg zijn eigen maat, zo groot als in een vakje past. Het lange magazijn is bijna twee keer zo hoog,
     * dus dat werd veel kleiner getekend, en daardoor ook smal: 7,9 pixels tegen 13,5 voor het gewone. Nu zijn ze alle
     * vier (gewoon en lang, vol en leeg) even breed; het lange is daarvoor in de hoogte samengedrukt. Een item frame
     * ("fixed") toont hetzelfde plaatje.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "gunscale")
    public static void awp_magazines_are_equally_wide_in_the_inventory(GameTestHelper helper) {
        String[] items = {"awp_magazine", "awp_magazine_empty", "awp_extended_magazine", "awp_extended_magazine_empty"};
        String[] models = {"magazine", "magazine_empty", "magazine_extended", "magazine_extended_empty"};
        float width = 0.0f;
        for (int i = 0; i < items.length; i++) {
            JsonObject display = display(items[i]);
            check(display.has("gui") && display.has("fixed"), "Het model van " + items[i] + " mist de houding gui of fixed");
            check(display.get("gui").equals(display.get("fixed")), "Het " + items[i]
                    + " staat in een item frame anders dan in je inventaris");
            float[] box = inSlot(display.getAsJsonObject("gui"), vertices(models[i]));
            if (i == 0) {
                width = box[0];
                check(width > 12.0f, "Het gewone magazijn van de AWP is in je inventaris nog maar " + width + " pixels breed");
            }
            check(Math.abs(box[0] - width) < 0.05f, "Het " + items[i] + " is in je inventaris " + box[0]
                    + " pixels breed en het gewone magazijn " + width + ": ze horen even breed te zijn");
            check(box[1] <= 16.0f, "Het " + items[i] + " is in je inventaris " + box[1] + " pixels hoog: meer dan een vakje");
            check(Math.abs(box[2]) < 0.6f && Math.abs(box[3]) < 0.6f, "Het " + items[i]
                    + " staat niet midden in zijn vakje: " + box[2] + ", " + box[3]);
        }
        helper.succeed();
    }
}
