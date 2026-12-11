package com.senne.imttech.howto.scenes;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.howto.HowToCue;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.logic.InputLight;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.registry.ModSounds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * How it works, categorie "Breach" (hoofdstuk 168): langs torentjes en camera's (een EMP, een EMP opent geen deur, rook,
 * de koepel) en langs bewakers (buiten hun zicht, van achteren uitschakelen of boeien, een flashbang, een lichaam
 * doorzoeken). Zoals de rest van de inbraakuitleg: wat er gebeurt en waarom, met de getallen uit de config.
 *
 * De bewakers heten in de teksten gewoon "guards" (geen naam van een groep): zo kloppen ze ook na een nieuwe naam.
 */
public final class BreachDefenceScenes {
    private BreachDefenceScenes() {}

    // ================================================================ Langs torentjes en camera's

    public static List<HowToScene> turrets() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_turrets", "Past turrets and cameras").plate(8, 7).height(4);
        int z = 1;
        BlockPos reader = new BlockPos(4, 2, z + 1);
        BlockPos turret = new BlockPos(6, 1, 3);
        BlockPos camera = new BlockPos(2, 4, z);
        s.idle(6);
        SecurityItemScenes.doorWall(s, z);
        s.idle(6);
        Map<BlockPos, BlockState> guards = new LinkedHashMap<>();
        guards.put(reader, SecurityScenes.reader(Direction.SOUTH, InputLight.OFF));
        guards.put(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), true, true));
        guards.put(camera, GrenadeScenes.camera(true));
        s.place(guards, HowToSceneBuilder.DROP);
        s.idle(10);

        // --- 1. Een EMP: torentjes en camera's even uit.
        s.chapter("An EMP");
        Vec3 you = new Vec3(2.5, 1.0, 5.8);
        Vec3 land = new Vec3(4.4, 1.0, 3.5);
        float aim = RobotScenes.yawTo(you, land);
        ItemStack emp = new ItemStack(ModItems.EMP_GRENADE.get(), 4);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, aim, Map.of(EquipmentSlot.MAINHAND, emp), you);
        s.idle(10);
        int fuse = Math.round(ImtConfig.Weapons.ROLLING_FUSE_SECONDS * 20);
        GrenadeScenes.lob(s, "emp", ModEntities.ROLLING_EMP_GRENADE.get(), new CompoundTag(), 24, fuse,
                GrenadeScenes.arc(WeaponScenes.muzzle(you, aim), land, 1.0));
        s.pulse(18, land.add(0, 0.4, 0), (float) ImtConfig.Weapons.EMP_RADIUS, GrenadeScenes.EMP_BLUE);
        s.sound(ModSounds.EMP_BLAST.get(), 0.5f, 1.0f);
        s.change(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), false, true));
        s.change(camera, GrenadeScenes.camera(false));
        s.idle(8);
        s.text(135, HowToSceneBuilder.top(turret), Side.RIGHT,
                "An *EMP* turns off everything electric within %s blocks for %s seconds: turrets drop their barrel, cameras go"
                        + " dark. That's your moment to get past them.", HowToSceneBuilder.number(ImtConfig.Weapons.EMP_RADIUS),
                HowToSceneBuilder.number(ImtConfig.Weapons.EMP_SECONDS));
        s.idle(140);

        // --- 2. Een EMP opent geen deur.
        s.chapter("An EMP opens no door");
        Vec3 atReader = new Vec3(4.5, 1.0, 3.3);
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, 180.0f, Map.of(EquipmentSlot.MAINHAND, emp), you, atReader);
        s.idle(32);
        s.rightClick(HowToSceneBuilder.face(reader, Direction.SOUTH), ItemStack.EMPTY);
        s.idle(14);
        s.outline(20, reader, reader, HowToSceneBuilder.RED);
        s.text(125, HowToSceneBuilder.face(reader, Direction.SOUTH), Side.RIGHT,
                "But an EMP opens no door: keycard readers and code panels do nothing while it lasts, so a locked door stays"
                        + " locked. You still need a card, the code, the Bypass Kit or a frag.");
        s.idle(130);
        // De puls is voorbij.
        s.change(turret, DefenceScenes.turret(ModBlocks.SECURITY_TURRET.get(), true, true));
        s.change(camera, GrenadeScenes.camera(true));
        s.sound(ModSounds.ROBOT_POWER_ON.get(), 0.4f, 1.0f);
        s.idle(10);

        // --- 3. Rook: ze zien niets.
        s.chapter("Smoke");
        Vec3 back = new Vec3(2.0, 1.0, 5.8);
        Vec3 cloud = new Vec3(5.0, 1.0, 4.4);
        float smokeAim = RobotScenes.yawTo(back, cloud);
        ItemStack smoke = new ItemStack(ModItems.SMOKE_GRENADE.get(), 4);
        s.player("you", HowToSceneBuilder.UNTIL_END, 30, smokeAim, Map.of(EquipmentSlot.MAINHAND, smoke), atReader, back);
        s.idle(34);
        int smokeFuse = Math.round(ImtConfig.Weapons.SMOKE_FUSE_SECONDS * 20);
        CompoundTag grey = new CompoundTag();
        grey.putInt("SmokeColor", -1);
        s.actor("smoke", ModEntities.SMOKE_GRENADE.get(), smokeFuse + 150, 18, 0.0f, grey,
                GrenadeScenes.arc(WeaponScenes.muzzle(back, smokeAim), cloud, 0.8));
        s.sound(SoundEvents.SNOWBALL_THROW, 0.4f, 0.7f);
        s.idle(smokeFuse);
        s.sound(ModSounds.SMOKE_GRENADE_HISS.get(), 0.5f, 1.0f);
        s.smoke(220, cloud.add(0, 0.5, 0), (float) ImtConfig.Weapons.SMOKE_RADIUS, GrenadeScenes.SMOKE_GREY);
        s.idle(20);
        s.text(135, HowToSceneBuilder.top(turret).add(0, 0.6, 0), Side.RIGHT,
                "*Smoke* blinds them: turrets, robots, drones and guards can't see through it (so they don't shoot), and a"
                        + " camera looking into it only sees grey.");
        s.idle(200);

        // --- 4. Een koepel beschermt wat erin staat.
        s.chapter("Under a dome");
        Vec3 dome = Vec3.atCenterOf(turret).add(-0.5, 1.4, 0.6);
        s.item(130, dome, new ItemStack(ModItems.DOME_GENERATOR.get()), 0.6f);
        s.text(125, dome.add(0, 0.4, 0), Side.RIGHT,
                "A *shield dome* protects everything under it: an EMP that goes off outside the dome doesn't reach the turrets"
                        + " and cameras inside.");
        s.idle(130);
        return List.of(s.build());
    }

    // ================================================================ Langs bewakers

    public static List<HowToScene> guards() {
        HowToSceneBuilder s = new HowToSceneBuilder("breach_guards", "Past guards").plate(8, 7).height(3);
        Vec3 guard = new Vec3(4.5, 1.0, 2.5);
        float west = 90.0f;
        s.idle(6);
        // Een stukje muur om achter weg te duiken.
        s.place(HowToSceneBuilder.box(new BlockPos(1, 1, 4), new BlockPos(2, 2, 4), pos -> Blocks.STONE_BRICKS.defaultBlockState()),
                HowToSceneBuilder.DROP);
        s.idle(6);

        // --- 1. Buiten zijn zicht blijven.
        s.chapter("Out of sight");
        int seen = 40;
        int struggle = Math.round(ImtConfig.Guards.TAKEDOWN_SECONDS * 20);
        Vec3 inView = new Vec3(1.2, 1.0, 2.6);
        Vec3 cover = new Vec3(1.5, 1.0, 5.3);
        // Hij staat er tot hij neer is (een wezen "tot het eind" komt na een latere cue terug, dus een vaste duur).
        int guardLife = 20 + seen + 105 + 125 + 62 + 6 + struggle;
        s.actor("guard", ModEntities.RAVEN_SOLDIER.get(), guardLife, 0, west, new CompoundTag(), guard);
        s.player("you", HowToSceneBuilder.UNTIL_END, 20, 270.0f, Map.of(), new Vec3(0.4, 1.0, 1.6), inView);
        s.idle(20);
        s.meter(seen, guard.add(0, 2.3, 0), "Spotted", 0.0f, 0.55f, HowToSceneBuilder.ORANGE);
        s.text(140, guard.add(0, 2.1, 0), Side.RIGHT,
                "A guard sees in a cone in front of him, up to %s blocks, but not through walls or smoke. While he sees you, a"
                        + " meter fills: faster when you're close or running, slower when you sneak.",
                HowToSceneBuilder.number(ImtConfig.Guards.VIEW_RANGE));
        s.idle(seen);
        s.person("you", SecurityItemScenes.who(null, true, false), HowToSceneBuilder.UNTIL_END, 24, 180.0f, Map.of(), List.of(),
                inView, cover);
        s.meter(100, guard.add(0, 2.3, 0), "Spotted", 0.55f, 0.0f, HowToSceneBuilder.ORANGE);
        s.idle(105);
        s.text(120, guard.add(0, 2.1, 0), Side.RIGHT,
                "Halfway (*?*) he comes to look; full (*!*) he has you, and he calls for backup. Out of sight the meter drops"
                        + " back to zero.");
        s.idle(125);

        // --- 2. Van achteren uitschakelen met een zwaard.
        s.chapter("A takedown from behind");
        Vec3 around = new Vec3(6.6, 1.0, 5.4);
        Vec3 behind = new Vec3(5.6, 1.0, 2.5);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        s.person("you", SecurityItemScenes.who(null, true, false), HowToSceneBuilder.UNTIL_END, 60, west,
                Map.of(EquipmentSlot.MAINHAND, sword), List.of(), cover, around, behind);
        s.idle(62);
        s.click(HowToSceneBuilder.CLICK, List.of(guard.add(0.2, 1.3, 0)), HowToCue.Button.LEFT, false, false, sword);
        s.idle(6);
        s.meter(struggle, guard.add(0, 2.3, 0), "Takedown", 0.0f, 1.0f, HowToSceneBuilder.CYAN);
        s.text(struggle + 100, guard.add(0, 2.1, 0), Side.RIGHT,
                "Behind him, with a *sword*, while he isn't fighting or on the radio: you grab him. A silent struggle of %s"
                        + " seconds, and he's down. Nobody hears it, but whoever sees the body comes to look.",
                HowToSceneBuilder.number(ImtConfig.Guards.TAKEDOWN_SECONDS));
        s.idle(struggle);
        s.actor("body", ModEntities.RAVEN_BODY.get(), HowToSceneBuilder.UNTIL_END, 0, west, new CompoundTag(), guard);
        s.sound(SoundEvents.PLAYER_ATTACK_STRONG, 0.5f, 0.8f);
        s.idle(105);

        // --- 3. Of boeien, ook van achteren.
        s.chapter("Cuffs");
        Vec3 second = new Vec3(2.5, 1.0, 1.4);
        Vec3 behindSecond = new Vec3(2.5, 1.0, 2.6);
        ItemStack cuffs = new ItemStack(ModItems.HANDCUFFS.get());
        s.actor("guard2", ModEntities.RAVEN_SOLDIER.get(), HowToSceneBuilder.UNTIL_END, 0, 180.0f, new CompoundTag(), second);
        s.person("you", SecurityItemScenes.who(null, true, false), HowToSceneBuilder.UNTIL_END, 40, 180.0f,
                Map.of(EquipmentSlot.MAINHAND, cuffs), List.of(), behind, new Vec3(3.6, 1.0, 3.2), behindSecond);
        s.idle(42);
        int hold = Math.round(ImtConfig.Handcuffs.HOLD_SECONDS * 20);
        s.holdRight(hold, cuffs, second.add(0, 1.2, 0.25));
        s.text(hold + 90, second.add(0, 2.1, 0), Side.RIGHT,
                "Or *handcuffs*, also only from behind: hold right-click on him for %s seconds. Cuffed, he can't fight, call"
                        + " or follow you.", HowToSceneBuilder.number(ImtConfig.Handcuffs.HOLD_SECONDS));
        s.idle(hold);
        s.actor("guard2", ModEntities.RAVEN_SOLDIER.get(), HowToSceneBuilder.UNTIL_END, 0, 180.0f,
                SecurityItemScenes.who(null, false, true), second);
        s.sound(SoundEvents.CHAIN_PLACE, 0.6f, 1.0f);
        s.idle(95);

        // --- 4. Een flashbang: alleen tegen spelers.
        s.chapter("Flashbang");
        Vec3 owner = new Vec3(6.2, 1.0, 5.6);
        Vec3 bang = new Vec3(5.4, 1.0, 4.6);
        CompoundTag alex = SecurityItemScenes.who("Alex", false, false);
        s.person("owner", alex, HowToSceneBuilder.UNTIL_END, 0, 90.0f, Map.of(), List.of(), owner);
        ItemStack flash = new ItemStack(ModItems.FLASHBANG.get(), 2);
        float bangAim = RobotScenes.yawTo(behindSecond, bang);
        s.player("you", HowToSceneBuilder.UNTIL_END, 0, bangAim, Map.of(EquipmentSlot.MAINHAND, flash), behindSecond);
        s.idle(8);
        int flashFuse = Math.round(ImtConfig.Weapons.FLASH_FUSE_SECONDS * 20);
        s.actor("flash", ModEntities.FLASHBANG.get(), flashFuse, 14, 0.0f, new CompoundTag(),
                GrenadeScenes.arc(WeaponScenes.muzzle(behindSecond, bangAim), bang, 0.7));
        s.sound(SoundEvents.SNOWBALL_THROW, 0.4f, 0.7f);
        s.idle(flashFuse);
        s.pulse(10, bang.add(0, 0.4, 0), 2.5f, 0xFFFFFF);
        s.sound(ModSounds.FLASHBANG_BANG.get(), 0.5f, 1.0f);
        s.flash(12, owner, 0.9, 1.9, 0xF2FCFF);
        s.idle(8);
        s.text(130, owner.add(0, 2.1, 0), Side.RIGHT,
                "A *flashbang* only blinds players (and a blinded player you cuff at once). Guards, robots, turrets and drones"
                        + " aren't blinded, and guards hear the bang and come to look.");
        s.idle(135);

        // --- 5. Het lichaam doorzoeken.
        s.chapter("Search the body");
        Vec3 atBody = new Vec3(4.6, 1.0, 3.7);
        s.person("you", new CompoundTag(), HowToSceneBuilder.UNTIL_END, 24, 180.0f, Map.of(), List.of(), behindSecond, atBody);
        s.idle(26);
        s.rightClick(guard.add(0, 0.3, 0), ItemStack.EMPTY);
        s.idle(12);
        s.item(110, guard.add(0, 1.0, 0), SecurityScenes.card(5, "Staff", 2041), 0.5f);
        s.sound(SoundEvents.ITEM_PICKUP, 0.4f, 1.0f);
        s.text(110, guard.add(0, 1.6, 0), Side.RIGHT,
                "*Search* a body (right-click): the guards of a tower or bunker can carry a keycard of their base. And then you"
                        + " just walk through the door.");
        s.idle(115);
        return List.of(s.build());
    }
}
