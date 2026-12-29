package dev.hibari.door.number;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

final class DoorFileRegression {
	static void run() {
		try {
			verify();
		} catch (IOException failure) {
			throw new AssertionError(failure);
		}
	}

	private static void verify() throws IOException {
		SharedConstants.tryDetectVersion();
		var directory = Files.createTempDirectory("door-file-");
		var target = directory.resolve(DoorNumbers.DATA_NAME + ".dat");
		var backup = directory.resolve(DoorNumbers.DATA_NAME + ".dat.bak");
		var pending = directory.resolve("pending");
		try {
			var original = new BlockPos(-23, 65, 21);
			var anchor = original.east();
			var legacy = new CompoundTag();
			var labels = new CompoundTag();
			labels.putString(Long.toString(original.asLong()), "007");
			legacy.put("numbers", labels);
			var data = DoorNumbers.load(legacy);
			data.commit(directory, List.of(anchor), List.of("08"), List.of("A2"));
			DoorNumbers reloaded;
			try (var input = Files.newInputStream(target)) {
				//? if >=1.20.4 {
				/*
				reloaded = DoorNumbers.load(NbtIo.readCompressed(input, net.minecraft.nbt.NbtAccounter.unlimitedHeap()).getCompound("data"));
				*/
				//? } else {
				reloaded = DoorNumbers.load(NbtIo.readCompressed(input).getCompound("data"));
				//? }
			}
			if (!reloaded.get(original).equals("007") || !reloaded.getOutside(original).isEmpty()
					|| !reloaded.get(anchor).equals("08") || !reloaded.getOutside(anchor).equals("A2")) throw new AssertionError("legacy data lost");
			var previous = Files.readAllBytes(target);
			Files.writeString(pending, "replacement");
			DoorNumbers.replaceWithBackup(pending, target);
			if (!java.util.Arrays.equals(previous, Files.readAllBytes(backup)) || !Files.readString(target).equals("replacement")) throw new AssertionError("backup");
			try {
				DoorNumbers.replaceWithBackup(pending, target);
				throw new AssertionError("missing source accepted");
			} catch (IOException expected) {
				if (!Files.readString(target).equals("replacement")) throw new AssertionError("original changed");
			}
			DoorNumbers.recover(directory);
			if (!java.util.Arrays.equals(previous, Files.readAllBytes(target))) throw new AssertionError("restore");
			try (var files = Files.newDirectoryStream(directory, "*.corrupt")) {
				var damaged = files.iterator().next();
				if (!Files.readString(damaged).equals("replacement")) throw new AssertionError("lost damaged file");
				Files.delete(damaged);
			}
			Files.delete(target);
			DoorNumbers.recover(directory);
			if (!java.util.Arrays.equals(previous, Files.readAllBytes(target))) throw new AssertionError("missing primary");
			Files.writeString(backup, "invalid");
			DoorNumbers.recover(directory);
			Files.writeString(target, "broken");
			try {
				DoorNumbers.recover(directory);
				throw new AssertionError("invalid pair accepted");
			} catch (IOException expected) {
				if (!Files.readString(target).equals("broken")) throw new AssertionError("invalid pair changed");
			}
		} finally {
			Files.deleteIfExists(pending);
			Files.deleteIfExists(backup);
			Files.deleteIfExists(target);
			Files.deleteIfExists(directory);
		}
	}
}
