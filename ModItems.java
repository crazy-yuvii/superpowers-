package com.draco.superpowers.item;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.power.PowerType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

public final class ModItems {
    private static final Map<PowerType, Item> ORB_BY_POWER = new EnumMap<>(PowerType.class);

    public static final Item FLIGHT_ORB = registerOrb(PowerType.FLIGHT, "flight_orb");
    public static final Item SPEED_ORB = registerOrb(PowerType.SPEED, "speed_orb");
    public static final Item TELEKINESIS_ORB = registerOrb(PowerType.TELEKINESIS, "telekinesis_orb");
    public static final Item ELEMENTAL_ORB = registerOrb(PowerType.ELEMENTAL, "elemental_orb");
    public static final Item STRENGTH_ORB = registerOrb(PowerType.STRENGTH, "strength_orb");
    public static final Item PHASING_ORB = registerOrb(PowerType.PHASING, "phasing_orb");

    public static final Item POWER_EXTRACTOR = register("power_extractor",
        props -> new PowerExtractorItem(props.stacksTo(16).rarity(Rarity.RARE)));
    public static final Item NULLIFIER_BOMB = register("nullifier_bomb",
        props -> new NullifierBombItem(props.stacksTo(16).rarity(Rarity.EPIC)));
    public static final Item POWER_TRACKER = register("power_tracker",
        props -> new PowerTrackerItem(props.stacksTo(1).rarity(Rarity.RARE)));

    private static Item registerOrb(PowerType type, String name) {
        Item item = register(name, props -> new PowerOrbItem(type, props.stacksTo(16).rarity(Rarity.EPIC)));
        ORB_BY_POWER.put(type, item);
        return item;
    }

    private static Item register(String name, Function<Item.Properties, Item> factory) {
        Identifier id = SuperpowersMod.id(name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item item = factory.apply(new Item.Properties().setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static Item orbFor(PowerType type) {
        return ORB_BY_POWER.get(type);
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
            output.accept(FLIGHT_ORB);
            output.accept(SPEED_ORB);
            output.accept(TELEKINESIS_ORB);
            output.accept(ELEMENTAL_ORB);
            output.accept(STRENGTH_ORB);
            output.accept(PHASING_ORB);
            output.accept(POWER_EXTRACTOR);
            output.accept(NULLIFIER_BOMB);
            output.accept(POWER_TRACKER);
        });
    }
}
