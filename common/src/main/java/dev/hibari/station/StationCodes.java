package dev.hibari.station;

import dev.hibari.common.HibariSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Per-dimension, Hibari-owned codes and line metadata; YMTR's serialized objects stay untouched. */
public final class StationCodes extends SavedData {
	private static final String DATA_NAME = "hibarirail_station_codes";
	private final Map<Integer, String> lineCodes = new HashMap<>();
	private final Map<Long, Map<Integer, String>> stationNumbers = new HashMap<>();
	private final Map<Long, Integer> routeColors = new HashMap<>();
	private final Map<Long, LinePowerSupply> powerSupplies = new HashMap<>();
	private final Map<BranchTopology.Key, Long> branches = new HashMap<>();
	private final Set<Long> expressRoutes = new HashSet<>();
	private long powerSupplyRevision;

	public long powerSupplyRevision() { return powerSupplyRevision; }

	public static StationCodes get(ServerLevel level) {
		return HibariSavedData.get(level, StationCodes::load, StationCodes::new, DATA_NAME);
	}

	public String lineCode(int color) {
		return lineCodes.getOrDefault(color, "");
	}

	public String stationNumber(long stationId, int color) {
		return stationNumbers.getOrDefault(stationId, Map.of()).getOrDefault(color, "");
	}

	/** Route IDs, not colors: unrelated same-color lines may use different power supplies. */
	public LinePowerSupply powerSupply(long routeId) {
		return powerSupplies.getOrDefault(routeId, LinePowerSupply.DEFAULT);
	}

	public void setPowerSupply(long routeId, LinePowerSupply supply) {
		java.util.Objects.requireNonNull(supply);
		if (powerSupply(routeId) == supply) return;
		if (supply == LinePowerSupply.DEFAULT) powerSupplies.remove(routeId);
		else powerSupplies.put(routeId, supply);
		powerSupplyRevision++;
		setDirty();
	}

	public boolean isExpress(long routeId) { return expressRoutes.contains(routeId); }

	public void setExpress(long routeId, boolean express) {
		if (express ? expressRoutes.add(routeId) : expressRoutes.remove(routeId)) setDirty();
	}

	public void setBranch(BranchTopology.Key key, Long main) {
		if (!key.valid() || main != null && !key.contains(main)) throw new IllegalArgumentException("Invalid fork");
		Long old = main == null ? branches.remove(key) : branches.put(key, main);
		if (!java.util.Objects.equals(old, main)) setDirty();
	}

	public static Map<BranchTopology.Key, Long> readBranches(CompoundTag tag) {
		Map<BranchTopology.Key, Long> result = new HashMap<>();
		ListTag list = tag.getList("branch_preferences", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag item = list.getCompound(i);
			long[] ids = item.getLongArray("stations");
			if (ids.length != 4 || !item.contains("color", Tag.TAG_INT) || !item.contains("main", Tag.TAG_LONG)) continue;
			var key = new BranchTopology.Key(item.getInt("color"), ids[0], ids[1], ids[2], ids[3]);
			long main = item.getLong("main");
			if (key.valid() && key.contains(main)) result.put(key, main);
		}
		return result;
	}

	public void rememberRouteColorIfAbsent(long routeId, int color) {
		if (routeColors.putIfAbsent(routeId, color) == null) setDirty();
	}

	public Integer previousRouteColor(long routeId) {
		return routeColors.get(routeId);
	}

	public void rememberRouteColor(long routeId, int color) {
		if (!Integer.valueOf(color).equals(routeColors.put(routeId, color))) setDirty();
	}

	public void setLineCode(int color, String value) {
		if (value.isEmpty()) lineCodes.remove(color);
		else lineCodes.put(color, value);
		setDirty();
	}

	public void setStationNumber(long stationId, int color, String value) {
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

	public void moveColor(int oldColor, int newColor) {
		if (oldColor == newColor) return;
		final String lineCode = lineCodes.remove(oldColor);
		if (lineCode != null) lineCodes.putIfAbsent(newColor, lineCode);
		for (final Map<Integer, String> numbers : stationNumbers.values()) {
			final String number = numbers.remove(oldColor);
			if (number != null) numbers.putIfAbsent(newColor, number);
		}
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		writeDisplayCodes(tag);
		final CompoundTag routes = new CompoundTag();
		routeColors.forEach((id, color) -> routes.putInt(Long.toString(id), color));
		tag.put("route_colors", routes);
		return tag;
	}

	public CompoundTag displaySnapshot() {
		return writeDisplayCodes(new CompoundTag());
	}

	private CompoundTag writeDisplayCodes(CompoundTag tag) {
		final CompoundTag lines = new CompoundTag();
		lineCodes.forEach((color, value) -> lines.putString(Integer.toString(color), value));
		tag.put("lines", lines);
		final CompoundTag stations = new CompoundTag();
		stationNumbers.forEach((id, numbers) -> {
			final CompoundTag entry = new CompoundTag();
			numbers.forEach((color, value) -> entry.putString(Integer.toString(color), value));
			stations.put(Long.toString(id), entry);
		});
		tag.put("stations", stations);
		final CompoundTag supplies = new CompoundTag();
		powerSupplies.forEach((id, supply) -> supplies.putString(Long.toString(id), supply.id()));
		tag.put("power_supplies", supplies);
		tag.putLongArray("express_routes", expressRoutes.stream().mapToLong(Long::longValue).toArray());
		ListTag preferences = new ListTag();
		branches.forEach((key, main) -> {
			CompoundTag item = new CompoundTag();
			item.putInt("color", key.color());
			item.putLongArray("stations", new long[] {key.junction(), key.sharedNeighbor(), key.low(), key.high()});
			item.putLong("main", main);
			preferences.add(item);
		});
		tag.put("branch_preferences", preferences);
		return tag;
	}

	public static StationCodes load(CompoundTag tag) {
		final StationCodes data = new StationCodes();
		data.branches.putAll(readBranches(tag));
		for (long id : tag.getLongArray("express_routes")) data.expressRoutes.add(id);
		final CompoundTag lines = tag.getCompound("lines");
		for (final String color : lines.getAllKeys()) {
			try {
				data.lineCodes.put(Integer.parseInt(color), lines.getString(color));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag stations = tag.getCompound("stations");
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
		for (final String id : routes.getAllKeys()) {
			try {
				data.routeColors.put(Long.parseLong(id), routes.getInt(id));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag supplies = tag.getCompound("power_supplies");
		for (final String id : supplies.getAllKeys()) {
			try {
				LinePowerSupply.byId(supplies.getString(id)).ifPresent(supply -> {
					if (supply != LinePowerSupply.DEFAULT) data.powerSupplies.put(Long.parseLong(id), supply);
				});
			} catch (NumberFormatException ignored) {
			}
		}
		return data;
	}
}
