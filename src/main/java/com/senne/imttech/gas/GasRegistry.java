package com.senne.imttech.gas;

import com.mojang.serialization.Codec;
import com.senne.imttech.ImtTech;
import com.senne.imttech.weapons.GrenadeItem;
import com.senne.imttech.weapons.RollingGrenade;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Alles wat Minecraft van het gifgas (hoofdstuk 160) moet kennen, op één plek: de Poison Grenade (item en wezen), het
 * gasmasker, de filter, hoeveel filter er nog in een masker zit (een data component) en de soort schade van het gas. Net als
 * de rugzakken en de body armor heeft dit zijn eigen lijsten, die {@link #register} bij het opstarten aanmeldt; voor
 * Minecraft zijn het gewoon dingen van imttech.
 */
public final class GasRegistry {
    private GasRegistry() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ImtTech.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ImtTech.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ImtTech.MODID);

    // ================================================================ De Poison Grenade

    /**
     * De Poison Grenade (jouw wens: "nog 1 bom toevoegen namelijk poison, dat kun je dan ook gebruiken om een kamer te vullen
     * als beveiliging"): een bol die stuitert en rolt, net als de smokebom, en dan een wolk gifgas maakt (zie PoisonGas).
     */
    public static final DeferredItem<GrenadeItem> POISON_GRENADE = ITEMS.registerItem("poison_grenade",
            properties -> new GrenadeItem(properties, GrenadeItem.Kind.POISON), new Item.Properties());

    /** De Poison Grenade als wezen: de bol die rolt (RollingGrenade, soort POISON). */
    public static final DeferredHolder<EntityType<?>, EntityType<RollingGrenade>> POISON_GRENADE_ENTITY =
            ENTITIES.register("poison_grenade", () -> EntityType.Builder.<RollingGrenade>of(RollingGrenade::new, MobCategory.MISC)
                    .sized(0.375f, 0.375f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("poison_grenade"));

    // ================================================================ Het gasmasker

    /**
     * Het gasmasker (jouw wens: "een counter hiervoor is een gasmask"): je draagt het in een eigen vakje naast je helm (met
     * Curios het slot "head"), zodat je bril, helm en masker samen op kunnen (jouw keuze). Zie GasMaskItem.
     */
    public static final DeferredItem<GasMaskItem> GAS_MASK = ITEMS.registerItem("gas_mask", GasMaskItem::new,
            new Item.Properties().stacksTo(1));

    /** Een nieuwe filter voor het gasmasker (jouw keuze: "een klein item om te maken"). Zie GasFilterItem. */
    public static final DeferredItem<GasFilterItem> GAS_FILTER = ITEMS.registerItem("gas_filter", GasFilterItem::new,
            new Item.Properties().stacksTo(16));

    /**
     * Hoeveel filter er nog in een masker zit: 1 = vol, 0 = op. Een masker zonder dit component heeft een volle filter (zo
     * komt het uit de crafting table). Een deel, geen aantal seconden: zo past een andere duur in de config ook op maskers die
     * al bestaan.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> FILTER =
            COMPONENTS.registerComponentType("gas_filter", builder -> builder
                    .persistent(Codec.floatRange(0, 1))
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    // ================================================================ De schade van het gas

    /**
     * De soort schade van het gas (data/imttech/damage_type/poison_gas.json): gaat door je harnas, je schild en je
     * betoveringen heen (alleen een gasmasker helpt, jouw ontwerp), duwt je niet weg, en klinkt als stikken.
     */
    public static final ResourceKey<DamageType> POISON_GAS =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "poison_gas"));

    /** Schade van het gas (zonder dader: het gas zelf doet het, ook als jij de granaat gooide). */
    public static DamageSource gasDamage(Level level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(POISON_GAS));
    }

    /** Bij het opstarten (PoisonGas.register): alle lijsten aanmelden. */
    static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        ENTITIES.register(modEventBus);
        COMPONENTS.register(modEventBus);
    }
}
