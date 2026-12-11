package com.autocart;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Einstellungen, die der Client an den Server schickt (pro Spieler). */
public record ConfigPayload(boolean enabled, boolean refill, int refillTicks, int carts, boolean consumeRails)
        implements CustomPacketPayload {

    public static final ConfigPayload DEFAULT = new ConfigPayload(true, false, 20, 1, false);

    public static final CustomPacketPayload.Type<ConfigPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(AutoCartMod.MOD_ID, "config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ConfigPayload::enabled,
            ByteBufCodecs.BOOL, ConfigPayload::refill,
            ByteBufCodecs.VAR_INT, ConfigPayload::refillTicks,
            ByteBufCodecs.VAR_INT, ConfigPayload::carts,
            ByteBufCodecs.BOOL, ConfigPayload::consumeRails,
            ConfigPayload::new);

    /** Server vertraut dem Client nie: Werte immer begrenzen. */
    public ConfigPayload clamped() {
        return new ConfigPayload(
                enabled,
                refill,
                Math.max(1, Math.min(400, refillTicks)),
                Math.max(1, Math.min(3, carts)),
                consumeRails);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
