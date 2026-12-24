package dev.hibari.station;

import dev.hibari.door.waist.GuangzhouDoorWaist;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Map;

public final class StationCodeRoundTrip {
	private StationCodeRoundTrip() { }

	public static void run() {
		var legacy = new CompoundTag();
		var lines = new CompoundTag();
		lines.putString("123", "04");
		legacy.put("lines", lines);
		var stations = new CompoundTag();
		var first = new CompoundTag();
		first.putString("123", "04|01");
		stations.put("101", first);
		legacy.put("stations", stations);
		var codes = StationCodes.load(legacy);
		if (!"04".equals(codes.lineCode(123)) || !"04|01".equals(codes.stationNumber(101, 123))) {
			throw new AssertionError("legacy station codes");
		}
		var saved = codes.save(new CompoundTag());
		if (!lines.equals(saved.getCompound("lines")) || !stations.equals(saved.getCompound("stations"))) {
			throw new AssertionError("station code save layout");
		}
		var reloaded = StationCodes.load(saved);
		if (!"04".equals(reloaded.lineCode(123)) || !"04|01".equals(reloaded.stationNumber(101, 123))) {
			throw new AssertionError("station code reload");
		}
		reloaded.moveColor(123, 456);
		if (!"04".equals(reloaded.lineCode(456)) || !"04|01".equals(reloaded.stationNumber(101, 456))
				|| !reloaded.lineCode(123).isEmpty() || !reloaded.stationNumber(101, 123).isEmpty()) {
			throw new AssertionError("station code color migration");
		}
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			new StationCodeEdit(false, 42L, 123, " 04 ").write(buffer);
			var edit = StationCodeEdit.read(buffer);
			if (edit.station() || edit.id() != 42L || edit.color() != 123 || !"04".equals(edit.value())) {
				throw new AssertionError("single station code packet");
			}
			new StationCodeEdit.Batch(7L, 456, Map.of(101L, " 01 ", 102L, "")).write(buffer);
			var batch = StationCodeEdit.Batch.read(buffer);
			if (batch.routeId() != 7L || batch.color() != 456 || !"01".equals(batch.changes().get(101L))
					|| !"".equals(batch.changes().get(102L))) {
				throw new AssertionError("batch station code packet");
			}
			new ExpressEdit(7L, true).write(buffer);
			if (!ExpressEdit.read(buffer).express()) throw new AssertionError("express packet");
			var key = new BranchTopology.Key(456, 1, 2, 3, 4);
			new BranchEdit(7L, key, 4L).write(buffer);
			var branch = BranchEdit.read(buffer);
			if (branch.routeId() != 7L || !branch.key().equals(key) || branch.main() != 4L) {
				throw new AssertionError("branch packet");
			}
			if (buffer.isReadable()) throw new AssertionError("station code packet length");
		} finally {
			buffer.release();
		}
		if (new GuangzhouDoorWaist.Selection(1, LinePowerSupply.OVERHEAD, 1, 0).style().artwork()
				!= GuangzhouDoorWaist.Artwork.GAP
				|| new GuangzhouDoorWaist.Selection(1, LinePowerSupply.THIRD_RAIL, 1, 0).style().artwork()
				!= GuangzhouDoorWaist.Artwork.EQUIPMENT_LIVE
				|| new GuangzhouDoorWaist.Selection(1, LinePowerSupply.THIRD_RAIL, 2, 0).style().artwork()
				!= GuangzhouDoorWaist.Artwork.RAIL_LIVE) {
			throw new AssertionError("guangzhou waist power supply styles");
		}
	}
}
