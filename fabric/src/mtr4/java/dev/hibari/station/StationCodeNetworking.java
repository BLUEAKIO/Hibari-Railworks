package dev.hibari.station;

import dev.hibari.HibariRailworksMod;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class StationCodeNetworking {
	public static final ResourceLocation REQUEST = id("station_codes_request");
	public static final ResourceLocation UPDATE = id("station_codes_update");
	public static final ResourceLocation BATCH_UPDATE = id("station_codes_batch_update");
	public static final ResourceLocation SNAPSHOT = id("station_codes_snapshot");
	public static final ResourceLocation POWER_SUPPLY_UPDATE = id("line_power_supply_update");
	public static final ResourceLocation BRANCH_UPDATE = id("branch_update");
	public static final ResourceLocation EXPRESS_UPDATE = id("express_update");
	public static final ResourceLocation COLOR_MIGRATION = id("station_color_migration");
	private static final LinePowerSupplyService POWER_SUPPLIES = new LinePowerSupplyService();
	private static final StationCodeService CODES = new StationCodeService();
	private static final long REQUEST_INTERVAL_NANOS = 2_000_000_000L;
	private static final Map<UUID, Long> LAST_REQUEST = new ConcurrentHashMap<>();

	private StationCodeNetworking() { }

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendSnapshot(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST_REQUEST.remove(handler.player.getUUID());
			CODES.forget(handler.player.getUUID());
			POWER_SUPPLIES.forget(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LAST_REQUEST.clear();
			CODES.clear();
			POWER_SUPPLIES.clear();
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> sendSnapshot(player));
		ServerTickEvents.END_SERVER_TICK.register(server -> CODES.flush(server, StationCodeNetworking::sendSnapshot));
		ServerPlayNetworking.registerGlobalReceiver(REQUEST, (server, player, handler, packet, responseSender) -> {
			final UUID playerId = player.getUUID();
			final long now = System.nanoTime();
			final boolean[] allowed = {false};
			LAST_REQUEST.compute(playerId, (id, previous) -> {
				if (previous == null || now - previous >= REQUEST_INTERVAL_NANOS) {
					allowed[0] = true;
					return now;
				}
				return previous;
			});
			if (allowed[0]) server.execute(() -> sendSnapshot(player));
		});
		ServerPlayNetworking.registerGlobalReceiver(UPDATE, (server, player, handler, packet, responseSender) -> {
			if (!CODES.allowUpdate(player.getUUID())) return;
			final StationCodeEdit edit = StationCodeEdit.read(packet);
			server.execute(() -> CODES.update(player, edit.station(), edit.id(), edit.color(), edit.value()));
		});
		ServerPlayNetworking.registerGlobalReceiver(POWER_SUPPLY_UPDATE, (server, player, handler, packet, responseSender) -> {
			if (!POWER_SUPPLIES.allowUpdate(player.getUUID())) return;
			final long routeId = packet.readLong();
			final String supplyId = packet.readUtf(LinePowerSupply.MAX_ID_LENGTH);
			server.execute(() -> {
				if (POWER_SUPPLIES.update(player, routeId, supplyId)) CODES.markDirty(player.serverLevel());
				else if (!player.isRemoved()) sendSnapshot(player);
			});
		});
		ServerPlayNetworking.registerGlobalReceiver(EXPRESS_UPDATE, (server, player, handler, packet, responseSender) -> {
			if (!CODES.allowUpdate(player.getUUID())) return;
			final ExpressEdit edit = ExpressEdit.read(packet);
			server.execute(() -> {
				if (!CODES.updateExpress(player, edit) && !player.isRemoved()) sendSnapshot(player);
			});
		});
		ServerPlayNetworking.registerGlobalReceiver(BRANCH_UPDATE, (server, player, handler, packet, responseSender) -> {
			if (!CODES.allowBranch(player.getUUID())) return;
			final BranchEdit edit = BranchEdit.read(packet);
			server.execute(() -> {
				if (!CODES.updateBranch(player, edit) && !player.isRemoved()) sendSnapshot(player);
			});
		});
		ServerPlayNetworking.registerGlobalReceiver(BATCH_UPDATE, (server, player, handler, packet, responseSender) -> {
			if (!CODES.allowBatch(player.getUUID())) return;
			final StationCodeEdit.Batch edit = StationCodeEdit.Batch.read(packet);
			server.execute(() -> CODES.updateBatch(player, edit.routeId(), edit.color(), edit.changes()));
		});
		ServerPlayNetworking.registerGlobalReceiver(COLOR_MIGRATION, (server, player, handler, packet, responseSender) -> {
			final int oldColor = packet.readInt();
			final int newColor = packet.readInt();
			if (!CODES.allowUpdate(player.getUUID())) return;
			server.execute(() -> CODES.migrateColor(player, oldColor, newColor));
		});
	}

	private static void sendSnapshot(ServerPlayer player) {
		sendSnapshot(player, CODES.snapshot(player.serverLevel()));
	}

	private static void sendSnapshot(ServerPlayer player, CompoundTag snapshot) {
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeNbt(snapshot);
		ServerPlayNetworking.send(player, SNAPSHOT, packet);
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation(HibariRailworksMod.MOD_ID, path);
	}
}
