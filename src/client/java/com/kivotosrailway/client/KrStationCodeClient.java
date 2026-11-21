package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodeNetworking;
import com.kivotosrailway.KrStationCodes;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.HashMap;
import java.util.Map;

public final class KrStationCodeClient {
	private static final Map<Integer, String> LINE_CODES = new HashMap<>();
	private static final Map<Integer, Integer> LINE_TEXT_COLORS = new HashMap<>();
	private static final Map<Long, Map<Integer, String>> STATION_NUMBERS = new HashMap<>();
	private static final Map<Long, String> ROUTE_SERVICE_NAMES = new HashMap<>();
	private static int revision;
	private static boolean ready;
	private static int nextConsoleRequestId;
	private static int lastConsoleRequestId;
	private static int lastConsoleResult = -1;

	private KrStationCodeClient() {
	}

	public static void register() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			clear();
			lastConsoleResult = -1;
		});
		ClientPlayNetworking.registerGlobalReceiver(KrStationCodeNetworking.SNAPSHOT, (client, handler, packet, responseSender) -> {
			final CompoundTag snapshot = packet.readNbt();
			client.execute(() -> apply(snapshot));
		});
		ClientPlayNetworking.registerGlobalReceiver(KrStationCodeNetworking.CONSOLE_RESULT, (client, handler, packet, responseSender) -> {
			final int requestId = packet.readVarInt();
			final int result = packet.readUnsignedByte();
			client.execute(() -> {
				if (requestId >= lastConsoleRequestId) {
					lastConsoleRequestId = requestId;
					lastConsoleResult = result;
				}
			});
		});
	}

	public static int consoleResult(int requestId) {
		return requestId == lastConsoleRequestId ? lastConsoleResult : -1;
	}

	public static int saveConsoleLine(long routeId, int color, String oldCode, String newCode,
			int oldTextColor, int newTextColor, Map<Long, String> oldValues, Map<Long, String> newValues) {
		if (!ClientPlayNetworking.canSend(KrStationCodeNetworking.CONSOLE_LINE_UPDATE)
				|| !valid(oldCode, KrStationCodeNetworking.MAX_CODE_LENGTH)
				|| !valid(newCode, KrStationCodeNetworking.MAX_CODE_LENGTH)
				|| newValues.size() > KrStationCodeNetworking.MAX_BATCH_ENTRIES
				|| !oldValues.keySet().equals(newValues.keySet())
				|| oldValues.values().stream().anyMatch(value -> !valid(value, KrStationCodeNetworking.MAX_CODE_LENGTH))
				|| newValues.values().stream().anyMatch(value -> !valid(value, KrStationCodeNetworking.MAX_CODE_LENGTH))) return -1;
		final int requestId = ++nextConsoleRequestId;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeVarInt(requestId);
		packet.writeLong(routeId);
		packet.writeInt(color);
		packet.writeUtf(oldCode.trim(), KrStationCodeNetworking.MAX_CODE_LENGTH);
		packet.writeUtf(newCode.trim(), KrStationCodeNetworking.MAX_CODE_LENGTH);
		packet.writeByte(oldTextColor);
		packet.writeByte(newTextColor);
		packet.writeVarInt(newValues.size());
		newValues.forEach((stationId, value) -> {
			packet.writeLong(stationId);
			packet.writeUtf(oldValues.get(stationId).trim(), KrStationCodeNetworking.MAX_CODE_LENGTH);
			packet.writeUtf(value.trim(), KrStationCodeNetworking.MAX_CODE_LENGTH);
		});
		ClientPlayNetworking.send(KrStationCodeNetworking.CONSOLE_LINE_UPDATE, packet);
		return requestId;
	}

	public static int saveConsoleService(long routeId, String oldName, String newName) {
		if (!ClientPlayNetworking.canSend(KrStationCodeNetworking.CONSOLE_SERVICE_UPDATE)
				|| !valid(oldName, KrStationCodeNetworking.MAX_SERVICE_NAME_LENGTH)
				|| !valid(newName, KrStationCodeNetworking.MAX_SERVICE_NAME_LENGTH)) return -1;
		final int requestId = ++nextConsoleRequestId;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeVarInt(requestId);
		packet.writeLong(routeId);
		packet.writeUtf(oldName.trim(), KrStationCodeNetworking.MAX_SERVICE_NAME_LENGTH);
		packet.writeUtf(newName.trim(), KrStationCodeNetworking.MAX_SERVICE_NAME_LENGTH);
		ClientPlayNetworking.send(KrStationCodeNetworking.CONSOLE_SERVICE_UPDATE, packet);
		return requestId;
	}

	private static boolean valid(String value, int maxLength) {
		return value != null && value.trim().length() <= maxLength;
	}

	public static void request() {
		if (ClientPlayNetworking.canSend(KrStationCodeNetworking.REQUEST)) {
			ClientPlayNetworking.send(KrStationCodeNetworking.REQUEST, new FriendlyByteBuf(Unpooled.buffer()));
		}
	}

	public static void update(boolean station, long id, int color, String value) {
		if (!ClientPlayNetworking.canSend(KrStationCodeNetworking.UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeBoolean(station);
		packet.writeLong(id);
		packet.writeInt(color);
		packet.writeUtf(value.trim(), 24);
		ClientPlayNetworking.send(KrStationCodeNetworking.UPDATE, packet);
	}

	public static void updateStationBatch(long routeId, int color, Map<Long, String> changes) {
		if (changes.isEmpty() || changes.size() > KrStationCodeNetworking.MAX_BATCH_ENTRIES
				|| !ClientPlayNetworking.canSend(KrStationCodeNetworking.BATCH_UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeLong(routeId);
		packet.writeInt(color);
		packet.writeVarInt(changes.size());
		changes.forEach((stationId, value) -> {
			packet.writeLong(stationId);
			packet.writeUtf(value.trim(), 24);
		});
		ClientPlayNetworking.send(KrStationCodeNetworking.BATCH_UPDATE, packet);
	}

	public static void updateRouteService(long routeId, String name) {
		if (!ClientPlayNetworking.canSend(KrStationCodeNetworking.ROUTE_SERVICE_UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeLong(routeId);
		packet.writeUtf(name.trim(), KrStationCodeNetworking.MAX_SERVICE_NAME_LENGTH);
		ClientPlayNetworking.send(KrStationCodeNetworking.ROUTE_SERVICE_UPDATE, packet);
	}

	public static void updateLineTextColor(long routeId, int color, int mode) {
		if (!ClientPlayNetworking.canSend(KrStationCodeNetworking.LINE_TEXT_COLOR_UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeLong(routeId);
		packet.writeInt(color);
		packet.writeByte(mode);
		ClientPlayNetworking.send(KrStationCodeNetworking.LINE_TEXT_COLOR_UPDATE, packet);
	}

	public static String lineCode(int color) {
		return LINE_CODES.getOrDefault(color, "");
	}

	public static int lineTextColor(int color) {
		return LINE_TEXT_COLORS.getOrDefault(color, KrStationCodes.TEXT_COLOR_WHITE);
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

	public static String routeServiceName(long routeId) {
		return ROUTE_SERVICE_NAMES.getOrDefault(routeId, "");
	}

	private static void clear() {
		LINE_CODES.clear();
		LINE_TEXT_COLORS.clear();
		STATION_NUMBERS.clear();
		ROUTE_SERVICE_NAMES.clear();
		ready = false;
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
		final CompoundTag textColors = snapshot.getCompound("line_text_colors");
		for (final String color : textColors.getAllKeys()) {
			try {
				final int mode = textColors.getInt(color);
				if (mode == KrStationCodes.TEXT_COLOR_BLACK)
					LINE_TEXT_COLORS.put(Integer.parseInt(color), mode);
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
		final CompoundTag services = snapshot.getCompound("route_services");
		for (final String id : services.getAllKeys()) {
			try {
				ROUTE_SERVICE_NAMES.put(Long.parseLong(id), services.getString(id));
			} catch (NumberFormatException ignored) {
			}
		}
		ready = true;
		revision++;
		KrLanzhouPsdRouteTextureCache.invalidate();
		KrTokyuPsdTextureCache.invalidate();
		KrPsdMultiServiceTextureCache.invalidate();
	}
}
