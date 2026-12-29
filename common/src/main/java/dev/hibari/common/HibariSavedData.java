package dev.hibari.common;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.Supplier;

public final class HibariSavedData {
	private HibariSavedData() { }

	public static <T extends SavedData> T get(ServerLevel level, Function<CompoundTag, T> load, Supplier<T> create, String name) {
		DimensionDataStorage storage = level.getDataStorage();
		//? if >=1.20.4 {
		/*
		return storage.computeIfAbsent(new SavedData.Factory<T>(() -> {
		*/
		//? } else {
		return storage.computeIfAbsent(load, () -> {
		//? }
			Path root = level.getServer().getWorldPath(LevelResource.ROOT);
			//? if <1.18 {
			/*
			Path directory = DimensionType.getStorageFolder(level.dimension(), root.toFile()).toPath().resolve("data");
			*/
			//? } else {
			Path directory = DimensionType.getStorageFolder(level.dimension(), root).resolve("data");
			//? }
			return readPrevious(storage, directory, load, create, name);
		//? if >=1.20.4 {
		/*
		}, load, net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE), name);
		*/
		//? } else {
		}, name);
		//? }
	}

	static <T extends SavedData> T readPrevious(DimensionDataStorage storage, Path directory,
			Function<CompoundTag, T> load, Supplier<T> create, String name) {
		if (!Files.isDirectory(directory)) return create.get();
		if (Files.exists(directory.resolve(name + ".dat"))) throw new IllegalStateException("Unreadable world data: " + name);
		String suffix = name.substring("hibarirail".length()) + ".dat";
		try (var files = Files.newDirectoryStream(directory, "*" + suffix)) {
			for (Path file : files) {
				String filename = file.getFileName().toString();
				if (!LegacyIdentifiers.dataFile(filename, suffix) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
				//? if <1.18 {
				/*
				CompoundTag root = storage.readTagFromDisk(filename.substring(0, filename.length() - 4),
						SharedConstants.getCurrentVersion().getWorldVersion());
				*/
				//? } else if >=1.20.4 {
				/*
				CompoundTag root = storage.readTagFromDisk(filename.substring(0, filename.length() - 4), net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE,
						SharedConstants.getCurrentVersion().getDataVersion().getVersion());
				*/
				//? } else {
				CompoundTag root = storage.readTagFromDisk(filename.substring(0, filename.length() - 4),
						SharedConstants.getCurrentVersion().getDataVersion().getVersion());
				//? }
				if (root == null || !root.contains("data", Tag.TAG_COMPOUND)) throw new IOException("Invalid world data: " + file);
				T data = load.apply(root.getCompound("data"));
				data.setDirty();
				return data;
			}
			return create.get();
		} catch (IOException exception) {
			throw new UncheckedIOException("Unable to import previous world data for " + name, exception);
		}
	}
}
