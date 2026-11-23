package com.kivotosrailway;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import mtr.data.RailwayData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Same-world KR configuration snapshots; no YMTR route or station data is changed. */
public final class KrConfigBackup {
	private static final int FORMAT_VERSION = 1;
	private static final int MAX_BYTES = 16 * 1024 * 1024;
	private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
			.withZone(ZoneOffset.UTC);
	private static final String FILE_PATTERN = "kr-[A-Za-z0-9_-]+\\.json";

	private KrConfigBackup() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
				literal("krbackup").requires(source -> source.hasPermission(2)
						|| source.getPlayer() != null && !RailwayData.hasNoPermission(source.getPlayer()))
						.then(literal("create").executes(context -> create(context.getSource())))
						.then(literal("list").executes(context -> list(context.getSource())))
						.then(literal("preview").then(argument("file", StringArgumentType.word())
								.executes(context -> preview(context.getSource(), StringArgumentType.getString(context, "file")))))
						.then(literal("restore").then(argument("file", StringArgumentType.word())
								.then(argument("previewCode", StringArgumentType.word()).executes(context -> restore(
										context.getSource(), StringArgumentType.getString(context, "file"),
										StringArgumentType.getString(context, "previewCode"))))))));
	}

	private static int create(CommandSourceStack source) {
		try {
			final String name = writeBackup(source.getServer(), "kr");
			source.sendSuccess(() -> Component.translatable("command.hibarirail.backup_created", name), false);
			return 1;
		} catch (Exception error) {
			return fail(source, error);
		}
	}

	private static int list(CommandSourceStack source) {
		try {
			final Path directory = directory(source.getServer());
			final Path legacy = legacyDirectory(source.getServer());
			if (!Files.isDirectory(directory) && !Files.isDirectory(legacy)) {
				source.sendSuccess(() -> Component.translatable("command.hibarirail.backup_empty"), false);
				return 1;
			}
			final Set<String> found = new HashSet<>();
			for (final Path candidate : List.of(directory, legacy)) {
				if (!Files.isDirectory(candidate, LinkOption.NOFOLLOW_LINKS)) continue;
				try (var files = Files.list(candidate)) {
					files.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
							&& path.getFileName().toString().matches(FILE_PATTERN))
							.map(path -> path.getFileName().toString()).forEach(found::add);
				}
			}
			final List<String> names = found.stream().sorted().toList();
			if (names.isEmpty()) source.sendSuccess(() -> Component.translatable("command.hibarirail.backup_empty"), false);
			else names.stream().skip(Math.max(0, names.size() - 20)).forEach(name -> source.sendSuccess(
					() -> Component.literal(name), false));
			return names.size();
		} catch (Exception error) {
			return fail(source, error);
		}
	}

	private static int preview(CommandSourceStack source, String name) {
		try {
			final Backup backup = readBackup(source.getServer(), name);
			source.sendSuccess(() -> Component.translatable("command.hibarirail.backup_preview",
					name, backup.dimensions.size(), backup.stationCount, backup.displayCount,
					backup.missingCount, backup.previewCode), false);
			return 1;
		} catch (Exception error) {
			return fail(source, error);
		}
	}

	private static int restore(CommandSourceStack source, String name, String previewCode) {
		try {
			final MinecraftServer server = source.getServer();
			final Backup backup = readBackup(server, name);
			if (!backup.previewCode.equalsIgnoreCase(previewCode)) {
				source.sendFailure(Component.translatable("command.hibarirail.backup_changed"));
				return 0;
			}
			final String safety = writeBackup(server, "kr-before-restore");
			final List<KrWorldDataStore.RestoreEntry> replacements = new ArrayList<>();
			for (final DimensionData data : backup.dimensions) {
				final ServerLevel level = level(server, data.id);
				replacements.add(new KrWorldDataStore.RestoreEntry(level, data.codes, data.display));
			}
			KrWorldDataStore.restore(server, replacements);
			for (final DimensionData data : backup.dimensions) {
				final ServerLevel level = level(server, data.id);
				for (final var player : level.players()) {
					KrPsdDisplayNetworking.sendSnapshot(player);
				}
			}
			for (final var player : server.getPlayerList().getPlayers())
				KrStationCodeNetworking.sendSnapshot(player);
			source.sendSuccess(() -> Component.translatable("command.hibarirail.backup_restored", name, safety), true);
			return 1;
		} catch (Exception error) {
			return fail(source, error);
		}
	}

	private static String writeBackup(MinecraftServer server, String prefix) throws IOException {
		KrWorldDataStore.flushAllOrThrow(server);
		final JsonObject root = new JsonObject();
		root.addProperty("formatVersion", FORMAT_VERSION);
		root.addProperty("worldId", worldId(server));
		root.addProperty("createdAt", Instant.now().toString());
		final JsonArray dimensions = new JsonArray();
		for (final ServerLevel level : server.getAllLevels()) {
			final JsonObject entry = new JsonObject();
			entry.addProperty("id", level.dimension().location().toString());
			entry.addProperty("stationCodesSnbt", KrStationCodes.get(level).save(new CompoundTag()).toString());
			entry.addProperty("psdDisplaySnbt", KrPsdDisplayData.get(level).snapshot().toString());
			dimensions.add(entry);
		}
		root.add("dimensions", dimensions);
		final byte[] content = JSON.toJson(root).getBytes(StandardCharsets.UTF_8);
		if (content.length > MAX_BYTES) throw new IOException("KR configuration exceeds backup size limit");
		final Path directory = directory(server);
		Files.createDirectories(directory);
		if (Files.isSymbolicLink(directory)) throw new IOException("Backup directory is a symlink");
		final String name = prefix + "-" + DATE.format(Instant.now()) + "-"
				+ UUID.randomUUID().toString().substring(0, 8) + ".json";
		final Path temporary = Files.createTempFile(directory, "kr-write-", ".tmp");
		try {
			Files.write(temporary, content);
			try {
				Files.move(temporary, directory.resolve(name), StandardCopyOption.ATOMIC_MOVE);
			} catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
				Files.move(temporary, directory.resolve(name));
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
		return name;
	}

	private static Backup readBackup(MinecraftServer server, String name) throws Exception {
		if (!name.matches(FILE_PATTERN)) throw new IOException("Invalid backup filename");
		final Path current = directory(server);
		final Path legacy = legacyDirectory(server);
		final Path directory = Files.isRegularFile(current.resolve(name), LinkOption.NOFOLLOW_LINKS)
				? current : legacy;
		final Path file = directory.resolve(name).normalize();
		if (!file.getParent().equals(directory) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
				|| Files.size(file) > MAX_BYTES) throw new IOException("Backup file unavailable or too large");
		final byte[] bytes = Files.readAllBytes(file);
		final JsonObject root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
		if (root.get("formatVersion").getAsInt() != FORMAT_VERSION) throw new IOException("Unsupported backup format");
		if (!root.get("worldId").getAsString().equals(worldId(server)))
			throw new IOException("Backup belongs to a different world");
		final List<DimensionData> dimensions = new ArrayList<>();
		final Set<ResourceLocation> found = new HashSet<>();
		int stations = 0, displays = 0, missing = 0;
		for (final var item : root.getAsJsonArray("dimensions")) {
			final JsonObject entry = item.getAsJsonObject();
			final ResourceLocation id = new ResourceLocation(entry.get("id").getAsString());
			if (!found.add(id)) throw new IOException("Duplicate dimension");
			final ServerLevel level = level(server, id);
			final CompoundTag codes = TagParser.parseTag(entry.get("stationCodesSnbt").getAsString());
			final CompoundTag display = TagParser.parseTag(entry.get("psdDisplaySnbt").getAsString());
			if (!codes.contains("lines", Tag.TAG_COMPOUND) || !codes.contains("stations", Tag.TAG_COMPOUND)
					|| !display.contains("entries", Tag.TAG_LIST) || !display.contains("groups", Tag.TAG_LIST)
					|| KrPsdDisplayData.readSnapshot(display).size() != display.getList("entries", Tag.TAG_COMPOUND).size()
					|| KrPsdDisplayData.readGroupSnapshot(display).size() != display.getList("groups", Tag.TAG_COMPOUND).size())
				throw new IOException("Invalid configuration data");
			final var stationEntries = codes.getCompound("stations");
			final var platformConfigs = KrPsdDisplayData.readSnapshot(display);
			final var groupConfigs = KrPsdDisplayData.readGroupSnapshot(display);
			stations += stationEntries.getAllKeys().size();
			displays += platformConfigs.size() + groupConfigs.size();
			final RailwayData railway = RailwayData.getInstance(level);
			if (railway != null) {
				for (final String stationId : stationEntries.getAllKeys())
					if (!railway.dataCache.stationIdMap.containsKey(Long.parseLong(stationId))) missing++;
				for (final String routeId : codes.getCompound("route_services").getAllKeys())
					if (!railway.dataCache.routeIdMap.containsKey(Long.parseLong(routeId))) missing++;
				for (final var scope : platformConfigs.keySet())
					if (!railway.dataCache.stationIdMap.containsKey(scope.stationId())) missing++;
				for (final var scope : groupConfigs.keySet())
					if (!railway.dataCache.stationIdMap.containsKey(scope.platform().stationId())) missing++;
				for (final var config : platformConfigs.values())
					for (final long routeId : config.routeIds())
						if (!railway.dataCache.routeIdMap.containsKey(routeId)) missing++;
				for (final var config : groupConfigs.values())
					for (final long routeId : config.routeIds())
						if (!railway.dataCache.routeIdMap.containsKey(routeId)) missing++;
			}
			dimensions.add(new DimensionData(id, codes, display));
		}
		int currentDimensions = 0;
		for (final ServerLevel ignored : server.getAllLevels()) currentDimensions++;
		if (dimensions.size() != currentDimensions) throw new IOException("Backup dimensions do not match this world");
		final String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		return new Backup(dimensions, stations, displays, missing, digest.substring(0, 12));
	}

	private static ServerLevel level(MinecraftServer server, ResourceLocation id) throws IOException {
		final ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
		if (level == null) throw new IOException("Dimension unavailable: " + id);
		return level;
	}

	private static Path directory(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve(KivotosRailwayMod.MOD_ID)
				.resolve("backups").toAbsolutePath().normalize();
	}

	private static Path legacyDirectory(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("kr-config-backups").toAbsolutePath().normalize();
	}

	private static String worldId(MinecraftServer server) throws IOException {
		final Path directory = directory(server);
		Files.createDirectories(directory);
		if (Files.isSymbolicLink(directory)) throw new IOException("Backup directory is a symlink");
		final Path marker = directory.resolve("world.id");
		if (!Files.exists(marker)) {
			try {
				final Path legacy = legacyDirectory(server).resolve("world.id");
				if (Files.isSymbolicLink(legacy)) throw new IOException("Legacy world marker is a symlink");
				final String id = Files.isRegularFile(legacy, LinkOption.NOFOLLOW_LINKS)
						? Files.readString(legacy, StandardCharsets.US_ASCII).trim() : UUID.randomUUID().toString();
				Files.writeString(marker, id, StandardCharsets.US_ASCII,
						java.nio.file.StandardOpenOption.CREATE_NEW);
			} catch (java.nio.file.FileAlreadyExistsException ignored) {
			}
		}
		if (Files.isSymbolicLink(marker)) throw new IOException("World marker is a symlink");
		return Files.readString(marker, StandardCharsets.US_ASCII).trim();
	}

	private static int fail(CommandSourceStack source, Exception error) {
		KivotosRailwayMod.LOGGER.error("KR configuration backup failed", error);
		source.sendFailure(Component.translatable("command.hibarirail.backup_error", error.getMessage()));
		return 0;
	}

	private record DimensionData(ResourceLocation id, CompoundTag codes, CompoundTag display) {
	}

	private record Backup(List<DimensionData> dimensions, int stationCount, int displayCount,
			int missingCount, String previewCode) {
	}
}
