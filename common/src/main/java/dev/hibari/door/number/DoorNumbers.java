package dev.hibari.door.number;

import dev.hibari.common.HibariSavedData;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Per-dimension door-group labels, separate from YMTR and block entity NBT. */
public final class DoorNumbers extends SavedData {
	static final String DATA_NAME = "hibarirail_door_numbers";
	private final Map<Long, String> numbers = new HashMap<>();
	private final Map<Long, String> outsideNumbers = new HashMap<>();

	private static final Map<ServerLevel, Boolean> checked = new java.util.WeakHashMap<>();

	private static synchronized void prepare(ServerLevel level) {
		if (checked.containsKey(level)) return;
		var root = level.getServer().getWorldPath(LevelResource.ROOT);
		//? if <1.18 {
		/*
		var directory = DimensionType.getStorageFolder(level.dimension(), root.toFile()).toPath().resolve("data");
		*/
		//? } else {
		var directory = DimensionType.getStorageFolder(level.dimension(), root).resolve("data");
		//? }
		try {
			recover(directory);
			checked.put(level, true);
		} catch (IOException failure) {
			throw new java.io.UncheckedIOException("Unable to load door numbers: " + directory, failure);
		}
	}

	private static boolean validFile(Path file) throws IOException {
		if (Files.notExists(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return false;
		if (!Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid file: " + file);
		try (var input = Files.newInputStream(file)) {
			CompoundTag root;
			//? if >=1.20.4 {
			/*
			root = NbtIo.readCompressed(input, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
			*/
			//? } else {
			root = NbtIo.readCompressed(input);
			//? }
			var data = root.getCompound("data");
			if (!data.contains("numbers", Tag.TAG_COMPOUND)) return false;
			for (String name : List.of("numbers", "outside_numbers")) {
				if (!data.contains(name)) continue;
				if (!data.contains(name, Tag.TAG_COMPOUND)) return false;
				var entries = data.getCompound(name);
				for (String key : entries.getAllKeys()) {
					if (!Long.toString(Long.parseLong(key)).equals(key) || !entries.contains(key, Tag.TAG_STRING)) return false;
				}
			}
			return true;
		} catch (java.io.EOFException | java.util.zip.ZipException | java.io.UTFDataFormatException | NumberFormatException | net.minecraft.ReportedException malformed) {
			return false;
		}
	}

	static void recover(Path directory) throws IOException {
		Path target = directory.resolve(DATA_NAME + ".dat");
		Path backup = directory.resolve(DATA_NAME + ".dat.bak");
		if (validFile(target)) return;
		boolean missing = Files.notExists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS);
		if (missing && Files.notExists(backup, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return;
		if (!validFile(backup)) throw new IOException("No valid door number file: " + target);
		Path temporary = Files.createTempFile(directory, DATA_NAME, ".restore");
		try {
			Files.copy(backup, temporary, StandardCopyOption.REPLACE_EXISTING);
			if (!validFile(temporary)) throw new IOException("Invalid restored data: " + temporary);
			if (!missing) Files.copy(target, Files.createTempFile(directory, DATA_NAME, ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
			try {
				Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException unsupported) {
				Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	public static DoorNumbers get(ServerLevel level) {
		prepare(level);
		return HibariSavedData.get(level, DoorNumbers::load, DoorNumbers::new, DATA_NAME);
	}

	public String get(BlockPos anchor) {
		return numbers.getOrDefault(anchor.asLong(), "");
	}

	public String getOutside(BlockPos anchor) {
		return outsideNumbers.getOrDefault(anchor.asLong(), "");
	}

	public void setBatch(List<BlockPos> anchors, List<String> labels) {
		for (int i = 0; i < anchors.size(); i++) numbers.put(anchors.get(i).asLong(), labels.get(i));
		setDirty();
	}

	public void setBatchCodes(List<BlockPos> anchors, List<String> inside, List<String> outside) {
		if (anchors.size() != inside.size() || anchors.size() != outside.size()) {
			throw new IllegalArgumentException("Door code counts differ");
		}
		for (int i = 0; i < anchors.size(); i++) {
			final long pos = anchors.get(i).asLong();
			numbers.put(pos, inside.get(i));
			if (outside.get(i).isBlank()) outsideNumbers.remove(pos);
			else outsideNumbers.put(pos, outside.get(i));
		}
		setDirty();
	}

	boolean matches(List<DoorNumberService.Entry> original) {
		return original.stream().allMatch(entry -> entry.inside().equals(get(entry.anchor()))
				&& entry.outside().equals(getOutside(entry.anchor())));
	}

	void commit(Path directory, List<BlockPos> anchors, List<String> inside, List<String> outside) throws IOException {
		DoorNumbers staged = new DoorNumbers();
		staged.numbers.putAll(numbers);
		staged.outsideNumbers.putAll(outsideNumbers);
		staged.setBatchCodes(anchors, inside, outside);
		CompoundTag root = new CompoundTag();
		root.put("data", staged.save(new CompoundTag()));
		//? if <1.18 {
		/*
		root.putInt("DataVersion", SharedConstants.getCurrentVersion().getWorldVersion());
		*/
		//? } else {
		root.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
		//? }
		Files.createDirectories(directory);
		Path temporary = Files.createTempFile(directory, DATA_NAME, ".tmp");
		try {
			//? if >=1.20.4 {
			/*
			NbtIo.writeCompressed(root, temporary);
			*/
			//? } else {
			NbtIo.writeCompressed(root, temporary.toFile());
			//? }
			Path target = directory.resolve(DATA_NAME + ".dat");
			try {
				Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException unsupported) {
				replaceWithBackup(temporary, target);
			}
		} catch (IOException | RuntimeException exception) {
			Files.deleteIfExists(temporary);
			throw exception;
		}
		setBatchCodes(anchors, inside, outside);
		setDirty(false);
	}

	static void replaceWithBackup(Path temporary, Path target) throws IOException {
		if (!Files.isRegularFile(temporary, java.nio.file.LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing write: " + temporary);
		if (Files.notExists(target)) {
			Files.move(temporary, target);
			return;
		}
		if (!Files.isRegularFile(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Invalid door number file: " + target);
		}
		Path backup = target.resolveSibling(target.getFileName() + ".bak");
		Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
		try {
			Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException failure) {
			try {
				if (Files.notExists(target) || Files.mismatch(backup, target) != -1) {
					Files.copy(backup, target, StandardCopyOption.REPLACE_EXISTING);
				}
			} catch (IOException restoreFailure) {
				failure.addSuppressed(restoreFailure);
			}
			throw failure;
		}
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		final CompoundTag entries = new CompoundTag();
		numbers.forEach((pos, label) -> entries.putString(Long.toString(pos), label));
		tag.put("numbers", entries);
		final CompoundTag outsideEntries = new CompoundTag();
		outsideNumbers.forEach((pos, label) -> outsideEntries.putString(Long.toString(pos), label));
		tag.put("outside_numbers", outsideEntries);
		return tag;
	}

	static DoorNumbers load(CompoundTag tag) {
		final DoorNumbers result = new DoorNumbers();
		final CompoundTag entries = tag.getCompound("numbers");
		for (final String key : entries.getAllKeys()) {
			try {
				result.numbers.put(Long.parseLong(key), entries.getString(key));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag outsideEntries = tag.getCompound("outside_numbers");
		for (final String key : outsideEntries.getAllKeys()) {
			try {
				result.outsideNumbers.put(Long.parseLong(key), outsideEntries.getString(key));
			} catch (NumberFormatException ignored) {
			}
		}
		return result;
	}
}
