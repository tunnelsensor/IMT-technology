package com.senne.imttech.howto.scenes;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.CableKind;
import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.lan.TransmitterBlock;
import com.senne.imttech.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Hoofdstuk 158 (jouw wens van 21 november): één netwerk per kern, een apparaat forwarden naar een andere kern (de app Forward,
 * met het IP en het wachtwoord van die kern), en de Interdimensional Transmitter voor een kern in een andere dimensie.
 */
public final class ForwardScenes {
    private ForwardScenes() {}

    static BlockState transmitter(boolean online) {
        return ModBlocks.INTERDIMENSIONAL_TRANSMITTER.get().defaultBlockState().setValue(TransmitterBlock.ONLINE, online);
    }

    public static List<HowToScene> forwarding() {
        HowToSceneBuilder s = new HowToSceneBuilder("forwarding", "Forwarding").plate(9, 6);
        BlockPos core = new BlockPos(1, 1, 2);
        BlockPos gen = new BlockPos(0, 1, 2);
        BlockPos relay = new BlockPos(3, 1, 4);
        BlockPos lamp = new BlockPos(4, 1, 4);
        BlockPos other = new BlockPos(7, 1, 2);
        BlockPos otherGen = new BlockPos(8, 1, 2);
        BlockPos tx = new BlockPos(1, 1, 0);
        BlockPos txGen = new BlockPos(0, 1, 0);
        BlockPos otherTx = new BlockPos(7, 1, 0);
        BlockPos otherTxGen = new BlockPos(8, 1, 0);
        Vec3 coreTop = HowToSceneBuilder.top(core);
        Vec3 otherTop = HowToSceneBuilder.top(other);
        Vec3 relayTop = new Vec3(3.5, 1.3, 4.5);
        String upkeep = HowToSceneBuilder.number(ImtConfig.Power.TRANSMITTER_UPKEEP);
        s.idle(8);
        s.chapter("One network per core");
        s.place(core, SecurityScenes.core(Direction.SOUTH, true));
        s.idle(4);
        s.place(gen, PowerScenes.heat(Direction.WEST));
        s.idle(6);
        s.place(relay, InteriorScenes.relay(false));
        s.idle(3);
        s.place(lamp, InteriorScenes.lamp(false));
        s.idle(8);
        s.outline(90, relay, relay, HowToSceneBuilder.CYAN);
        s.text(100, coreTop, Side.RIGHT,
                "Every device belongs to *one network*: the core it hangs on. Its name and group live on that core, for everyone"
                        + " who connects their glasses to it.");
        s.idle(105);

        s.chapter("Forward a device");
        s.place(other, SecurityScenes.core(Direction.SOUTH, true));
        s.idle(4);
        s.place(otherGen, PowerScenes.heat(Direction.EAST));
        s.idle(10);
        s.text(165, otherTop, Side.LEFT,
                "In the app *Forward* on your core, give a device the *IP* of another core and *a password you pick* for this"
                        + " forward. On that core, *Incoming > Accept...* takes that password: now its diagrams and glasses can"
                        + " use the device too. Nobody shares the password of a core.");
        s.idle(30);
        s.signal(14, HowToSceneBuilder.CYAN, otherTop, relayTop);
        s.idle(14);
        s.change(relay, InteriorScenes.relay(true));
        s.change(lamp, InteriorScenes.lamp(true));
        s.idle(124); // de langere tekst (165 ticks) moet weg zijn voor de volgende ballon op dezelfde plek
        s.text(100, otherTop, Side.LEFT,
                "It works as long as that core keeps its IP and its own password. Hacked? Change them in Settings: every forward"
                        + " to that core stops until its password is typed there again.");
        s.idle(105);

        s.chapter("Another dimension");
        s.place(tx, transmitter(false));
        s.idle(4);
        s.place(txGen, PowerScenes.heat(Direction.WEST));
        s.idle(4);
        s.cable(CableKind.NETWORK, 10, new Vec3(1.5, 1.05, 1.0), new Vec3(1.5, 1.05, 2.0));
        s.idle(12);
        s.change(tx, transmitter(true));
        s.place(otherTx, transmitter(false));
        s.idle(4);
        s.place(otherTxGen, PowerScenes.heat(Direction.EAST));
        s.idle(4);
        s.cable(CableKind.NETWORK, 10, new Vec3(7.5, 1.05, 1.0), new Vec3(7.5, 1.05, 2.0));
        s.idle(12);
        s.change(otherTx, transmitter(true));
        s.outline(110, tx, tx, HowToSceneBuilder.CYAN);
        s.outline(110, otherTx, otherTx, HowToSceneBuilder.CYAN);
        s.text(115, HowToSceneBuilder.top(tx), Side.RIGHT,
                "A core in the Nether or the End? Then *both* cores need a powered *Interdimensional Transmitter* on their"
                        + " network. It uses a lot of power: %s FE every 2 seconds.", upkeep);
        s.idle(120);
        s.text(100, HowToSceneBuilder.top(tx), Side.RIGHT,
                "Your glasses need it too: in another dimension than your core, they only reach it through its transmitter.");
        s.idle(105);
        return List.of(s.build());
    }
}
