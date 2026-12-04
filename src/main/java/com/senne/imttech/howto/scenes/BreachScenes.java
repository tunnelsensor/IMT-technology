package com.senne.imttech.howto.scenes;

import com.senne.imttech.bypass.Bypass;
import com.senne.imttech.computer.ComputerBlock;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.logic.InputLight;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.security.HackingLaptopBlock;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * How it works, categorie "Breach" (hoofdstuk 172 tot 174, jouw vraag van 4 december: "doe de how it works uitleg voor de
 * nieuwe hack bij de tab breach"): een pc kraken met de Hacking Laptop, het antwoordsignaal van een Auth Console opvangen,
 * en een computer of gsm kraken met de Bypass Kit. Zoals de andere inbraakuitleg: wat er gebeurt en waarom, nooit het
 * recept (zie de notitie "concepts, not recipes").
 */
public final class BreachScenes {
    private BreachScenes() {}

    private static BlockState computer() {
        return ModBlocks.COMPUTER.get().defaultBlockState().setValue(ComputerBlock.FACING, Direction.SOUTH);
    }

    // ================================================================ 172: een pc kraken met de laptop

    public static List<HowToScene> crackPc() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_pc", "Cracking a PC").plate(6, 5).height(3);
        BlockPos pc = new BlockPos(2, 1, 1);
        BlockPos screen = new BlockPos(3, 1, 1);
        Vec3 you = new Vec3(2.5, 1.0, 3.6);
        ItemStack laptop = new ItemStack(ModItems.HACKING_LAPTOP.get());
        s.idle(6);
        s.place(pc, computer());
        s.idle(4);
        s.place(screen, SecurityItemScenes.monitor(true));
        s.idle(8);
        s.chapter("A PC is a door too");
        s.text(110, HowToSceneBuilder.top(pc), Side.RIGHT,
                "A *computer* opens the desktop of its core, with only the apps it may use. Some can answer *access requests*"
                        + " or show the *auth code*: that makes a PC a way past an Auth Console.");
        s.idle(115);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, laptop), you);
        s.chapter("Guess its password");
        s.rightClick(HowToSceneBuilder.top(pc), laptop);
        s.idle(12);
        s.place(pc.above(), ModBlocks.HACKING_LAPTOP.get().defaultBlockState().setValue(HackingLaptopBlock.FACING, Direction.SOUTH));
        s.sound(ModSounds.IMT_ALERT.get(), 0.5f, 1.0f);
        s.text(130, HowToSceneBuilder.top(pc.above()), Side.RIGHT,
                "The *Hacking Laptop* works on a PC like on a core, but you only need the *password*: the same memory dump, the"
                        + " same likeness of letters. No alarm, but the core's log notices someone breaking in.");
        s.idle(135);
        s.chapter("Ten minutes");
        s.sound(ModSounds.IMT_CONFIRM.get(), 0.5f, 1.0f);
        s.text(120, HowToSceneBuilder.top(screen), Side.RIGHT,
                "Cracked: for *10 minutes* that PC lets you in through its monitor, with exactly the rights it has. Nothing more:"
                        + " it is still not your core.");
        s.idle(125);
        return List.of(s.build());
    }

    // ================================================================ 173: het signaal opvangen

    public static List<HowToScene> signal() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_signal", "Intercepting a signal").plate(5, 5).height(3);
        BlockPos console = new BlockPos(2, 1, 1);
        Vec3 you = new Vec3(2.5, 1.0, 3.6);
        ItemStack kit = new ItemStack(ModItems.BYPASS_KIT.get());
        s.idle(6);
        s.place(console, SecurityItemScenes.console(InputLight.OFF));
        s.idle(8);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), you);
        s.chapter("An answer on its way");
        s.rightClick(HowToSceneBuilder.face(console, Direction.SOUTH), ItemStack.EMPTY);
        s.idle(10);
        s.change(console, SecurityItemScenes.console(InputLight.BUSY));
        s.sound(ModSounds.IMT_NOTIFY.get(), 0.5f, 1.0f);
        s.text(110, HowToSceneBuilder.face(console, Direction.SOUTH), Side.RIGHT,
                "When you ask for access, an answer travels back to the console: *accepted* or *denied*. While yours is still"
                        + " on its way, you can try to catch it and change it.");
        s.idle(115);
        s.chapter("Timing");
        s.rightClick(HowToSceneBuilder.face(console, Direction.SOUTH), kit);
        s.idle(10);
        s.text(140, HowToSceneBuilder.face(console, Direction.SOUTH), Side.RIGHT,
                "With the *Bypass Kit* you see the signal as a pulse running over a bar. Strike when it passes the narrow"
                        + " green window, %s times, each time faster. Too early or too late and it's lost.",
                HowToSceneBuilder.number(Bypass.SIGNAL_ROUNDS));
        s.idle(145);
        s.chapter("All or nothing");
        s.change(console, SecurityItemScenes.console(InputLight.DENIED));
        s.sound(ModSounds.IMT_DENIED.get(), 0.5f, 1.0f);
        s.text(130, HowToSceneBuilder.face(console, Direction.SOUTH), Side.RIGHT,
                "Most tries fail, and a lost signal arrives as *denied*: the diagram behind the console sees a refusal (and may"
                        + " sound the alarm). Caught every time? Then it arrives as *accepted*, by an intercepted signal.");
        s.idle(135);
        return List.of(s.build());
    }

    // ================================================================ 174: de kit op een computer en een gsm

    public static List<HowToScene> kitOnDevices() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_devices", "The Bypass Kit on a PC or phone").plate(6, 5).height(3);
        BlockPos pc = new BlockPos(2, 1, 1);
        Vec3 you = new Vec3(2.5, 1.0, 3.6);
        ItemStack kit = new ItemStack(ModItems.BYPASS_KIT.get());
        ItemStack phone = new ItemStack(ModItems.PHONE.get());
        s.idle(6);
        s.place(pc, computer());
        s.idle(4);
        s.place(pc.east(), SecurityItemScenes.monitor(true));
        s.idle(8);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit), you);
        s.chapter("A PC without a laptop");
        s.rightClick(HowToSceneBuilder.top(pc), kit);
        s.idle(12);
        s.text(120, HowToSceneBuilder.top(pc), Side.RIGHT,
                "No laptop? The *Bypass Kit* listens to the PC's signal instead: the same timing as at an Auth Console. Caught:"
                        + " ten minutes on that PC. Lost: you can't try again for a while.");
        s.idle(125);
        s.chapter("A stolen phone");
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, kit, EquipmentSlot.OFFHAND, phone), you);
        s.idle(10);
        s.text(140, you.add(0, 2.1, 0), Side.RIGHT,
                "A phone is protected by its *PIN*. Hold someone's phone in your other hand and use the kit: catch its signal"
                        + " and it opens without the PIN. Miss and the phone locks itself, and its owner can still block it.");
        s.idle(145);
        return List.of(s.build());
    }
}
