package com.autocart;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AutoCartMod implements ModInitializer {
    public static final String MOD_ID = "autocart";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(ConfigPayload.TYPE, ConfigPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ConfigPayload.TYPE,
                (payload, context) -> CartPlacer.setSettings(context.player(), payload.clamped()));

        ServerEntityEvents.ENTITY_LOAD.register(CartPlacer::onEntityLoad);
        ServerTickEvents.END_SERVER_TICK.register(CartPlacer::tick);
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> CartPlacer.forget(handler.getPlayer().getUUID()));

        LOGGER.info("Auto Cart geladen");
    }
}
