package com.autocart.client;

import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/** Einstellungen (config/autocart.json). */
public final class ClientConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ClientConfig instance = new ClientConfig();

    public boolean enabled = true;
    public boolean refill = false;
    public int refillTicks = 20;
    public int carts = 1;
    public int theme = 0;

    private ClientConfig() {}

    public static ClientConfig get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("autocart.json");
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                ClientConfig loaded = GSON.fromJson(Files.readString(f), ClientConfig.class);
                if (loaded != null) instance = loaded;
            }
        } catch (Exception e) {
            System.err.println("[autocart] Konnte autocart.json nicht lesen: " + e);
        }
        instance.carts = Math.max(1, Math.min(3, instance.carts));
        instance.refillTicks = Math.max(1, Math.min(400, instance.refillTicks));
        save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (Exception e) {
            System.err.println("[autocart] Konnte autocart.json nicht speichern: " + e);
        }
    }
}
