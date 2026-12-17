package com.senne.imttech.howto.scenes;

import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Hoofdstuk 149 (jouw wens: "mergable securitycores for bigger bases/range"): twee security cores samenvoegen met Settings >
 * Merge..., en ze weer ontkoppelen.
 */
public final class MergeScenes {
    private MergeScenes() {}

    public static List<HowToScene> merging() {
        HowToSceneBuilder s = new HowToSceneBuilder("merging_cores", "Merging cores").plate(11, 6);
        BlockPos core = new BlockPos(1, 1, 2);
        BlockPos gen = new BlockPos(0, 1, 2);
        BlockPos other = new BlockPos(9, 1, 2);
        BlockPos otherGen = new BlockPos(10, 1, 2);
        Vec3 coreTop = HowToSceneBuilder.top(core);
        Vec3 otherTop = HowToSceneBuilder.top(other);
        s.idle(8);
        s.chapter("Two cores, two zones");
        s.place(core, SecurityScenes.core(Direction.SOUTH, true));
        s.idle(4);
        s.place(gen, PowerScenes.heat(Direction.WEST));
        s.idle(6);
        s.place(other, SecurityScenes.core(Direction.SOUTH, true));
        s.idle(4);
        s.place(otherGen, PowerScenes.heat(Direction.EAST));
        s.idle(8);
        s.outline(110, new BlockPos(0, 1, 0), new BlockPos(5, 3, 5), HowToSceneBuilder.CYAN);
        s.outline(110, new BlockPos(6, 1, 0), new BlockPos(10, 3, 5), HowToSceneBuilder.CYAN);
        s.text(105, coreTop, Side.RIGHT,
                "A bigger base than one core reaches? Put a *second core* next to it, with its *own zone drawn against the"
                        + " first*. Both must have the *same owner*.");
        s.idle(110);

        s.chapter("Merge...");
        s.text(120, coreTop, Side.RIGHT,
                "At the first core, open *Settings* and press *Merge...*. Type the *IP* and the *password* of the other core."
                        + " Zones that do not touch cannot be merged.");
        s.idle(125);
        s.signal(14, HowToSceneBuilder.CYAN, otherTop, coreTop);
        s.idle(14);
        s.outline(120, new BlockPos(0, 1, 0), new BlockPos(10, 3, 5), HowToSceneBuilder.GREEN);
        s.text(115, coreTop, Side.RIGHT,
                "Now it is *one system*: the IP and password of the first core, *one zone* and the reach of both cores. The"
                        + " trusted players and files of the other core come along.");
        s.idle(120);
        s.text(100, otherTop, Side.LEFT,
                "Its devices, keycards and diagrams keep working on their own. Its IP is free again.");
        s.idle(105);

        s.chapter("Unmerge all");
        s.text(100, coreTop, Side.RIGHT,
                "Changed your mind? In the same window press *Unmerge all*: each core gets its own IP and zone back.");
        s.idle(105);
        return List.of(s.build());
    }
}
