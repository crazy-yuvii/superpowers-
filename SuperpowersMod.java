package com.draco.superpowers;

import com.draco.superpowers.command.PowersCommand;
import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.item.ModItems;
import com.draco.superpowers.network.ModNetworking;
import com.draco.superpowers.power.PowerEventHandlers;
import com.draco.superpowers.power.PowerManager;
import com.draco.superpowers.power.RitualManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SuperpowersMod implements ModInitializer {
    public static final String MOD_ID = "superpowerssmp";
    public static final Logger LOGGER = LoggerFactory.getLogger("SuperpowersSMP");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModConfig.load();
        ModAttachments.init();
        ModItems.init();
        ModNetworking.registerPayloads();
        ModNetworking.registerServerReceivers();
        PowerEventHandlers.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            PowersCommand.register(dispatcher)
        );

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            PowerManager.tickServer(server);
            RitualManager.tickServer(server);
        });

        LOGGER.info("Superpowers SMP initialized for Minecraft 26.3!");
    }
}
