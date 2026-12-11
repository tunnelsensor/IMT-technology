package com.senne.imttech.howto.scenes;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.security.HackingLaptopBlock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * How it works, categorie Breach (hoofdstuk 168): inloggen met een wachtwoord, en de hack in twee animaties.
 * De regel van de hack: uitleggen wat iets is en waarvoor het dient, nooit de commando's na elkaar met de waarden van het
 * voorbeeld. Een pijltje zegt wat een soort regel betekent, nooit welke regel het antwoord is.
 */
public final class HackScenes {
    private HackScenes() {}

    private static Map<BlockPos, BlockState> coreAndLaptop(BlockPos core) {
        Map<BlockPos, BlockState> theirs = new LinkedHashMap<>();
        theirs.put(core, SecurityScenes.core(Direction.SOUTH, true));
        theirs.put(core.east(), SecurityScenes.heat(Direction.SOUTH));
        return theirs;
    }

    // ================================================================ Inloggen met een wachtwoord

    public static List<HowToScene> password() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_password", "Logging in with a password").plate(6, 5).height(3);
        BlockPos core = new BlockPos(4, 1, 1);
        Vec3 you = new Vec3(2.0, 1.0, 3.8);
        ItemStack laptop = new ItemStack(ModItems.HACKING_LAPTOP.get());
        s.idle(6);
        s.place(coreAndLaptop(core), HowToSceneBuilder.DROP);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 40.0f, Map.of(EquipmentSlot.MAINHAND, laptop), you);
        s.idle(10);
        s.chapter("On the spot");
        s.text(110, HowToSceneBuilder.top(core), Side.RIGHT,
                "Not the owner? Right-click the core and it asks for the *password*. With it you get the desktop, with the"
                        + " rights of the owner's apps.");
        s.idle(115);
        s.chapter("From far away");
        s.rightClick(you.add(0.6, 1.4, -0.2), laptop);
        s.idle(12);
        s.picture(140, "ssh_login", 426, 240,
                s.arrow(0.5f, 0.36f, "The IP of the core"),
                s.arrow(0.5f, 0.495f, "Its password (stars)"));
        s.idle(145);
        s.text(110, you.add(0, 2.1, 0), Side.RIGHT,
                "The *Hacking Laptop* needs the *IP* and the *password*. One *forward* gives only the device it points at; a"
                        + " *computer's code* gives only the desktop of that PC.");
        s.idle(115);
        s.chapter("Where you get one");
        s.text(120, HowToSceneBuilder.top(core), Side.RIGHT,
                "Someone tells you. It sits in a note in the owner's files. Or you find it yourself by *hacking* the core.");
        s.idle(125);
        s.chapter("The owner sees it");
        s.sound(ModSounds.IMT_ALERT.get(), 0.5f, 1.0f);
        s.text(130, HowToSceneBuilder.top(core), Side.RIGHT,
                "Every wrong password goes in the *log* and the owner is warned. After %s tries you have to wait. In the"
                        + " *Programs* app the owner can write a script that watches the log (*when logged:*) and *flags* a"
                        + " burst of wrong tries.",
                HowToSceneBuilder.number(ImtConfig.Security.PASSWORD_ATTEMPTS));
        s.idle(135);
        s.chapter("Pick a good one");
        s.text(110, HowToSceneBuilder.top(core), Side.RIGHT,
                "A hacker can find your password in the dump. Use a word you use *nowhere else*.");
        s.idle(115);
        return List.of(s.build());
    }

    // ================================================================ De hack, deel 1: recon en breach

    private static void laptopOnCore(HowToSceneBuilder s, BlockPos core, Vec3 you, ItemStack laptop) {
        s.place(coreAndLaptop(core), HowToSceneBuilder.DROP);
        s.idle(10);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, 180.0f, Map.of(EquipmentSlot.MAINHAND, laptop), you);
        s.rightClick(HowToSceneBuilder.top(core), laptop);
        s.idle(12);
        s.place(core.above(), ModBlocks.HACKING_LAPTOP.get().defaultBlockState().setValue(HackingLaptopBlock.FACING, Direction.SOUTH));
        s.sound(ModSounds.IMT_ALERT.get(), 0.5f, 1.0f);
    }

    public static List<HowToScene> hackOne() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_hack_one", "Hacking a core: recon and breach").plate(6, 5).height(3);
        BlockPos core = new BlockPos(4, 1, 1);
        Vec3 you = new Vec3(4.5, 1.0, 2.6);
        ItemStack laptop = new ItemStack(ModItems.HACKING_LAPTOP.get());
        s.idle(6);
        s.chapter("The laptop on the core");
        laptopOnCore(s, core, you, laptop);
        s.text(120, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "Click someone else's core with the laptop. It opens on top, the alarm goes off, and the security shoots at"
                        + " you. Your progress stays on the laptop: Esc, walking away or dying only closes the screen.");
        s.idle(125);
        s.chapter("1. Recon");
        s.picture(150, "hack_recon", 426, 240,
                s.arrow(0.8f, 0.07f, "The four stages"),
                s.arrow(0.2f, 0.45f, "What a scan shows"));
        s.idle(155);
        s.text(110, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "Every computer has numbered doors: *ports*. A *scan* lists them, but the firewall makes them all look"
                        + " closed.");
        s.idle(115);
        s.text(110, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "Its *log* remembers which door it let through, and which rule was taken back. Stuck? Type *help*: it lists"
                        + " the commands of the step you're in.");
        s.idle(115);
        s.chapter("2. Breach");
        s.picture(150, "hack_terminal", 426, 240,
                s.arrow(0.25f, 0.3f, "The memory dump: junk with words in it"),
                s.arrow(0.3f, 0.68f, "A wrong word shows the letters in the right place"),
                s.arrow(0.15f, 0.805f, "The words that are still possible"));
        s.idle(155);
        s.text(120, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "A *memory dump* hides words between the junk; one is the password. A wrong word still helps: it shows which"
                        + " letters are in the right place, and words that can't be it get crossed out.");
        s.idle(125);
        s.text(110, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "The password is the owner's real one. Each wrong word is written in the core's log.");
        s.idle(115);
        return List.of(s.build());
    }

    // ================================================================ De hack, deel 2: search, override en van jou

    public static List<HowToScene> hackTwo() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_hack_two", "Hacking a core: search and override").plate(6, 5).height(3);
        BlockPos core = new BlockPos(4, 1, 1);
        Vec3 you = new Vec3(4.5, 1.0, 2.6);
        ItemStack laptop = new ItemStack(ModItems.HACKING_LAPTOP.get());
        s.idle(6);
        s.chapter("3. Search");
        laptopOnCore(s, core, you, laptop);
        s.picture(150, "hack_search", 426, 240,
                s.arrow(0.2f, 0.2f, "Files and folders of the core"),
                s.arrow(0.25f, 0.55f, "Every program that is running, with its number"));
        s.idle(155);
        s.text(110, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "The security is a *daemon*: a program running in the background. *ps* lists every program with its number,"
                        + " its *PID*.");
        s.idle(115);
        s.text(110, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "Some names only sound like security: *decoys*. The system's own config knows which one is real. And what"
                        + " the owner left in his folders can help too, or be a trap.");
        s.idle(115);
        s.chapter("4. Override");
        s.picture(150, "hack_override", 426, 240,
                s.arrow(0.55f, 0.32f, "What the security is set to"),
                s.arrow(0.78f, 0.23f, "The watchdog"));
        s.idle(155);
        s.text(110, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "You don't take over a daemon by its name: you *override* it by its number from *ps*.");
        s.idle(115);
        s.text(110, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "A *watchdog* puts the old owner back as soon as anything changes: while it watches, nobody can become the"
                        + " owner.");
        s.idle(115);
        s.chapter("Yours");
        s.sound(ModSounds.IMT_CONFIRM.get(), 0.5f, 1.0f);
        s.text(120, HowToSceneBuilder.top(core.above()), Side.RIGHT,
                "Now the security takes orders from you: the core is yours. The old password and the trusted players are"
                        + " gone, and you get your laptop back.");
        s.idle(125);
        return List.of(s.build());
    }
}
