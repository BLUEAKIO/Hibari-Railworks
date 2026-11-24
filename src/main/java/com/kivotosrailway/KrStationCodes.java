package com.kivotosrailway;

import mtr.data.Route;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Per-dimension KR display metadata; YMTR's serialized objects stay untouched. */
public final class KrStationCodes extends SavedData {
	public static final int TEXT_COLOR_WHITE = 0;
	public static final int TEXT_COLOR_BLACK = 1;
	static final String DATA_NAME = "kivotosrailway_station_codes";
	private final Map<Integer, String> lineCodes = new HashMap<>();
	/** A line code owns the durable metadata; color only resolves imported MTR routes to it. */
	private final Map<String, LineRecord> linesByCode = new HashMap<>();
	private final Map<Integer, Integer> lineTextColors = new HashMap<>();
	private final Map<Long, Map<Integer, String>> stationNumbers = new HashMap<>();
	private final Map<Long, Integer> routeColors = new HashMap<>();
	private final Map<Long, String> routeLineCodes = new HashMap<>();
	private final Map<Long, String> routeServiceNames = new HashMap<>();
	private boolean importMtrLineInfo = true;
	private long settingsRevision;

	private static final class LineRecord {
		private int textColor = TEXT_COLOR_WHITE;
		private final Map<Long, String> stationNumbers = new HashMap<>();

		private LineRecord copy() {
			final LineRecord copy = new LineRecord();
			copy.textColor = textColor;
			copy.stationNumbers.putAll(stationNumbers);
			return copy;
		}
	}

	private static String codeKey(String code) {
		return code.trim().toUpperCase(Locale.ROOT);
	}

	private LineRecord lineRecord(int color) {
		final String code = lineCode(color);
		return code.isBlank() ? null : linesByCode.get(codeKey(code));
	}

	private LineRecord lineRecord(long routeId, int color) {
		final String code = lineCode(routeId, color);
		return code.isBlank() ? null : linesByCode.get(codeKey(code));
	}

	public boolean importMtrLineInfo() {
		return importMtrLineInfo;
	}

	public long settingsRevision() {
		return settingsRevision;
	}

	public void setImportMtrLineInfo(boolean enabled) {
		if (importMtrLineInfo == enabled) return;
		importMtrLineInfo = enabled;
		settingsRevision++;
		setDirty();
	}

	public static KrStationCodes get(ServerLevel level) {
		return KrWorldDataStore.codes(level);
	}

	public String lineCode(int color) {
		return lineCodes.getOrDefault(color, "");
	}

	public String lineCode(long routeId, int color) {
		return routeLineCodes.getOrDefault(routeId, lineCode(color));
	}

	public boolean hasLineRecord(String code) {
		return !codeKey(code).isEmpty() && linesByCode.containsKey(codeKey(code));
	}

	public void bindRouteCode(long routeId, String code) {
		if (code.isBlank()) routeLineCodes.remove(routeId);
		else routeLineCodes.put(routeId, code.trim());
		setDirty();
	}

	/** Assigns an official code to the selected MTR routes without changing other routes of the same color. */
	public void assignCodeToRoutes(Collection<Long> routeIds, int color, String oldCode,
			String newCode, Collection<Long> stationIds) {
		newCode = newCode.trim();
		if (!newCode.isEmpty() && !linesByCode.containsKey(codeKey(newCode))) {
			final LineRecord previous = oldCode.isBlank() ? null : linesByCode.get(codeKey(oldCode));
			final LineRecord record = previous == null ? new LineRecord() : previous.copy();
			if (previous == null) {
				record.textColor = lineTextColors.getOrDefault(color, TEXT_COLOR_WHITE);
				for (final long stationId : stationIds) {
					final String number = stationNumbers.getOrDefault(stationId, Map.of()).get(color);
					if (number != null) record.stationNumbers.put(stationId, number);
				}
			}
			linesByCode.put(codeKey(newCode), record);
		}
		for (final long routeId : routeIds) bindRouteCode(routeId, newCode);
	}

	public int lineTextColor(int color) {
		final LineRecord record = lineRecord(color);
		return record == null ? lineTextColors.getOrDefault(color, TEXT_COLOR_WHITE) : record.textColor;
	}

	public int lineTextColor(long routeId, int color) {
		final LineRecord record = lineRecord(routeId, color);
		return record == null ? lineTextColor(color) : record.textColor;
	}

	public void setLineTextColor(long routeId, int color, int mode) {
		final LineRecord record = lineRecord(routeId, color);
		if (record == null) setLineTextColor(color, mode);
		else if (mode == TEXT_COLOR_WHITE || mode == TEXT_COLOR_BLACK) {
			record.textColor = mode;
			setDirty();
		}
	}

	public void setLineTextColor(int color, int mode) {
		if (mode != TEXT_COLOR_WHITE && mode != TEXT_COLOR_BLACK) return;
		final LineRecord record = lineRecord(color);
		if (record != null) {
			record.textColor = mode;
			lineTextColors.remove(color);
		}
		else if (mode == TEXT_COLOR_WHITE) lineTextColors.remove(color);
		else lineTextColors.put(color, mode);
		setDirty();
	}

	public String stationNumber(long stationId, int color) {
		final LineRecord record = lineRecord(color);
		return record == null ? stationNumbers.getOrDefault(stationId, Map.of()).getOrDefault(color, "")
				: record.stationNumbers.getOrDefault(stationId, "");
	}

	public String stationNumber(long stationId, long routeId, int color) {
		final LineRecord record = lineRecord(routeId, color);
		return record == null ? stationNumber(stationId, color)
				: record.stationNumbers.getOrDefault(stationId, "");
	}

	public String routeServiceName(long routeId) {
		return routeServiceNames.getOrDefault(routeId, "");
	}

	public void setRouteServiceName(long routeId, String value) {
		if (value.isEmpty()) routeServiceNames.remove(routeId);
		else routeServiceNames.put(routeId, value);
		setDirty();
	}

	public void rememberRoutes(Collection<Route> routes) {
		for (final Route route : routes) {
			if (routeColors.putIfAbsent(route.id, route.color) == null) setDirty();
			final String code = lineCode(route.color);
			if (!code.isBlank() && routeLineCodes.putIfAbsent(route.id, code) == null) setDirty();
		}
	}

	public Integer previousRouteColor(long routeId) {
		return routeColors.get(routeId);
	}

	public void rememberRouteColor(long routeId, int color) {
		if (!Integer.valueOf(color).equals(routeColors.put(routeId, color))) setDirty();
	}

	public void setLineCode(int color, String value) {
		value = value.trim();
		final String previous = lineCode(color);
		if (!previous.isBlank() && !codeKey(previous).equals(codeKey(value))) {
			final String oldKey = codeKey(previous);
			final LineRecord old = linesByCode.get(oldKey);
			if (old != null && !value.isBlank()) {
				linesByCode.putIfAbsent(codeKey(value), old.copy());
			}
		}
		if (value.isEmpty()) {
			final LineRecord old = lineRecord(color);
			if (old != null) {
				if (old.textColor == TEXT_COLOR_BLACK) lineTextColors.put(color, old.textColor);
				old.stationNumbers.forEach((id, number) ->
						stationNumbers.computeIfAbsent(id, ignored -> new HashMap<>()).put(color, number));
			}
			lineCodes.remove(color);
		}
		else {
			lineCodes.put(color, value);
			promoteColor(color);
		}
		setDirty();
	}

	private void promoteColor(int color) {
		final String code = lineCode(color);
		if (code.isBlank()) return;
		if (linesByCode.containsKey(codeKey(code))) return;
		final LineRecord record = new LineRecord();
		linesByCode.put(codeKey(code), record);
		final Integer legacyMode = lineTextColors.remove(color);
		if (legacyMode != null && record.textColor == TEXT_COLOR_WHITE) record.textColor = legacyMode;
		for (final var iterator = stationNumbers.entrySet().iterator(); iterator.hasNext();) {
			final var entry = iterator.next();
			final String number = entry.getValue().remove(color);
			if (number != null) record.stationNumbers.putIfAbsent(entry.getKey(), number);
			if (entry.getValue().isEmpty()) iterator.remove();
		}
	}

	public void setStationNumber(long stationId, int color, String value) {
		final LineRecord record = lineRecord(color);
		if (record != null) {
			final Map<Integer, String> temporary = stationNumbers.get(stationId);
			if (temporary != null) {
				temporary.remove(color);
				if (temporary.isEmpty()) stationNumbers.remove(stationId);
			}
			if (value.isEmpty()) record.stationNumbers.remove(stationId);
			else record.stationNumbers.put(stationId, value);
			setDirty();
			return;
		}
		if (value.isEmpty()) {
			final Map<Integer, String> numbers = stationNumbers.get(stationId);
			if (numbers != null) {
				numbers.remove(color);
				if (numbers.isEmpty()) stationNumbers.remove(stationId);
			}
		} else {
			stationNumbers.computeIfAbsent(stationId, ignored -> new HashMap<>()).put(color, value);
		}
		setDirty();
	}

	public void setStationNumber(long stationId, long routeId, int color, String value) {
		final LineRecord record = lineRecord(routeId, color);
		if (record == null) setStationNumber(stationId, color, value);
		else {
			if (value.isEmpty()) record.stationNumbers.remove(stationId);
			else record.stationNumbers.put(stationId, value);
			setDirty();
		}
	}

	public void moveColor(int oldColor, int newColor) {
		if (oldColor == newColor) return;
		final String lineCode = lineCodes.remove(oldColor);
		if (lineCode != null) lineCodes.putIfAbsent(newColor, lineCode);
		final Integer textColor = lineTextColors.remove(oldColor);
		if (textColor != null) lineTextColors.putIfAbsent(newColor, textColor);
		for (final Map<Integer, String> numbers : stationNumbers.values()) {
			final String number = numbers.remove(oldColor);
			if (number != null) numbers.putIfAbsent(newColor, number);
		}
		setDirty();
	}

	/** Copy shared-color metadata for one recolored route without removing the old route's codes. */
	public void copyColor(int oldColor, int newColor, Collection<Long> stationIds) {
		if (oldColor == newColor) return;
		final String lineCode = lineCodes.get(oldColor);
		if (lineCode != null) lineCodes.putIfAbsent(newColor, lineCode);
		final Integer textColor = lineTextColors.get(oldColor);
		if (textColor != null) lineTextColors.putIfAbsent(newColor, textColor);
		for (final long stationId : stationIds) {
			final Map<Integer, String> numbers = stationNumbers.get(stationId);
			if (numbers == null) continue;
			final String number = numbers.get(oldColor);
			if (number != null) numbers.putIfAbsent(newColor, number);
		}
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		writeDisplayCodes(tag);
		final CompoundTag temporaryTextColors = new CompoundTag();
		lineTextColors.forEach((color, mode) -> temporaryTextColors.putInt(Integer.toString(color), mode));
		tag.put("temporary_line_text_colors", temporaryTextColors);
		final CompoundTag temporaryStations = new CompoundTag();
		stationNumbers.forEach((id, numbers) -> {
			final CompoundTag entry = new CompoundTag();
			numbers.forEach((color, number) -> entry.putString(Integer.toString(color), number));
			temporaryStations.put(Long.toString(id), entry);
		});
		tag.put("temporary_stations", temporaryStations);
		final CompoundTag routes = new CompoundTag();
		routeColors.forEach((id, color) -> routes.putInt(Long.toString(id), color));
		tag.put("route_colors", routes);
		return tag;
	}

	private void writeLineRecords(CompoundTag tag) {
		final CompoundTag records = new CompoundTag();
		linesByCode.forEach((code, record) -> {
			final CompoundTag line = new CompoundTag();
			line.putInt("text_color", record.textColor);
			final CompoundTag stations = new CompoundTag();
			record.stationNumbers.forEach((id, number) -> stations.putString(Long.toString(id), number));
			line.put("stations", stations);
			records.put(code, line);
		});
		tag.put("line_records", records);
	}

	public CompoundTag displaySnapshot() {
		return writeDisplayCodes(new CompoundTag());
	}

	/** Restore a verified snapshot into the live SavedData instance. */
	public void replaceFrom(CompoundTag tag) {
		final KrStationCodes restored = load(tag);
		lineCodes.clear();
		lineCodes.putAll(restored.lineCodes);
		linesByCode.clear();
		linesByCode.putAll(restored.linesByCode);
		lineTextColors.clear();
		lineTextColors.putAll(restored.lineTextColors);
		stationNumbers.clear();
		stationNumbers.putAll(restored.stationNumbers);
		routeColors.clear();
		routeColors.putAll(restored.routeColors);
		routeLineCodes.clear();
		routeLineCodes.putAll(restored.routeLineCodes);
		routeServiceNames.clear();
		routeServiceNames.putAll(restored.routeServiceNames);
		importMtrLineInfo = restored.importMtrLineInfo;
		settingsRevision = restored.settingsRevision;
		setDirty();
	}

	private CompoundTag writeDisplayCodes(CompoundTag tag) {
		tag.putBoolean("import_mtr_line_info", importMtrLineInfo);
		tag.putLong("settings_revision", settingsRevision);
		final CompoundTag lines = new CompoundTag();
		lineCodes.forEach((color, value) -> lines.putString(Integer.toString(color), value));
		tag.put("lines", lines);
		final CompoundTag routeCodes = new CompoundTag();
		routeLineCodes.forEach((id, code) -> routeCodes.putString(Long.toString(id), code));
		tag.put("route_line_codes", routeCodes);
		writeLineRecords(tag);
		final CompoundTag textColors = new CompoundTag();
		lineTextColors.forEach((color, mode) -> textColors.putInt(Integer.toString(color), mode));
		lineCodes.forEach((color, code) -> {
			final int mode = lineTextColor(color);
			if (mode == TEXT_COLOR_BLACK) textColors.putInt(Integer.toString(color), mode);
			else textColors.remove(Integer.toString(color));
		});
		tag.put("line_text_colors", textColors);
		final CompoundTag stations = new CompoundTag();
		stationNumbers.forEach((id, numbers) -> {
			final CompoundTag entry = new CompoundTag();
			numbers.forEach((color, value) -> entry.putString(Integer.toString(color), value));
			stations.put(Long.toString(id), entry);
		});
		lineCodes.forEach((color, code) -> {
			final LineRecord record = lineRecord(color);
			if (record == null) return;
			for (final String stationId : stations.getAllKeys())
				stations.getCompound(stationId).remove(Integer.toString(color));
			record.stationNumbers.forEach((id, number) -> {
				final String stationId = Long.toString(id);
				final CompoundTag entry = stations.getCompound(stationId);
				entry.putString(Integer.toString(color), number);
				stations.put(stationId, entry);
			});
		});
		tag.put("stations", stations);
		final CompoundTag services = new CompoundTag();
		routeServiceNames.forEach((id, value) -> services.putString(Long.toString(id), value));
		tag.put("route_services", services);
		return tag;
	}

	static KrStationCodes load(CompoundTag tag) {
		final KrStationCodes data = new KrStationCodes();
		if (tag.contains("import_mtr_line_info")) data.importMtrLineInfo = tag.getBoolean("import_mtr_line_info");
		data.settingsRevision = tag.getLong("settings_revision");
		final CompoundTag lines = tag.getCompound("lines");
		for (final String color : lines.getAllKeys()) {
			try {
				data.lineCodes.put(Integer.parseInt(color), lines.getString(color));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag textColors = tag.getCompound(tag.contains("temporary_line_text_colors")
				? "temporary_line_text_colors" : "line_text_colors");
		for (final String color : textColors.getAllKeys()) {
			try {
				final int mode = textColors.getInt(color);
				if (mode == TEXT_COLOR_BLACK)
					data.lineTextColors.put(Integer.parseInt(color), mode);
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag stations = tag.getCompound(tag.contains("temporary_stations")
				? "temporary_stations" : "stations");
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
				data.stationNumbers.put(Long.parseLong(id), numbers);
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag routes = tag.getCompound("route_colors");
		final CompoundTag routeCodes = tag.getCompound("route_line_codes");
		for (final String id : routeCodes.getAllKeys()) {
			try { data.routeLineCodes.put(Long.parseLong(id), routeCodes.getString(id)); }
			catch (NumberFormatException ignored) { }
		}
		final CompoundTag records = tag.getCompound("line_records");
		for (final String code : records.getAllKeys()) {
			final CompoundTag entry = records.getCompound(code);
			final LineRecord record = new LineRecord();
			record.textColor = entry.getInt("text_color") == TEXT_COLOR_BLACK ? TEXT_COLOR_BLACK : TEXT_COLOR_WHITE;
			final CompoundTag numbers = entry.getCompound("stations");
			for (final String stationId : numbers.getAllKeys()) {
				try { record.stationNumbers.put(Long.parseLong(stationId), numbers.getString(stationId)); }
				catch (NumberFormatException ignored) { }
			}
			data.linesByCode.put(codeKey(code), record);
		}
		if (!tag.contains("line_records"))
			data.lineCodes.keySet().stream().sorted().forEach(data::promoteColor);
		for (final String id : routes.getAllKeys()) {
			try {
				data.routeColors.put(Long.parseLong(id), routes.getInt(id));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag services = tag.getCompound("route_services");
		for (final String id : services.getAllKeys()) {
			try {
				data.routeServiceNames.put(Long.parseLong(id), services.getString(id));
			} catch (NumberFormatException ignored) {
			}
		}
		return data;
	}
}
