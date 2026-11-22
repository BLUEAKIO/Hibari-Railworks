package com.kivotosrailway;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.dimension.DimensionType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.IdentityHashMap;
import java.util.Map;

/** KR-owned, per-dimension world storage. Legacy SavedData remains available for one-time import. */
public final class KrWorldDataStore {
	private static final int SCHEMA_VERSION = 1;
	private static final long MAX_FILE_BYTES = 16L * 1024 * 1024;
	private static final Map<ServerLevel, State> STATES = new IdentityHashMap<>();

	private record State(Path file, KrStationCodes codes, KrPsdDisplayData displays) {
	}

	private KrWorldDataStore() {
	}

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			if (level.getGameTime() % 20 == 0) flush(level);
		});
		ServerWorldEvents.UNLOAD.register((server, level) -> {
			flush(level);
			STATES.remove(level);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (final ServerLevel level : server.getAllLevels()) flush(level);
			STATES.clear();
		});
	}

	public static KrStationCodes codes(ServerLevel level) {
		return state(level).codes();
	}

	public static KrPsdDisplayData displays(ServerLevel level) {
		return state(level).displays();
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, KrWorldDataStore::open);
	}

	private static State open(ServerLevel level) {
		final Path root = level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize()
				.resolve(KivotosRailwayMod.MOD_ID);
		final var id = level.dimension().location();
		final Path directory = root.resolve("dimensions").resolve(id.getNamespace()).resolve(id.getPath()).normalize();
		if (!directory.startsWith(root.resolve("dimensions")))
			throw new IllegalStateException("Invalid KR dimension path: " + id);
		final Path file = directory.resolve("config.dat");
		try {
			if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
				if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > MAX_FILE_BYTES)
					throw new IOException("KR data file is unavailable or too large: " + file);
				final CompoundTag data = NbtIo.readCompressed(file.toFile());
				validate(data, file);
				return new State(file, KrStationCodes.load(data.getCompound("station_codes")),
						KrPsdDisplayData.load(data.getCompound("psd_display")));
			}
			// Read old files through vanilla's data storage, but copy into independent objects.
			final Path legacyData = DimensionType.getStorageFolder(level.dimension(),
					level.getServer().getWorldPath(LevelResource.ROOT)).resolve("data");
			final KrStationCodes loadedCodes = level.getDataStorage().get(KrStationCodes::load, KrStationCodes.DATA_NAME);
			final KrPsdDisplayData loadedDisplays = level.getDataStorage().get(KrPsdDisplayData::load, KrPsdDisplayData.DATA_NAME);
			if (loadedCodes == null && Files.exists(legacyData.resolve(KrStationCodes.DATA_NAME + ".dat"))
					|| loadedDisplays == null && Files.exists(legacyData.resolve(KrPsdDisplayData.DATA_NAME + ".dat")))
				throw new IOException("Legacy KR data exists but could not be read: " + legacyData);
			final KrStationCodes oldCodes = loadedCodes == null ? new KrStationCodes() : loadedCodes;
			final KrPsdDisplayData oldDisplays = loadedDisplays == null ? new KrPsdDisplayData() : loadedDisplays;
			final State imported = new State(file, KrStationCodes.load(oldCodes.save(new CompoundTag())),
					KrPsdDisplayData.load(oldDisplays.save(new CompoundTag())));
			write(imported);
			validate(NbtIo.readCompressed(file.toFile()), file);
			KivotosRailwayMod.LOGGER.info("KR world data initialized at {}", file);
			return imported;
		} catch (IOException error) {
			throw new IllegalStateException("Cannot open KR world data: " + file, error);
		}
	}

	private static void validate(CompoundTag data, Path file) throws IOException {
		if (data.getInt("schema_version") != SCHEMA_VERSION
				|| !data.contains("station_codes", Tag.TAG_COMPOUND)
				|| !data.contains("psd_display", Tag.TAG_COMPOUND))
			throw new IOException("Invalid or unsupported KR data format: " + file);
		final CompoundTag codes = data.getCompound("station_codes");
		final CompoundTag displays = data.getCompound("psd_display");
		if (!codes.contains("lines", Tag.TAG_COMPOUND) || !codes.contains("stations", Tag.TAG_COMPOUND)
				|| !displays.contains("entries", Tag.TAG_LIST) || !displays.contains("groups", Tag.TAG_LIST)
				|| KrPsdDisplayData.readSnapshot(displays).size() != displays.getList("entries", Tag.TAG_COMPOUND).size()
				|| KrPsdDisplayData.readGroupSnapshot(displays).size() != displays.getList("groups", Tag.TAG_COMPOUND).size())
			throw new IOException("Malformed KR configuration: " + file);
	}

	/** Persist only after a full temporary file has been written; failed writes remain dirty. */
	public static void flush(ServerLevel level) {
		final State state = STATES.get(level);
		if (state == null || !state.codes().isDirty() && !state.displays().isDirty()) return;
		try {
			write(state);
			state.codes().setDirty(false);
			state.displays().setDirty(false);
		} catch (IOException error) {
			KivotosRailwayMod.LOGGER.error("Failed to save KR world data at {}", state.file(), error);
		}
	}

	private static void write(State state) throws IOException {
		final Path directory = state.file().getParent();
		Files.createDirectories(directory);
		for (Path part = directory; part != null; part = part.getParent()) {
			if (Files.isSymbolicLink(part)) throw new IOException("KR data directory is a symlink: " + part);
		}
		if (Files.isSymbolicLink(state.file())) throw new IOException("KR data file is a symlink");
		final CompoundTag data = new CompoundTag();
		data.putInt("schema_version", SCHEMA_VERSION);
		data.put("station_codes", state.codes().save(new CompoundTag()));
		data.put("psd_display", state.displays().save(new CompoundTag()));
		final Path temporary = Files.createTempFile(directory, "config-", ".tmp");
		try {
			NbtIo.writeCompressed(data, temporary.toFile());
			try {
				Files.move(temporary, state.file(), StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
				Files.move(temporary, state.file(), StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
	}
}
