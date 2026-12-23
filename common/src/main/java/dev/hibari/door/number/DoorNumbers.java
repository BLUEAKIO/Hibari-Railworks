package dev.hibari.door.number;

import dev.hibari.common.HibariSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Per-dimension door-group labels, separate from YMTR and block entity NBT. */
public final class DoorNumbers extends SavedData {
	static final String DATA_NAME = "hibarirail_door_numbers";
	private final Map<Long, String> numbers = new HashMap<>();
	private final Map<Long, String> outsideNumbers = new HashMap<>();

	public static DoorNumbers get(ServerLevel level) {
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
