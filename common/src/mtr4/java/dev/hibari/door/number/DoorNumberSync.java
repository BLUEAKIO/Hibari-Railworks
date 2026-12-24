package dev.hibari.door.number;

import dev.hibari.door.number.DoorNumberService.Entry;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Shared by the Fabric sync payload and Forge display message 2. */
public record DoorNumberSync(ResourceLocation dimension, List<Entry> entries) {
	public void write(FriendlyByteBuf buffer) {
		buffer.writeResourceLocation(dimension);
		buffer.writeVarInt(entries.size());
		// Older clients read all (anchor, inside) pairs consecutively. Keep that prefix intact.
		boolean hasOutside = false;
		for (var entry : entries) {
			buffer.writeBlockPos(entry.anchor());
			buffer.writeUtf(entry.inside(), 24);
			hasOutside |= !entry.outside().isEmpty();
		}
		if (hasOutside) for (var entry : entries) buffer.writeUtf(entry.outside(), 24);
	}

	public static DoorNumberSync read(FriendlyByteBuf buffer) {
		ResourceLocation dimension = buffer.readResourceLocation();
		int count = buffer.readVarInt();
		if (count < 1 || count > DoorNumberService.MAX_SYNC_ENTRIES) throw new DecoderException("Invalid door-number count");
		BlockPos[] anchors = new BlockPos[count];
		String[] inside = new String[count];
		for (int i = 0; i < count; i++) {
			anchors[i] = buffer.readBlockPos();
			inside[i] = buffer.readUtf(24);
		}
		// A legacy response or a cleared batch has no suffix. Replace any cached outside labels too.
		boolean hasOutside = buffer.isReadable();
		List<Entry> entries = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			entries.add(new Entry(anchors[i], inside[i], hasOutside ? buffer.readUtf(24) : ""));
		}
		return new DoorNumberSync(dimension, List.copyOf(entries));
	}
}
