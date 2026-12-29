package dev.hibari.door.number;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class DoorNumberRoundTrip {
	private DoorNumberRoundTrip() { }

	public static void run() {
		DoorFileRegression.run();
		var first = new BlockPos(-17, 63, 18);
		var second = first.east(4);
		var legacy = new CompoundTag();
		var entries = new CompoundTag();
		entries.putString(Long.toString(first.asLong()), "007");
		legacy.put("numbers", entries);
		var data = DoorNumbers.load(legacy);
		if (!data.get(first).equals("007") || !data.getOutside(first).isEmpty()) throw new AssertionError("legacy numbering");
		var inside = DoorNumbering.labels("07", 2);
		var outside = DoorNumbering.outsideLabels(1, 4, 4, true, false, 2);
		if (!inside.equals(List.of("07", "08")) || !outside.equals(List.of("1车4门", "2车1门"))
				|| !DoorNumbering.guangzhouDisplayNumber(inside.get(0)).equals("7")) throw new AssertionError("preview");
		data.setBatchCodes(List.of(first, second), inside, outside);
		var saved = DoorNumbers.load(data.save(new CompoundTag()));
		if (!saved.get(second).equals("08") || !saved.getOutside(first).equals("1车4门")) throw new AssertionError("NBT");
		var packet = new DoorNumberSync(new ResourceLocation("minecraft", "overworld"), List.of(
				new DoorNumberService.Entry(first, saved.get(first), saved.getOutside(first)),
				new DoorNumberService.Entry(second, saved.get(second), saved.getOutside(second))));
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			packet.write(buffer);
			if (!packet.equals(DoorNumberSync.read(buffer)) || buffer.isReadable()) throw new AssertionError("number sync");
		} finally {
			buffer.release();
		}
	}
}
