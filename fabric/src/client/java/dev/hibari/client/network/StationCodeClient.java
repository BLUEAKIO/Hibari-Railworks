package dev.hibari.client.network;

import dev.hibari.station.StationCodeNetworking;
import dev.hibari.station.LinePowerSupply;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.HashMap;
import java.util.Map;

public final class StationCodeClient {
	private static final Map<Integer, String> LINE_CODES = new HashMap<>();
	private static final Map<Long, Map<Integer, String>> STATION_NUMBERS = new HashMap<>();
	private static final Map<Long, LinePowerSupply> POWER_SUPPLIES = new HashMap<>();
	private static int revision;
	private static boolean ready;

	private StationCodeClient() {
	}

	public static void register() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
		ClientPlayNetworking.registerGlobalReceiver(StationCodeNetworking.SNAPSHOT, (client, handler, packet, responseSender) -> {
			final CompoundTag snapshot = packet.readNbt();
			client.execute(() -> apply(snapshot));
		});
	}

	public static void request() {
		if (ClientPlayNetworking.canSend(StationCodeNetworking.REQUEST)) {
			ClientPlayNetworking.send(StationCodeNetworking.REQUEST, new FriendlyByteBuf(Unpooled.buffer()));
		}
	}

	public static void update(boolean station, long id, int color, String value) {
		if (!ClientPlayNetworking.canSend(StationCodeNetworking.UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeBoolean(station);
		packet.writeLong(id);
		packet.writeInt(color);
		packet.writeUtf(value.trim(), 24);
		ClientPlayNetworking.send(StationCodeNetworking.UPDATE, packet);
	}

	public static void updateStationBatch(long routeId, int color, Map<Long, String> changes) {
		if (changes.isEmpty() || changes.size() > StationCodeNetworking.MAX_BATCH_ENTRIES
				|| !ClientPlayNetworking.canSend(StationCodeNetworking.BATCH_UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeLong(routeId);
		packet.writeInt(color);
		packet.writeVarInt(changes.size());
		changes.forEach((stationId, value) -> {
			packet.writeLong(stationId);
			packet.writeUtf(value.trim(), 24);
		});
		ClientPlayNetworking.send(StationCodeNetworking.BATCH_UPDATE, packet);
	}

	public static String lineCode(int color) {
		return LINE_CODES.getOrDefault(color, "");
	}

	/** Read by route ID when resolving future Guangzhou door content. */
	public static LinePowerSupply powerSupply(long routeId) {
		return POWER_SUPPLIES.getOrDefault(routeId, LinePowerSupply.DEFAULT);
	}

	public static boolean canEditPowerSupply() {
		return ready && ClientPlayNetworking.canSend(StationCodeNetworking.POWER_SUPPLY_UPDATE);
	}

	public static void updatePowerSupply(long routeId, LinePowerSupply supply) {
		if (!canEditPowerSupply()) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeLong(routeId);
		packet.writeUtf(supply.id(), LinePowerSupply.MAX_ID_LENGTH);
		ClientPlayNetworking.send(StationCodeNetworking.POWER_SUPPLY_UPDATE, packet);
	}

	public static boolean isReady() {
		return ready;
	}

	public static int revision() {
		return revision;
	}

	public static String stationNumber(long stationId, int color) {
		return STATION_NUMBERS.getOrDefault(stationId, Map.of()).getOrDefault(color, "");
	}

	private static void clear() {
		LINE_CODES.clear();
		STATION_NUMBERS.clear();
		POWER_SUPPLIES.clear();
		ready = false;
		revision++;
	}

	private static void apply(CompoundTag snapshot) {
		clear();
		if (snapshot == null) return;
		final CompoundTag lines = snapshot.getCompound("lines");
		for (final String color : lines.getAllKeys()) {
			try {
				LINE_CODES.put(Integer.parseInt(color), lines.getString(color));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag stations = snapshot.getCompound("stations");
		for (final String id : stations.getAllKeys()) {
			try {
				final Map<Integer, String> numbers = new HashMap<>();
				final CompoundTag entry = stations.getCompound(id);
				for (final String color : entry.getAllKeys()) {
					try {
						numbers.put(Integer.parseInt(color), entry.getString(color));
					} catch (NumberFormatException ignored) {
					}
				}
				STATION_NUMBERS.put(Long.parseLong(id), numbers);
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag supplies = snapshot.getCompound("power_supplies");
		for (final String id : supplies.getAllKeys()) {
			try {
				LinePowerSupply.byId(supplies.getString(id))
						.ifPresent(supply -> POWER_SUPPLIES.put(Long.parseLong(id), supply));
			} catch (NumberFormatException ignored) {
			}
		}
		ready = true;
		revision++;
	}
}
