package com.senne.imttech.scanner;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.logic.KeycardReaderBlock;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.security.BaseTrust;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * De Motion Sensor (hoofdstuk 144, jouw idee van een beweginssensor): een lezer die niemand aanraakt. Elke halve seconde kijkt
 * hij of er iemand binnen 8 blokken beweegt. Doet hij dat, dan krijgt je diagram {@code when keycard("naam")} met
 * {@code card.valid} = deze speler is vertrouwd in deze basis; een vreemde is dus ongeldig, en daar kun je een alarm op zetten.
 * Hij ziet geen spelers die stilstaan of sluipen. Mijn invulling: hij ziet niet door muren heen.
 */
public class MotionSensorBlock extends KeycardReaderBlock {
    public static final MapCodec<MotionSensorBlock> CODEC = simpleCodec(MotionSensorBlock::new);
    public static final double RANGE = 8.0;
    private static final Map<UUID, Vec3> LAST = new HashMap<>();

    public MotionSensorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected String defaultNamePrefix() {
        return "Motion sensor";
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !oldState.is(this)) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random); // het lampje weer uit
        level.scheduleTick(pos, this, 10);
        // Zonder stroom is hij dood; zonder netwerk of draaiende server hoort niemand iets (geen gepiep elke halve seconde).
        if (!com.senne.imttech.lan.DevicePower.hasPower(level, pos)) {
            return;
        }
        com.senne.imttech.security.SecurityCoreBlockEntity core = com.senne.imttech.security.SecurityCores.deviceCore(level, pos);
        if (core == null || !com.senne.imttech.logic.LogicServer.stats(level, core).online()) {
            return;
        }
        Vec3 eye = Vec3.atCenterOf(pos);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(RANGE))) {
            Vec3 now = player.position();
            Vec3 before = LAST.put(player.getUUID(), now);
            if (before == null || player.isSpectator() || player.isShiftKeyDown() || now.distanceToSqr(before) < 0.0025) {
                continue;
            }
            if (!level.clip(new net.minecraft.world.level.ClipContext(eye, player.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player))
                    .getType().equals(net.minecraft.world.phys.HitResult.Type.MISS)
                    && level.clip(new net.minecraft.world.level.ClipContext(eye, player.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player))
                    .getBlockPos().distSqr(pos) > 2) {
                continue; // een muur ertussen
            }
            LogicEvents.scan(level, pos, player, player.getGameProfile().getName(), BaseTrust.trustedHere(level, pos, player),
                    "moved in front of");
        }
        if (LAST.size() > 500) {
            LAST.clear();
        }
    }
}
