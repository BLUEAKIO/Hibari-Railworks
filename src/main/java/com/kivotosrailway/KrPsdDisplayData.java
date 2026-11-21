package com.kivotosrailway;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Per-dimension, per-style display selection, separate from YMTR route data. */
public final class KrPsdDisplayData extends SavedData {
	private static final String DATA_NAME = "kivotosrailway_psd_display";
	/** Packet/data safety bound, unrelated to the capacity of any door sign layout. */
	public static final int MAX_ROUTE_IDS = 4096;
	public static final int MAX_LABEL_LENGTH = 64;
	public static final int MAX_MARKER_LENGTH = 16;
	private final Map<Scope, Config> entries = new HashMap<>();
	private final Map<GroupScope, Config> groups = new HashMap<>();

	public record Scope(KrPsdDisplayStyle style, long stationId, long platformId, Direction facing) {
		public Scope {
			if (style == null) throw new IllegalArgumentException("Style is required");
			if (!facing.getAxis().isHorizontal()) throw new IllegalArgumentException("Facing must be horizontal");
		}
	}

	/** Exact physical span; a moved or broken row no longer matches this override. */
	public record GroupScope(Scope platform, KrPsdDoorGroup.Range range) {
	}

	/** Per-service presentation belongs to KR world data; YMTR routes remain untouched. */
	public record ServiceMeta(String typeZh, String typeEn, String marker,
			String lineGroupZh, String lineGroupEn, String branchZh, String branchEn,
			boolean enabled, boolean showStops, boolean showDestination,
			String typeId, String lineGroupId, String branchId) {
		public static final ServiceMeta DEFAULT = new ServiceMeta("", "", "", "", "", "", "", true, true, true);

		public ServiceMeta(String typeZh, String typeEn, String marker,
				String lineGroupZh, String lineGroupEn, String branchZh, String branchEn,
				boolean enabled, boolean showStops, boolean showDestination) {
			this(typeZh, typeEn, marker, lineGroupZh, lineGroupEn, branchZh, branchEn,
					enabled, showStops, showDestination, "", "", "");
		}

		public boolean valid() {
			return within(typeZh, MAX_LABEL_LENGTH) && within(typeEn, MAX_LABEL_LENGTH)
					&& within(marker, MAX_MARKER_LENGTH) && within(lineGroupZh, MAX_LABEL_LENGTH)
					&& within(lineGroupEn, MAX_LABEL_LENGTH) && within(branchZh, MAX_LABEL_LENGTH)
					&& within(branchEn, MAX_LABEL_LENGTH) && idValid(typeId)
					&& idValid(lineGroupId) && idValid(branchId);
		}

		private static boolean idValid(String value) {
			return value != null && value.length() <= MAX_LABEL_LENGTH
					&& (value.isEmpty() || value.matches("[A-Za-z0-9_.:-]+"));
		}

		private static boolean within(String value, int max) {
			return value != null && value.length() <= max;
		}
	}

	public record Config(boolean manual, List<Long> routeIds, long revision, Map<Long, ServiceMeta> metadata) {
		public Config {
			routeIds = List.copyOf(routeIds);
			metadata = Map.copyOf(metadata);
		}

		public Config(boolean manual, List<Long> routeIds, long revision) {
			this(manual, routeIds, revision, Map.of());
		}

		public ServiceMeta meta(long routeId) {
			return metadata.getOrDefault(routeId, ServiceMeta.DEFAULT);
		}
	}
	public static final Config AUTO = new Config(false, List.of(), 0);
	public static final Config WAITING = new Config(true, List.of(), 0);

	public static KrPsdDisplayData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(KrPsdDisplayData::load, KrPsdDisplayData::new, DATA_NAME);
	}

	public Config get(Scope scope) {
		return entries.getOrDefault(scope, AUTO);
	}

	public Config set(Scope scope, boolean manual, List<Long> routeIds) {
		return set(scope, manual, routeIds, Map.of());
	}

	public Config set(Scope scope, boolean manual, List<Long> routeIds, Map<Long, ServiceMeta> metadata) {
		final Config next = new Config(manual, manual ? routeIds : List.of(), get(scope).revision() + 1,
				manual ? metadata : Map.of());
		entries.put(scope, next);
		setDirty();
		return next;
	}

	public Map<Scope, Config> entries() {
		return Map.copyOf(entries);
	}

	public Config getGroup(GroupScope scope) {
		return groups.getOrDefault(scope, AUTO);
	}

	public Config getEffective(Scope scope, KrPsdDoorGroup.Range range) {
		final Config override = range == null ? AUTO : getGroup(new GroupScope(scope, range));
		return override.manual() ? override : get(scope);
	}

	public Config setGroup(GroupScope scope, boolean manual, List<Long> routeIds,
			Map<Long, ServiceMeta> metadata) {
		final Config next = new Config(manual, manual ? routeIds : List.of(), getGroup(scope).revision() + 1,
				manual ? metadata : Map.of());
		groups.put(scope, next);
		setDirty();
		return next;
	}

	public Map<GroupScope, Config> groupEntries() {
		return Map.copyOf(groups);
	}

	public static int activeGroupCount(Scope scope, Map<GroupScope, Config> groups) {
		return (int) groups.entrySet().stream()
				.filter(entry -> entry.getKey().platform().equals(scope) && entry.getValue().manual()).count();
	}

	/** Compare the complete group snapshot before an atomic bulk reset. */
	public static long groupToken(Scope scope, Map<GroupScope, Config> groups) {
		return groups.entrySet().stream().filter(entry -> entry.getKey().platform().equals(scope))
				.mapToLong(entry -> Long.rotateLeft(entry.getKey().range().first().asLong(), 13)
						^ Long.rotateLeft(entry.getKey().range().last().asLong(), 29)
						^ entry.getValue().revision() * 0x9E3779B97F4A7C15L)
				.reduce(0xC3A5C85C97CB3127L, (a, b) -> a + b);
	}

	/** Shared IDs are explicit definitions; one ID cannot silently render with conflicting labels. */
	public static boolean definitionsConsistent(List<Long> routeIds, Map<Long, ServiceMeta> metadata) {
		final Map<String, List<String>> types = new HashMap<>();
		final Map<String, List<String>> lines = new HashMap<>();
		final Map<String, List<String>> branches = new HashMap<>();
		for (final long routeId : routeIds) {
			final ServiceMeta meta = metadata.getOrDefault(routeId, ServiceMeta.DEFAULT);
			if (!sameDefinition(types, meta.typeId(), List.of(meta.typeZh(), meta.typeEn(), meta.marker()))
					|| !sameDefinition(lines, meta.lineGroupId(), List.of(meta.lineGroupZh(), meta.lineGroupEn()))
					|| !sameDefinition(branches, meta.branchId(), List.of(meta.branchZh(), meta.branchEn()))) return false;
		}
		return true;
	}

	private static boolean sameDefinition(Map<String, List<String>> definitions, String id, List<String> labels) {
		return id.isEmpty() || definitions.computeIfAbsent(id, unused -> labels).equals(labels);
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		final ListTag list = new ListTag();
		entries.forEach((scope, config) -> {
			list.add(writeEntry(scope, config));
		});
		tag.put("entries", list);
		final ListTag groupList = new ListTag();
		groups.forEach((scope, config) -> {
			final CompoundTag entry = writeEntry(scope.platform(), config);
			entry.putLong("first", scope.range().first().asLong());
			entry.putLong("last", scope.range().last().asLong());
			groupList.add(entry);
		});
		tag.put("groups", groupList);
		return tag;
	}

	private static CompoundTag writeEntry(Scope scope, Config config) {
			final CompoundTag entry = new CompoundTag();
			entry.putString("style", scope.style().id());
			entry.putLong("station", scope.stationId());
			entry.putLong("platform", scope.platformId());
			entry.putString("facing", scope.facing().getName());
			entry.putBoolean("manual", config.manual());
			entry.putLongArray("routes", config.routeIds());
			final ListTag metaList = new ListTag();
			config.metadata().forEach((routeId, meta) -> {
				final CompoundTag value = new CompoundTag();
				value.putLong("route", routeId);
				value.putString("typeZh", meta.typeZh());
				value.putString("typeEn", meta.typeEn());
				value.putString("marker", meta.marker());
				value.putString("lineZh", meta.lineGroupZh());
				value.putString("lineEn", meta.lineGroupEn());
				value.putString("branchZh", meta.branchZh());
				value.putString("branchEn", meta.branchEn());
				value.putBoolean("enabled", meta.enabled());
				value.putBoolean("stops", meta.showStops());
				value.putBoolean("destination", meta.showDestination());
				value.putString("typeId", meta.typeId());
				value.putString("lineId", meta.lineGroupId());
				value.putString("branchId", meta.branchId());
				metaList.add(value);
			});
			entry.put("metadata", metaList);
			entry.putLong("revision", config.revision());
			return entry;
	}

	public CompoundTag snapshot() {
		return save(new CompoundTag());
	}

	/** Restore a verified snapshot into the live SavedData instance. */
	public void replaceFrom(CompoundTag tag) {
		final KrPsdDisplayData restored = load(tag);
		entries.clear();
		entries.putAll(restored.entries);
		groups.clear();
		groups.putAll(restored.groups);
		setDirty();
	}

	public static Map<Scope, Config> readSnapshot(CompoundTag tag) {
		return tag == null ? Map.of() : load(tag).entries();
	}

	public static Map<GroupScope, Config> readGroupSnapshot(CompoundTag tag) {
		return tag == null ? Map.of() : load(tag).groupEntries();
	}

	private static KrPsdDisplayData load(CompoundTag tag) {
		final KrPsdDisplayData data = new KrPsdDisplayData();
		final ListTag list = tag.getList("entries", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			final CompoundTag entry = list.getCompound(i);
			final Map.Entry<Scope, Config> parsed = readEntry(entry);
			if (parsed != null) data.entries.put(parsed.getKey(), parsed.getValue());
		}
		final ListTag groupList = tag.getList("groups", Tag.TAG_COMPOUND);
		for (int i = 0; i < groupList.size(); i++) {
			final CompoundTag entry = groupList.getCompound(i);
			final Map.Entry<Scope, Config> parsed = readEntry(entry);
			if (parsed == null || !entry.contains("first", Tag.TAG_LONG) || !entry.contains("last", Tag.TAG_LONG)) continue;
			final BlockPos first = BlockPos.of(entry.getLong("first"));
			final BlockPos last = BlockPos.of(entry.getLong("last"));
			if (first.getY() != last.getY() || Math.abs(first.getX() - last.getX())
					+ Math.abs(first.getZ() - last.getZ()) >= 256) continue;
			data.groups.put(new GroupScope(parsed.getKey(), new KrPsdDoorGroup.Range(first, last)), parsed.getValue());
		}
		return data;
	}

	private static Map.Entry<Scope, Config> readEntry(CompoundTag entry) {
			final Direction facing = Direction.byName(entry.getString("facing"));
			if (facing == null || !facing.getAxis().isHorizontal()) return null;
			final long[] ids = entry.getLongArray("routes");
			if (ids.length > MAX_ROUTE_IDS) return null;
			if (!entry.contains("style", Tag.TAG_STRING)) return null;
			final KrPsdDisplayStyle style = KrPsdDisplayStyle.byId(entry.getString("style"));
			if (style == null) return null;
			final Scope scope = new Scope(style, entry.getLong("station"), entry.getLong("platform"), facing);
			final Map<Long, ServiceMeta> metadata = new HashMap<>();
			final ListTag metaList = entry.getList("metadata", Tag.TAG_COMPOUND);
			for (int j = 0; j < Math.min(metaList.size(), MAX_ROUTE_IDS); j++) {
				final CompoundTag value = metaList.getCompound(j);
				final long routeId = value.getLong("route");
				final ServiceMeta meta = new ServiceMeta(value.getString("typeZh"), value.getString("typeEn"),
						value.getString("marker"), value.getString("lineZh"), value.getString("lineEn"),
						value.getString("branchZh"), value.getString("branchEn"),
						!value.contains("enabled") || value.getBoolean("enabled"),
						!value.contains("stops") || value.getBoolean("stops"),
						!value.contains("destination") || value.getBoolean("destination"),
						value.getString("typeId"), value.getString("lineId"), value.getString("branchId"));
				if (java.util.Arrays.stream(ids).anyMatch(id -> id == routeId) && meta.valid()) metadata.put(routeId, meta);
			}
			final Config config = new Config(entry.getBoolean("manual"),
					java.util.Arrays.stream(ids).boxed().toList(), Math.max(0, entry.getLong("revision")), metadata);
			return Map.entry(scope, config);
	}
}
