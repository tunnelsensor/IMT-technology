package com.senne.imttech.mine;

import com.senne.imttech.security.BaseTrust;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * De binnenkant van een Proximity Mine (hoofdstuk 144, jouw wens: "per mine stel je in door wie hij ontploft").
 * Hij onthoudt wie hem neerzette en voor wie hij afgaat ({@link Who}); elke halve seconde kijkt hij of er zo iemand
 * binnen bereik staat, en dan gaat hij af als een frag.
 */
public class ProximityMineBlockEntity extends BlockEntity implements BaseTrust.Placed {
    /** Voor wie hij afgaat. Standaard: iedereen behalve wie in deze basis vertrouwd wordt. */
    public enum Who {
        /** Iedereen, behalve de eigenaar en wie in de basis vertrouwd is (Access, team). */
        STRANGERS,
        /** Iedereen behalve de eigenaar zelf. */
        NOT_OWNER,
        /** Echt iedereen, ook de eigenaar. */
        EVERYONE,
        /** Alleen de eigenaar (een val voor jezelf, om te testen). */
        OWNER_ONLY;

        public Who next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** Hoe lang hij na het neerzetten nog veilig is, zodat je weg kunt lopen (ticks). */
    public static final int ARMING_TICKS = 60;

    private @Nullable UUID owner;
    private String ownerName = "";
    private Who who = Who.STRANGERS;
    private int age;

    public ProximityMineBlockEntity(BlockPos pos, BlockState state) {
        super(MineRegistry.PROXIMITY_MINE_ENTITY.get(), pos, state);
    }

    public Who who() {
        return who;
    }

    public void setWho(Who who) {
        this.who = who;
        setChanged();
    }

    @Override
    public @Nullable UUID owner() {
        return owner;
    }

    @Override
    public String ownerName() {
        return ownerName;
    }

    @Override
    public void setOwner(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    /** Meteen scherp (voor de tests): de volgende tik is de eerste keer dat hij kijkt. */
    public void armNow() {
        age = ARMING_TICKS - 1;
    }

    /** Gaat hij af voor deze speler? */
    public boolean triggersFor(ServerLevel level, Player player) {
        boolean isOwner = owner != null && owner.equals(player.getUUID());
        return switch (who) {
            case EVERYONE -> true;
            case OWNER_ONLY -> isOwner;
            case NOT_OWNER -> !isOwner;
            case STRANGERS -> !isOwner && !BaseTrust.trustedHere(level, worldPosition, player);
        };
    }

    /** Elke halve seconde: staat er iemand binnen anderhalf blok, voor wie hij afgaat? Dan ontploft hij. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, ProximityMineBlockEntity mine) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        mine.age++;
        if (mine.age < ARMING_TICKS || mine.age % 10 != 0) {
            return;
        }
        Vec3 centre = Vec3.atCenterOf(pos);
        AABB zone = new AABB(pos).inflate(1.5, 1.0, 1.5);
        for (LivingEntity found : server.getEntitiesOfClass(LivingEntity.class, zone)) {
            if (found instanceof Player player && !player.isSpectator() && mine.triggersFor(server, player)) {
                server.removeBlock(pos, false);
                com.senne.imttech.breach.Blast.frag(server, centre, pos, null, false, "Proximity Mine");
                return;
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putString("Who", who.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        try {
            who = Who.valueOf(tag.getString("Who"));
        } catch (IllegalArgumentException e) {
            who = Who.STRANGERS;
        }
        age = ARMING_TICKS;
    }
}
