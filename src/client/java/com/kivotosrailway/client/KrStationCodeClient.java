package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodeNetworking;
import com.kivotosrailway.KrStationCodes;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class KrStationCodeClient {
	private static final Map<Integer, String> LINE_CODES = new HashMap<>();
	private static final Map<Long, String> ROUTE_CODES = new HashMap<>();
	private record LineRecord(int textColor, Map<Long, String> stationNumbers) { }
	private static final Map<String, LineRecord> LINE_RECORDS = new HashMap<>();
	private static final Map<Integer, Integer> LINE_TEXT_COLORS = new HashMap<>();
	private static final Map<Long, Map<Integer, String>> STATION_NUMBERS = new HashMap<>();
	private static final Map<Long, String> ROUTE_SERVICE_NAMES = new HashMap<>();
	private static int revision;
	private static boolean ready;
	private static int nextConsoleRequestId;
	private static int lastConsoleRequestId;
	private static int lastConsoleResult = -1;
	private static boolean importMtrLineInfo = true;
	private static long settingsRevision;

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
			int oldTextColor, int newTextColor, Map<Long, String> oldValues, Map<Long, String> newValues,
			boolean confirmCodeCollision) {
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
		packet.writeBoolean(confirmCodeCollision);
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

	public static int saveLineSource(long expectedRevision, boolean expected, boolean enabled) {
		final var level = Minecraft.getInstance().level;
		if (level == null || !ClientPlayNetworking.canSend(KrStationCodeNetworking.LINE_SOURCE_UPDATE)) return -1;
		final int requestId = ++nextConsoleRequestId;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeVarInt(requestId);
		packet.writeResourceLocation(level.dimension().location());
		packet.writeLong(expectedRevision);
		packet.writeBoolean(expected);
		packet.writeBoolean(enabled);
		ClientPlayNetworking.send(KrStationCodeNetworking.LINE_SOURCE_UPDATE, packet);
		return requestId;
	}

	public static boolean importMtrLineInfo() {
		return importMtrLineInfo;
	}

	public static long settingsRevision() {
		return settingsRevision;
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

	public static String lineCode(long routeId, int color) {
		return ROUTE_CODES.getOrDefault(routeId, lineCode(color));
	}

	public static boolean hasLineRecord(String code) {
		return code != null && !code.trim().isEmpty()
				&& LINE_RECORDS.containsKey(code.trim().toUpperCase(Locale.ROOT));
	}

	private static LineRecord lineRecord(long routeId, int color) {
		final String code = lineCode(routeId, color);
		return LINE_RECORDS.get(code.trim().toUpperCase(Locale.ROOT));
	}

	public static int lineTextColor(int color) {
		return LINE_TEXT_COLORS.getOrDefault(color, KrStationCodes.TEXT_COLOR_WHITE);
	}

	public static int lineTextColor(long routeId, int color) {
		final LineRecord record = lineRecord(routeId, color);
		return record == null ? lineTextColor(color) : record.textColor();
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

	public static String stationNumber(long stationId, long routeId, int color) {
		final LineRecord record = lineRecord(routeId, color);
		return record == null ? stationNumber(stationId, color)
				: record.stationNumbers().getOrDefault(stationId, "");
	}

	public static String routeServiceName(long routeId) {
		return ROUTE_SERVICE_NAMES.getOrDefault(routeId, "");
	}

	/** Read-only copies for the current dimension's console health report. */
	public static Map<Long, String> configuredRouteCodes() {
		return Map.copyOf(ROUTE_CODES);
	}

	public static Set<String> configuredLineRecords() {
		return Set.copyOf(LINE_RECORDS.keySet());
	}

	public static Map<Long, String> configuredRouteServices() {
		return Map.copyOf(ROUTE_SERVICE_NAMES);
	}

	private static void clear() {
		importMtrLineInfo = true;
		settingsRevision = 0;
		LINE_CODES.clear();
		ROUTE_CODES.clear();
		LINE_RECORDS.clear();
		LINE_TEXT_COLORS.clear();
		STATION_NUMBERS.clear();
		ROUTE_SERVICE_NAMES.clear();
		ready = false;
	}

	private static void apply(CompoundTag snapshot) {
		clear();
		if (snapshot == null) return;
		importMtrLineInfo = !snapshot.contains("import_mtr_line_info") || snapshot.getBoolean("import_mtr_line_info");
		settingsRevision = snapshot.getLong("settings_revision");
		final CompoundTag lines = snapshot.getCompound("lines");
		for (final String color : lines.getAllKeys()) {
			try {
				LINE_CODES.put(Integer.parseInt(color), lines.getString(color));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag routeCodes = snapshot.getCompound("route_line_codes");
		for (final String routeId : routeCodes.getAllKeys()) {
			try { ROUTE_CODES.put(Long.parseLong(routeId), routeCodes.getString(routeId)); }
			catch (NumberFormatException ignored) { }
		}
		final CompoundTag records = snapshot.getCompound("line_records");
		for (final String code : records.getAllKeys()) {
			final CompoundTag record = records.getCompound(code);
			final Map<Long, String> numbers = new HashMap<>();
			final CompoundTag stations = record.getCompound("stations");
			for (final String stationId : stations.getAllKeys()) {
				try { numbers.put(Long.parseLong(stationId), stations.getString(stationId)); }
				catch (NumberFormatException ignored) { }
			}
			LINE_RECORDS.put(code.trim().toUpperCase(Locale.ROOT),
					new LineRecord(record.getInt("text_color"), Map.copyOf(numbers)));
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
