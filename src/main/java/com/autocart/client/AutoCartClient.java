package com.autocart.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class AutoCartClient implements ClientModInitializer {
    public static final String MOD_ID = "autocart";
    public static KeyMapping openMenu;

    @Override
    public void onInitializeClient() {
        ClientConfig.load();

        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.autocart.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.consumeClick()) {
                if (client.screen == null && client.player != null) {
                    client.setScreen(new AutoCartScreen());
                }
            }
            ClientPlacer.tick(client);
        });
    }
}
