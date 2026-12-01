package com.senne.imttech.client.zoom;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Inzoomen op een blok (hoofdstuk 170 en 171, jouw wens: "zorg dat het niet buiten het paneel gaat maar dat je camera wel
 * inzoomt dus dat alles groter is, het is dus nog een soort GUI maar de andere spelers rondom zien de gebeurtenissen live op
 * het blok").
 *
 * Zolang er een {@link View} actief is, staat de camera van JOUW spel recht voor de voorkant van een blok (een codepaneel of
 * een keycardlezer), en kijkt hij er loodrecht naar met een smal beeld (zie mixin/CameraMixin en {@link #onComputeFov}). De
 * wereld wordt gewoon getekend, dus wat je ziet is het echte blok met zijn renderer: dezelfde stof, afdrukken en draden die
 * de spelers in de buurt op gewone grootte zien. Je eigen hand en de HUD zijn even weg; het scherm dat erbij hoort
 * ({@link BlockZoomScreen}) tekent alleen een paar regels uitleg erover.
 *
 * Omdat de camera recht voor het blok staat, is het omrekenen van de muis naar een plek op het blok eenvoudig: het midden
 * van je scherm is het midden van de voorkant, en de rand van je scherm ligt {@code distance * tan(fov / 2)} blokken van
 * het midden (zie {@link #pick}).
 */
public final class BlockZoom {
    private BlockZoom() {}

    /**
     * Wat de camera bekijkt. {@code target}: het midden van de voorkant van het blok (in de wereld), {@code facing}: de kant
     * waar die voorkant naartoe kijkt, {@code distance}: hoe ver de camera ervoor staat (blokken), {@code fov}: hoe hoog het
     * beeld is (graden, zoals de FOV-instelling van Minecraft).
     */
    public record View(BlockPos pos, Vec3 target, Direction facing, double distance, double fov) {
        /** Waar de camera staat: recht voor de voorkant. */
        public Vec3 cameraPos() {
            return target.add(facing.getStepX() * distance, facing.getStepY() * distance, facing.getStepZ() * distance);
        }

        /** De kijkrichting van de camera (yaw): naar de voorkant toe, dus tegen {@code facing} in. */
        public float yaw() {
            return facing.getOpposite().toYRot();
        }

        /** Rechts, voor wie naar de voorkant kijkt (een paneel dat naar het zuiden kijkt: jij kijkt naar het noorden, rechts is het oosten). */
        public Direction right() {
            return facing.getCounterClockWise();
        }

        /** Hoeveel blokken er boven het midden nog in beeld zijn. */
        public double halfHeight() {
            return distance * Math.tan(Math.toRadians(fov / 2.0));
        }
    }

    private static @Nullable View view;
    /** Stond de HUD al uit (F1) voor we inzoomden? Dan laten we hem na afloop ook uit. */
    private static boolean hiddenBefore;

    /**
     * Een view die een vlak van {@code faceHeight} blokken hoog vult (met een beetje rand), recht ervoor. Het midden is
     * {@code target}, de voorkant kijkt naar {@code facing}.
     */
    public static View fitting(BlockPos pos, Vec3 target, Direction facing, double faceHeight) {
        double fov = 30.0;
        double half = faceHeight / 2.0 / 0.82; // de voorkant vult 82% van de hoogte van je scherm
        double distance = half / Math.tan(Math.toRadians(fov / 2.0));
        return new View(pos.immutable(), target, facing, distance, fov);
    }

    public static boolean active() {
        return view != null;
    }

    public static @Nullable View view() {
        return view;
    }

    /** Begin met inzoomen (de HUD gaat uit). */
    public static void start(View next) {
        Minecraft mc = Minecraft.getInstance();
        if (view == null) {
            hiddenBefore = mc.options.hideGui;
        }
        view = next;
        mc.options.hideGui = true;
    }

    /** Stop met inzoomen: de camera gaat terug naar je ogen, de HUD komt terug (als hij aan stond). */
    public static void stop() {
        if (view == null) {
            return;
        }
        view = null;
        Minecraft.getInstance().options.hideGui = hiddenBefore;
    }

    /**
     * De plek op de voorkant (in de wereld) onder de muis. {@code mouseX}/{@code mouseY} en {@code width}/{@code height} in
     * schermpunten (zoals een Screen ze krijgt). Null als er geen view is.
     */
    public static @Nullable Vec3 pick(double mouseX, double mouseY, int width, int height) {
        View current = view;
        if (current == null || width <= 0 || height <= 0) {
            return null;
        }
        double nx = mouseX / width * 2.0 - 1.0;
        double ny = 1.0 - mouseY / height * 2.0;
        double half = current.halfHeight();
        double aspect = width / (double) height;
        Direction right = current.right();
        return current.target().add(right.getStepX() * nx * half * aspect, ny * half, right.getStepZ() * nx * half * aspect);
    }

    /**
     * Een plek op de voorkant als pixels van het blok, zoals je hem van voren ziet: {@code [0]} van links naar rechts,
     * {@code [1]} van boven naar beneden (0 tot 16). Dezelfde maat als CodePanelBlock.keyAt.
     */
    public static double[] pixels(BlockPos pos, Direction facing, Vec3 at) {
        Direction right = facing.getCounterClockWise();
        double across = (at.x - (pos.getX() + 0.5)) * right.getStepX() + (at.z - (pos.getZ() + 0.5)) * right.getStepZ();
        return new double[] {8.0 + across * 16.0, 16.0 - (at.y - pos.getY()) * 16.0};
    }

    // ================================================================ Wat het spel ervan merkt

    /** Het smalle beeld van de view (laatste in de rij, zodat niets het daarna nog verandert). */
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        View current = view;
        if (current != null) {
            event.setFOV(current.fov());
        }
    }

    /** Je eigen hand niet tekenen: je kijkt van dichtbij naar het blok. */
    public static void onRenderHand(RenderHandEvent event) {
        if (view != null) {
            event.setCanceled(true);
        }
    }
}
