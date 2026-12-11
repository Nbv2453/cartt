package com.autocart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Serverseitige Logik: Pfeil erkennen, Landepunkt vorausberechnen,
 * Schienen + Loren setzen und (optional) automatisch nachfüllen.
 */
public final class CartPlacer {
    private static final Map<UUID, ConfigPayload> SETTINGS = new HashMap<>();
    private static final Map<UUID, Long> LAST_SHOT = new HashMap<>();
    private static final List<Shot> PENDING = new ArrayList<>();
    private static final List<Station> STATIONS = new ArrayList<>();

    private static final int MAX_STATIONS_PER_PLAYER = 4;
    private static final int STATION_LIFETIME_TICKS = 20 * 60 * 20; // 20 Minuten
    private static final int SHOT_COOLDOWN_TICKS = 8;               // gegen Multishot-Spam

    private record Shot(UUID player, ServerLevel level, Vec3 pos, Vec3 vel) {}

    private static final class Station {
        final UUID owner;
        final ResourceKey<Level> dimension;
        final List<BlockPos> rails;
        final Direction facing;
        final long expires;
        long nextRefill;
        boolean warned;

        Station(UUID owner, ResourceKey<Level> dimension, List<BlockPos> rails, Direction facing,
                long expires, long nextRefill) {
            this.owner = owner;
            this.dimension = dimension;
            this.rails = rails;
            this.facing = facing;
            this.expires = expires;
            this.nextRefill = nextRefill;
        }
    }

    private CartPlacer() {}

    // ------------------------------------------------------------------ Einstellungen

    public static void setSettings(ServerPlayer player, ConfigPayload cfg) {
        SETTINGS.put(player.getUUID(), cfg);
    }

    private static ConfigPayload settings(ServerPlayer player) {
        return SETTINGS.getOrDefault(player.getUUID(), ConfigPayload.DEFAULT);
    }

    public static void forget(UUID player) {
        SETTINGS.remove(player);
        LAST_SHOT.remove(player);
        STATIONS.removeIf(s -> s.owner.equals(player));
    }

    // ------------------------------------------------------------------ Pfeil erkennen

    public static void onEntityLoad(Entity entity, ServerLevel level) {
        EntityType<?> type = entity.getType();
        if (type != EntityType.ARROW && type != EntityType.SPECTRAL_ARROW) return;
        if (entity.tickCount != 0) return; // nur frisch abgeschossene Pfeile
        if (!(entity instanceof Projectile projectile)) return;
        if (!(projectile.getOwner() instanceof ServerPlayer player)) return;
        if (!settings(player).enabled()) return;
        // Erst am Tick-Ende verarbeiten (nicht mitten im Spawn des Pfeils).
        PENDING.add(new Shot(player.getUUID(), level, entity.position(), entity.getDeltaMovement()));
    }

    // ------------------------------------------------------------------ Tick

    public static void tick(MinecraftServer server) {
        if (!PENDING.isEmpty()) {
            List<Shot> work = new ArrayList<>(PENDING);
            PENDING.clear();
            for (Shot shot : work) {
                handleShot(server, shot);
            }
        }
        if (STATIONS.isEmpty()) return;

        long now = server.getTickCount();
        Iterator<Station> it = STATIONS.iterator();
        while (it.hasNext()) {
            Station st = it.next();
            if (now >= st.expires) {
                it.remove();
                continue;
            }
            if (now < st.nextRefill) continue;

            ServerPlayer owner = server.getPlayerList().getPlayer(st.owner);
            ServerLevel level = server.getLevel(st.dimension);
            if (owner == null || level == null) {
                it.remove();
                continue;
            }
            ConfigPayload cfg = settings(owner);
            st.nextRefill = now + cfg.refillTicks();
            if (!cfg.enabled() || !cfg.refill()) continue;

            refill(owner, level, st);
            if (st.rails.isEmpty()) it.remove();
        }
    }

    // ------------------------------------------------------------------ Schuss verarbeiten

    private static void handleShot(MinecraftServer server, Shot shot) {
        ServerPlayer player = server.getPlayerList().getPlayer(shot.player());
        if (player == null) return;
        ConfigPayload cfg = settings(player);
        if (!cfg.enabled()) return;

        long now = server.getTickCount();
        Long last = LAST_SHOT.get(shot.player());
        if (last != null && now - last < SHOT_COOLDOWN_TICKS) return;

        if (!player.isCreative() && countItem(player, Items.MINECART) < 1) {
            player.displayClientMessage(Component.literal("Auto Cart: keine Lore im Inventar"), true);
            return;
        }

        ServerLevel level = shot.level();
        BlockHitResult hit = predictLanding(level, player, shot.pos(), shot.vel());
        if (hit == null) return;
        BlockPos start = findRailSpot(level, hit);
        if (start == null) return;
        LAST_SHOT.put(shot.player(), now);

        // Zug-Richtung = horizontale Flugrichtung des Pfeils
        Direction facing = Direction.getApproximateNearest(shot.vel().x, 0.0, shot.vel().z);
        RailShape shape = facing.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;

        List<BlockPos> wanted = new ArrayList<>();
        wanted.add(start);
        for (int i = 1; i < cfg.carts(); i++) {
            BlockPos next = wanted.get(i - 1).relative(facing);
            if (!isRail(level, next) && !canPlaceRail(level, next)) break;
            wanted.add(next);
        }

        List<BlockPos> rails = new ArrayList<>();
        for (BlockPos pos : wanted) {
            if (!isRail(level, pos)) {
                if (cfg.consumeRails() && !takeItem(player, Items.RAIL)) break;
                level.setBlock(pos, Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, shape), 3);
            }
            rails.add(pos);
        }

        int placedCarts = 0;
        for (BlockPos pos : rails) {
            if (hasCart(level, pos)) continue;
            if (!takeItem(player, Items.MINECART)) break;
            if (spawnCart(level, pos, facing)) placedCarts++;
        }

        if (placedCarts > 0 && cfg.refill() && !rails.isEmpty()) {
            createStation(server, player, level, rails, facing, cfg);
        }
    }

    private static void createStation(MinecraftServer server, ServerPlayer player, ServerLevel level,
                                      List<BlockPos> rails, Direction facing, ConfigPayload cfg) {
        long now = server.getTickCount();
        STATIONS.add(new Station(player.getUUID(), level.dimension(), new ArrayList<>(rails), facing,
                now + STATION_LIFETIME_TICKS, now + cfg.refillTicks()));

        // Pro Spieler nur wenige Stationen gleichzeitig: älteste fliegt raus.
        int count = 0;
        for (Station s : STATIONS) if (s.owner.equals(player.getUUID())) count++;
        Iterator<Station> it = STATIONS.iterator();
        while (count > MAX_STATIONS_PER_PLAYER && it.hasNext()) {
            Station s = it.next();
            if (s.owner.equals(player.getUUID())) {
                it.remove();
                count--;
            }
        }
    }

    // ------------------------------------------------------------------ Nachfüllen

    private static void refill(ServerPlayer owner, ServerLevel level, Station st) {
        Iterator<BlockPos> it = st.rails.iterator();
        while (it.hasNext()) {
            BlockPos pos = it.next();
            if (!level.hasChunkAt(pos)) continue;
            if (!isRail(level, pos)) {
                it.remove(); // Schiene wurde abgebaut
                continue;
            }
            if (hasCart(level, pos)) continue;
            if (!takeItem(owner, Items.MINECART)) {
                if (!st.warned) {
                    st.warned = true;
                    owner.displayClientMessage(Component.literal("Auto Cart: keine Loren mehr zum Nachfüllen"), true);
                }
                return;
            }
            st.warned = false;
            spawnCart(level, pos, st.facing);
        }
    }

    // ------------------------------------------------------------------ Flugbahn

    /** Simuliert die Pfeilphysik (Luftwiderstand 0.99, Gravitation 0.05) bis zum ersten Block. */
    private static BlockHitResult predictLanding(ServerLevel level, Entity context, Vec3 start, Vec3 velocity) {
        Vec3 pos = start;
        Vec3 vel = velocity;
        for (int i = 0; i < 400; i++) {
            Vec3 next = pos.add(vel);
            BlockHitResult hit = level.clip(new ClipContext(pos, next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context));
            if (hit.getType() == HitResult.Type.BLOCK) return hit;
            pos = next;
            if (pos.y < level.getMinY() - 16) return null;
            vel = vel.scale(0.99).add(0.0, -0.05, 0.0);
        }
        return null;
    }

    private static BlockPos findRailSpot(ServerLevel level, BlockHitResult hit) {
        Direction side = hit.getDirection();
        BlockPos base = hit.getBlockPos();
        BlockPos candidate = side == Direction.DOWN ? base.below() : base.relative(side);
        // Bei Treffer an einer Wand oder Decke: nach unten bis zum Boden suchen.
        for (int i = 0; i < 5; i++) {
            BlockPos p = candidate.below(i);
            if (isRail(level, p) || canPlaceRail(level, p)) return p;
        }
        return null;
    }

    // ------------------------------------------------------------------ Hilfsfunktionen

    private static boolean isRail(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof BaseRailBlock;
    }

    private static boolean canPlaceRail(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).canBeReplaced()
                && level.getFluidState(pos).isEmpty()
                && Blocks.RAIL.defaultBlockState().canSurvive(level, pos);
    }

    private static boolean hasCart(ServerLevel level, BlockPos pos) {
        return !level.getEntities((Entity) null, new AABB(pos), e -> e.getType() == EntityType.MINECART).isEmpty();
    }

    private static boolean spawnCart(ServerLevel level, BlockPos pos, Direction facing) {
        Entity cart = EntityType.MINECART.create(level, EntitySpawnReason.TRIGGERED);
        if (cart == null) return false;
        cart.setPos(pos.getX() + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5);
        cart.setYRot(facing.toYRot());
        return level.addFreshEntity(cart);
    }

    private static int countItem(ServerPlayer player, Item item) {
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    /** Nimmt 1 Item aus dem Inventar. Im Kreativmodus ist alles gratis. */
    private static boolean takeItem(ServerPlayer player, Item item) {
        if (player.isCreative()) return true;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(item)) {
                stack.shrink(1);
                inv.setChanged();
                return true;
            }
        }
        return false;
    }
}
