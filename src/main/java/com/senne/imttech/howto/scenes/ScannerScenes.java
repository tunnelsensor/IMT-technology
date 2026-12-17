package com.senne.imttech.howto.scenes;

import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.logic.InputDeviceBlock;
import com.senne.imttech.logic.InputLight;
import com.senne.imttech.mine.MineRegistry;
import com.senne.imttech.scanner.ScannerRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** How it works voor hoofdstuk 144: de scanners, hun nagemaakte afdruk en oog, de Card Skimmer, de Motion Sensor en de Proximity Mine. */
public final class ScannerScenes {
    private ScannerScenes() {}

    private static BlockState device(net.minecraft.world.level.block.Block block, InputLight light) {
        return block.defaultBlockState().setValue(InputDeviceBlock.FACING, Direction.SOUTH).setValue(InputDeviceBlock.LIGHT, light);
    }

    /** Scanners, kopieën, skimmer en sensor in één animatie. */
    public static List<HowToScene> scanners() {
        HowToSceneBuilder s = new HowToSceneBuilder("scanners", "Scanners, skimmer and motion sensor").plate(7, 4);
        BlockPos scanner = new BlockPos(1, 2, 2);
        BlockPos eye = new BlockPos(3, 2, 2);
        BlockPos motion = new BlockPos(5, 2, 2);
        s.idle(8);
        s.chapter("A reader that knows you");
        s.place(scanner, device(ScannerRegistry.FINGERPRINT_SCANNER.get(), InputLight.OFF));
        s.idle(6);
        s.place(eye, device(ScannerRegistry.EYE_SCANNER.get(), InputLight.OFF));
        s.idle(6);
        Vec3 front = HowToSceneBuilder.face(scanner, Direction.SOUTH);
        s.rightClick(front, ItemStack.EMPTY);
        s.change(scanner, device(ScannerRegistry.FINGERPRINT_SCANNER.get(), InputLight.OK));
        s.text(95, front, Side.RIGHT,
                "A *Fingerprint Scanner* and an *Eye Scanner* know people, not cards. Touch it with an empty hand. The first"
                        + " scan by someone allowed to set it up enrols him; a *Name Tag* with a name adds or removes someone.");
        s.idle(100);
        s.change(scanner, device(ScannerRegistry.FINGERPRINT_SCANNER.get(), InputLight.OFF));

        s.chapter("Your diagram decides");
        s.text(95, HowToSceneBuilder.face(eye, Direction.SOUTH), Side.RIGHT,
                "In a diagram it is a card: *when keycard(\"Lab scanner\")*, then *if card.valid* means the scanner knows you."
                        + " The log shows who it thought it saw.");
        s.idle(100);

        s.chapter("Fake it");
        s.rightClick(HowToSceneBuilder.face(eye, Direction.SOUTH), new ItemStack(ScannerRegistry.EYE_COPY.get()));
        s.change(eye, device(ScannerRegistry.EYE_SCANNER.get(), InputLight.OK));
        s.text(95, HowToSceneBuilder.face(eye, Direction.SOUTH), Side.LEFT,
                "A *Fake Fingerprint* or *Fake Eye*: right-click a player to copy him (an eye only from someone looking at you),"
                        + " then use it on a scanner of the same kind. It thinks you are him. Three uses.");
        s.idle(100);
        s.change(eye, device(ScannerRegistry.EYE_SCANNER.get(), InputLight.OFF));

        s.chapter("Skim a card");
        s.text(95, HowToSceneBuilder.top(eye), Side.LEFT,
                "A *Card Skimmer*: right-click a keycard reader and it records the next card read there. Right-click in the air"
                        + " for a copy. It works until the real card is blocked.");
        s.idle(100);

        s.chapter("Motion sensor");
        s.place(motion, device(ScannerRegistry.MOTION_SENSOR.get(), InputLight.OFF));
        s.idle(6);
        s.change(motion, device(ScannerRegistry.MOTION_SENSOR.get(), InputLight.DENIED));
        s.text(95, HowToSceneBuilder.face(motion, Direction.SOUTH), Side.LEFT,
                "A *Motion Sensor* notices anyone who moves within 8 blocks (not through walls, not when sneaking). A player who is"
                        + " not trusted in your base is an invalid card: put an alarm on it.");
        s.idle(100);
        return List.of(s.build());
    }

    /** De Proximity Mine. */
    public static List<HowToScene> proximityMine() {
        HowToSceneBuilder s = new HowToSceneBuilder("proximity_mine", "Proximity Mine").plate(5, 5);
        BlockPos mine = new BlockPos(2, 1, 2);
        s.idle(8);
        s.chapter("Lay a mine");
        s.place(mine, MineRegistry.PROXIMITY_MINE.get().defaultBlockState());
        s.text(90, HowToSceneBuilder.top(mine), Side.RIGHT,
                "A *Proximity Mine* lies flat on the ground. After 3 seconds it is armed and goes off like a frag when someone steps close.");
        s.idle(95);
        s.chapter("Who sets it off");
        s.rightClick(HowToSceneBuilder.top(mine), ItemStack.EMPTY);
        s.text(95, HowToSceneBuilder.top(mine), Side.LEFT,
                "Sneak and right-click with an empty hand to switch for whom it goes off: strangers (not you and not the trusted"
                        + " players of your base), everyone except you, everyone, or only you.");
        s.idle(100);
        return List.of(s.build());
    }
}
