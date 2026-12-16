package dev.hibari.station;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;

import java.util.LinkedHashMap;
import java.util.Map;

/** The single edit and route batch keep Fabric's original wire format. */
public record StationCodeEdit(boolean station, long id, int color, String value) {
	public static final int MAX_LENGTH = 24;
	public static final int MAX_BATCH_ENTRIES = 1024;

	public void write(FriendlyByteBuf buffer) {
		buffer.writeBoolean(station);
		buffer.writeLong(id);
		buffer.writeInt(color);
		buffer.writeUtf(value.trim(), MAX_LENGTH);
	}

	public static StationCodeEdit read(FriendlyByteBuf buffer) {
		return new StationCodeEdit(buffer.readBoolean(), buffer.readLong(), buffer.readInt(), buffer.readUtf(MAX_LENGTH).trim());
	}

	public record Batch(long routeId, int color, Map<Long, String> changes) {
		public void write(FriendlyByteBuf buffer) {
			buffer.writeLong(routeId);
			buffer.writeInt(color);
			buffer.writeVarInt(changes.size());
			changes.forEach((stationId, value) -> {
				buffer.writeLong(stationId);
				buffer.writeUtf(value.trim(), MAX_LENGTH);
			});
		}

		public static Batch read(FriendlyByteBuf buffer) {
			final long routeId = buffer.readLong();
			final int color = buffer.readInt();
			final int count = buffer.readVarInt();
			if (count < 1 || count > MAX_BATCH_ENTRIES) throw new DecoderException("Invalid station edit count");
			final Map<Long, String> changes = new LinkedHashMap<>();
			for (int i = 0; i < count; i++) {
				final long id = buffer.readLong();
				if (changes.putIfAbsent(id, buffer.readUtf(MAX_LENGTH).trim()) != null) {
					throw new DecoderException("Duplicate station ID in route edit");
				}
			}
			return new Batch(routeId, color, changes);
		}
	}
}
