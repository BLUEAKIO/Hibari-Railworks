package dev.hibari.station;

import net.minecraft.network.FriendlyByteBuf;

/** Display metadata for this route only. The stop sequence stays authoritative in MTR. */
public record ExpressEdit(long routeId, boolean express) {
	public void write(FriendlyByteBuf buffer) {
		buffer.writeLong(routeId);
		buffer.writeBoolean(express);
	}

	public static ExpressEdit read(FriendlyByteBuf buffer) {
		return new ExpressEdit(buffer.readLong(), buffer.readBoolean());
	}
}
