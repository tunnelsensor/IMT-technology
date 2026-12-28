package com.senne.imttech.howto.scenes;

import com.senne.imttech.howto.HowToCue.Side;
import com.senne.imttech.howto.HowToScene;
import com.senne.imttech.howto.HowToSceneBuilder;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.resources.BeltBlock;
import com.senne.imttech.resources.PumpBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** De animatie van de grondstoffenketen (hoofdstuk 142, ronde 1): Pomp, zeefblok met mesh, en de Belt. */
public final class ResourceScenes {
    private ResourceScenes() {}

    public static List<HowToScene> sieveChain() {
        HowToSceneBuilder s = new HowToSceneBuilder("sieve_chain", "Sieve chain").plate(7, 5).height(3);
        BlockPos water = new BlockPos(1, 1, 2);
        BlockPos pump = new BlockPos(1, 2, 2);
        BlockPos gen = new BlockPos(1, 2, 1);
        BlockPos sieve = new BlockPos(2, 2, 2);
        BlockPos belt = new BlockPos(3, 2, 2);
        BlockPos chest = new BlockPos(4, 2, 2);
        s.idle(6);

        s.chapter("Water to sand");
        s.place(water, Blocks.WATER.defaultBlockState());
        s.place(gen, ModBlocks.HEAT_GENERATOR.get().defaultBlockState());
        s.idle(4);
        s.place(pump, ModBlocks.PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST)
                .setValue(PumpBlock.INTAKE, true).setValue(PumpBlock.PORTS.get(Direction.EAST), PumpBlock.Port.PIPE));
        s.idle(4);
        s.place(sieve, ModBlocks.SIEVE.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, true));
        s.idle(10);
        s.text(110, HowToSceneBuilder.top(pump).add(0, 0.4, 0), Side.LEFT,
                "The *Pump* stands on water and needs power. It pushes water into the *Sieve* in front of it.");
        s.idle(115);
        s.rightClick(HowToSceneBuilder.top(sieve), new ItemStack(ModItems.MESH_STRING.get()));
        s.item(60, HowToSceneBuilder.top(sieve).add(0, 0.45, 0), new ItemStack(Items.SAND), 0.5f);
        s.text(110, HowToSceneBuilder.top(sieve).add(0, 0.6, 0), Side.RIGHT,
                "Put a *Mesh* in the Sieve: water becomes sand. Sand gives gravel, flint and clay.");
        s.idle(115);

        s.chapter("Gravel to iron");
        s.item(60, HowToSceneBuilder.top(sieve).add(0, 0.45, 0), new ItemStack(Items.IRON_NUGGET), 0.5f);
        s.text(110, HowToSceneBuilder.top(sieve).add(0, 0.6, 0), Side.RIGHT,
                "Gravel sometimes gives an *iron nugget*. A better mesh gives more: from 1 up to 10 percent.");
        s.idle(115);

        s.chapter("Belts");
        s.place(chest, Blocks.CHEST.defaultBlockState());
        s.idle(4);
        s.place(belt, ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, Direction.WEST));
        s.idle(10);
        Vec3 aboveBelt = HowToSceneBuilder.top(belt).add(0, 0.2, 0);
        s.item(50, aboveBelt, new ItemStack(Items.GRAVEL), 0.5f);
        s.text(110, aboveBelt.add(0, 0.4, 0), Side.RIGHT,
                "A *Belt* needs power. Items ride on it, also the ones you drop on it, and it carries them into the Sieve in front of it.");
        s.idle(115);

        s.chapter("Slopes and bends");
        BlockPos upper = new BlockPos(5, 3, 2);
        s.place(upper, ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, Direction.WEST));
        s.idle(8);
        s.text(110, HowToSceneBuilder.top(upper).add(0, 0.4, 0), Side.RIGHT,
                "Belts bend and climb by themselves: a Belt fed from the side makes a *bend*, and a Belt next to one a block"
                        + " higher becomes a *slope* up (or down).");
        s.idle(115);
        s.chapter("Screens");
        s.text(110, HowToSceneBuilder.top(sieve).add(0, 0.6, 0), Side.RIGHT,
                "Right-click the *Sieve*, the *Smelter* or the *Cast*: a screen shows the slots, a gauge with the water or molten"
                        + " iron, and what the machine is doing or waiting for.");
        s.idle(115);

        s.chapter("Molten iron");
        s.text(130, HowToSceneBuilder.top(belt).add(0, 0.8, 0), Side.RIGHT,
                "Iron nuggets go into the *Smelter*: a cube of 25 *Smelter Casings* with the Smelter in the middle of one side."
                        + " It melts them on power.");
        s.idle(135);
        s.text(130, HowToSceneBuilder.top(belt).add(0, 0.8, 0), Side.RIGHT,
                "Molten iron runs through *Pipes* (a *Pump* against the pipes makes it flow) into a *Cast*."
                        + " Nine nuggets cool into an iron ingot.");
        s.idle(135);
        return List.of(s.build());
    }
}
