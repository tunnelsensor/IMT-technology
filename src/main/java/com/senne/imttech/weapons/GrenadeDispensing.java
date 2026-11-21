package com.senne.imttech.weapons;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.DispenserBlock;

/**
 * Granaten uit een dispenser (hoofdstuk 160, jouw wens: "zorgen dat je de bommen (frag, emp, flashbang, smoke) kunt activeren
 * met een dispenser", bijvoorbeeld een EMP laten vallen op iemand die over je uitgeschakelde laserbrug vliegt, zodat zijn
 * harnas even uitvalt en hij toch naar beneden valt).
 *
 * Minecraft weet per item wat een dispenser ermee doet. Voor elke granaat (ook de sticky's en de Poison Grenade) zeggen we hier:
 * vuur hem af zoals een sneeuwbal (Minecraft's eigen ProjectileDispenseBehavior). Hoe dat gebeurt (op scherp, waar hij
 * verschijnt, hoe hard) staat in GrenadeItem (asProjectile, createDispenseConfig, shoot).
 *
 * Een dispenser vuurt bij elk nieuw signaal één granaat af: zet er een I.M.T-relais naast (dat geeft redstone als je het
 * aanzet, met je bril, een diagram of een Relay Emitter), of een knop, hendel, drukplaat of struikeldraad. Een dropper laat
 * een granaat gewoon als item vallen (niet op scherp).
 */
public final class GrenadeDispensing {
    private GrenadeDispensing() {}

    /** Bij het opstarten (na het aanmelden van alle items): elke granaat krijgt het gedrag "afvuren". */
    public static void register() {
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof GrenadeItem) {
                DispenserBlock.registerProjectileBehavior(item);
            }
        }
    }
}
