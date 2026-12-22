package dev.hibari.station;

import net.minecraft.network.FriendlyByteBuf;

/** Null selects automatic mode. Station IDs are signed longs, so no sentinel is reserved. */
public record BranchEdit(long routeId, BranchTopology.Key key, Long main) {
	public void write(FriendlyByteBuf packet) {
		packet.writeLong(routeId);
		packet.writeInt(key.color());
		packet.writeLong(key.junction());
		packet.writeLong(key.sharedNeighbor());
		packet.writeLong(key.low());
		packet.writeLong(key.high());
		packet.writeBoolean(main != null);
		if (main != null) packet.writeLong(main);
	}

	public static BranchEdit read(FriendlyByteBuf packet) {
		long route = packet.readLong();
		var key = new BranchTopology.Key(packet.readInt(), packet.readLong(), packet.readLong(),
				packet.readLong(), packet.readLong());
		return new BranchEdit(route, key, packet.readBoolean() ? packet.readLong() : null);
	}
}
