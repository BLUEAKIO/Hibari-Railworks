package com.kivotosrailway;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.dimension.DimensionType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.channels.FileChannel;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/** KR-owned, per-dimension world storage. Legacy SavedData remains available for one-time import. */
public final class KrWorldDataStore {
	private static final int SCHEMA_VERSION = 1;
	private static final int RESTORE_VERSION = 1;
	private static final long MAX_FILE_BYTES = 16L * 1024 * 1024;
	private static final Map<ServerLevel, State> STATES = new IdentityHashMap<>();

	private static final class State {
		private final Path file;
		private KrStationCodes codes;
		private KrPsdDisplayData displays;

		private State(Path file, KrStationCodes codes, KrPsdDisplayData displays) {
			this.file = file;
			this.codes = codes;
			this.displays = displays;
		}
	}

	public record RestoreEntry(ServerLevel level, CompoundTag codes, CompoundTag displays) { }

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
		return state(level).codes;
	}

	public static KrPsdDisplayData displays(ServerLevel level) {
		return state(level).displays;
	}

	/** Publish a new configuration only after its complete file has been replaced. */
	public static <T> T update(ServerLevel level, BiFunction<KrStationCodes, KrPsdDisplayData, T> edit)
			throws IOException {
		final State current = state(level);
		if (Files.exists(root(level.getServer()).resolve("restore.pending"), LinkOption.NOFOLLOW_LINKS))
			throw new IOException("KR restore recovery is pending; restart the server before editing");
		flushOrThrow(level); // Older packet paths may have pending changes.
		final KrStationCodes nextCodes = KrStationCodes.load(current.codes.save(new CompoundTag()));
		final KrPsdDisplayData nextDisplays = KrPsdDisplayData.load(current.displays.save(new CompoundTag()));
		final T result = edit.apply(nextCodes, nextDisplays);
		write(new State(current.file, nextCodes, nextDisplays));
		current.codes = nextCodes;
		current.displays = nextDisplays;
		nextCodes.setDirty(false);
		nextDisplays.setDirty(false);
		return result;
	}

	private static State state(ServerLevel level) {
		return STATES.computeIfAbsent(level, KrWorldDataStore::open);
	}

	private static State open(ServerLevel level) {
		final Path file = fileFor(level.getServer(), level.dimension().location());
		try {
			recoverPending(level.getServer());
			if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
				final CompoundTag data = readConfig(file);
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

	private static Path root(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize()
				.resolve(KivotosRailwayMod.MOD_ID);
	}

	private static Path fileFor(MinecraftServer server, ResourceLocation id) {
		return fileFor(root(server), id);
	}

	static Path fileFor(Path root, ResourceLocation id) {
		final Path dimensions = root.resolve("dimensions");
		final Path directory = dimensions.resolve(id.getNamespace()).resolve(id.getPath()).normalize();
		if (!directory.startsWith(dimensions))
			throw new IllegalStateException("Invalid KR dimension path: " + id);
		return directory.resolve("config.dat");
	}

	static CompoundTag readConfig(Path file) throws IOException {
		if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > MAX_FILE_BYTES)
			throw new IOException("KR data file is unavailable or too large: " + file);
		final CompoundTag data = NbtIo.readCompressed(file.toFile());
		validate(data, file);
		return data;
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
		try {
			flushOrThrow(level);
		} catch (IOException error) {
			KivotosRailwayMod.LOGGER.error("Failed to save KR world data in {}", level.dimension().location(), error);
		}
	}

	public static void flushOrThrow(ServerLevel level) throws IOException {
		final State state = STATES.get(level);
		if (state == null || !state.codes.isDirty() && !state.displays.isDirty()) return;
		if (Files.exists(root(level.getServer()).resolve("restore.pending"), LinkOption.NOFOLLOW_LINKS))
			throw new IOException("KR restore recovery is pending; restart the server before editing");
		write(state);
		state.codes.setDirty(false);
		state.displays.setDirty(false);
	}

	public static void flushAllOrThrow(MinecraftServer server) throws IOException {
		for (final ServerLevel level : server.getAllLevels()) {
			state(level);
			flushOrThrow(level);
		}
	}

	/** Recover every dimension together if a previous restore was interrupted. */
	private static void recoverPending(MinecraftServer server) throws IOException {
		recoverPending(root(server));
	}

	static void recoverPending(Path root) throws IOException {
		final Path journal = root.resolve("restore.pending");
		if (!Files.exists(journal, LinkOption.NOFOLLOW_LINKS)) return;
		if (!Files.isRegularFile(journal, LinkOption.NOFOLLOW_LINKS) || Files.size(journal) > 64L * 1024 * 1024)
			throw new IOException("Invalid KR restore journal: " + journal);
		final CompoundTag record = NbtIo.readCompressed(journal.toFile());
		if (record.getInt("version") != RESTORE_VERSION || !record.contains("dimensions", Tag.TAG_LIST))
			throw new IOException("Unsupported KR restore journal: " + journal);
		final ListTag dimensions = record.getList("dimensions", Tag.TAG_COMPOUND);
		if (dimensions.isEmpty()) throw new IOException("Empty KR restore journal: " + journal);
		final List<Map.Entry<Path, CompoundTag>> originals = new ArrayList<>();
		final Set<ResourceLocation> seen = new HashSet<>();
		for (int i = 0; i < dimensions.size(); i++) {
			final CompoundTag entry = dimensions.getCompound(i);
			final ResourceLocation id;
			try {
				id = new ResourceLocation(entry.getString("id"));
			} catch (RuntimeException error) {
				throw new IOException("Invalid dimension in KR restore journal", error);
			}
			if (!seen.add(id) || !entry.contains("config", Tag.TAG_COMPOUND))
				throw new IOException("Malformed KR restore journal: " + journal);
			final Path file = fileFor(root, id);
			final CompoundTag config = entry.getCompound("config");
			validate(config, file);
			originals.add(Map.entry(file, config));
		}
		for (final var original : originals) writeTag(original.getKey(), original.getValue());
		Files.delete(journal);
		KivotosRailwayMod.LOGGER.warn("Recovered interrupted KR configuration restore from {}", journal);
	}

	/** A restore is visible to players only after all dimension files are replaced. */
	public static void restore(MinecraftServer server, List<RestoreEntry> entries) throws IOException {
		flushAllOrThrow(server);
		final Set<ResourceLocation> seen = new HashSet<>();
		final List<State> current = new ArrayList<>();
		final List<State> replacement = new ArrayList<>();
		final ListTag journalEntries = new ListTag();
		for (final RestoreEntry entry : entries) {
			if (entry.level() == null || entry.level().getServer() != server
					|| !seen.add(entry.level().dimension().location()))
				throw new IOException("Invalid KR restore dimension");
			final State old = state(entry.level());
			final CompoundTag config = new CompoundTag();
			config.putInt("schema_version", SCHEMA_VERSION);
			config.put("station_codes", entry.codes().copy());
			config.put("psd_display", entry.displays().copy());
			validate(config, old.file);
			current.add(old);
			replacement.add(new State(old.file, KrStationCodes.load(entry.codes()),
					KrPsdDisplayData.load(entry.displays())));
			final CompoundTag journalEntry = new CompoundTag();
			journalEntry.putString("id", entry.level().dimension().location().toString());
			journalEntry.put("config", configTag(old.codes, old.displays));
			journalEntries.add(journalEntry);
		}
		int worldCount = 0;
		for (final ServerLevel ignored : server.getAllLevels()) worldCount++;
		if (current.size() != worldCount) throw new IOException("KR restore dimension set is incomplete");
		final Path journal = root(server).resolve("restore.pending");
		if (Files.exists(journal, LinkOption.NOFOLLOW_LINKS))
			throw new IOException("KR restore recovery is pending; restart the server before restoring again");
		final CompoundTag record = new CompoundTag();
		record.putInt("version", RESTORE_VERSION);
		record.put("dimensions", journalEntries);
		writeTag(journal, record);
		try {
			for (final State next : replacement) write(next);
			Files.delete(journal);
			for (int i = 0; i < current.size(); i++) {
				current.get(i).codes = replacement.get(i).codes;
				current.get(i).displays = replacement.get(i).displays;
				current.get(i).codes.setDirty(false);
				current.get(i).displays.setDirty(false);
			}
		} catch (IOException error) {
			try { recoverPending(server); }
			catch (IOException rollbackError) { error.addSuppressed(rollbackError); }
			throw error;
		}
	}

	private static void write(State state) throws IOException {
		final CompoundTag data = configTag(state.codes, state.displays);
		writeTag(state.file, data);
	}

	private static CompoundTag configTag(KrStationCodes codes, KrPsdDisplayData displays) {
		final CompoundTag data = new CompoundTag();
		data.putInt("schema_version", SCHEMA_VERSION);
		data.put("station_codes", codes.save(new CompoundTag()));
		data.put("psd_display", displays.save(new CompoundTag()));
		return data;
	}

	static void writeTag(Path file, CompoundTag data) throws IOException {
		final Path directory = file.getParent();
		Files.createDirectories(directory);
		for (Path part = directory; part != null; part = part.getParent()) {
			if (Files.isSymbolicLink(part)) throw new IOException("KR data directory is a symlink: " + part);
		}
		if (Files.isSymbolicLink(file)) throw new IOException("KR data file is a symlink");
		final Path temporary = Files.createTempFile(directory, "config-", ".tmp");
		try {
			NbtIo.writeCompressed(data, temporary.toFile());
			final long limit = file.getFileName().toString().equals("restore.pending")
					? 64L * 1024 * 1024 : MAX_FILE_BYTES;
			if (Files.size(temporary) > limit)
				throw new IOException("KR data exceeds file size limit: " + file);
			try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
				channel.force(true);
			}
			try {
				Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
				final Path backup = Files.createTempFile(directory, "config-old-", ".tmp");
				try {
					if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
					try {
						Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
					} catch (IOException error) {
						if (Files.size(backup) > 0) Files.copy(backup, file, StandardCopyOption.REPLACE_EXISTING);
						throw error;
					}
				} finally {
					Files.deleteIfExists(backup);
				}
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
	}
}
