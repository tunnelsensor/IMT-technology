package com.senne.imttech.car;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * Hoofdstuk 141: de drie soorten RC Car. Elke soort heeft een eigen item, een eigen recept en een eigen taak:
 * MINING is de auto van hoofdstuk 108 (boorkop en arm, en daarom ook wat er al was), STORAGE werkt voor het opslagsysteem
 * (hoofdstuk 113) en FARMING oogst volgroeide gewassen met {@code harvest()}.
 */
public enum RcKind implements StringRepresentable {
    MINING("mining"),
    STORAGE("storage"),
    FARMING("farming");

    public static final Codec<RcKind> CODEC = StringRepresentable.fromEnum(RcKind::values);

    private final String id;

    RcKind(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** Het deel van de itemnaam: "rc_car" voor mining (zoals vóór dit hoofdstuk), anders "rc_car_farming". */
    public String itemId() {
        return this == MINING ? "rc_car" : "rc_car_" + id;
    }

    public static RcKind byId(String id) {
        for (RcKind kind : values()) {
            if (kind.id.equals(id)) {
                return kind;
            }
        }
        return MINING; // een auto van vóór hoofdstuk 141
    }
}
