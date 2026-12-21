package dev.hibari.door.lamp;

import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Bounded wire format shared by Fabric and Forge. No client classes or loader types. */
public final class DoorLampPackets {
	public static final int MAX_QUERY = 64;
	public static final int MAX_GROUPS = 256;
	public static final int RANGE = 96;
	public record Query(ResourceLocation dimension, List<BlockPos> anchors) {
		public void write(FriendlyByteBuf buffer) {
			buffer.writeResourceLocation(dimension); buffer.writeVarInt(anchors.size());
			anchors.forEach(buffer::writeBlockPos);
		}
		public static Query read(FriendlyByteBuf buffer) {
			ResourceLocation dimension = buffer.readResourceLocation();
			int count = count(buffer, MAX_QUERY);
			List<BlockPos> positions = new ArrayList<>(count);
			for (int i = 0; i < count; i++) positions.add(buffer.readBlockPos());
			return new Query(dimension, List.copyOf(positions));
		}
	}
	public record Group(BlockPos anchor, long platformId, DoorLampRules.Eligibility eligibility) { }
	public record Platform(long id, int warnings) { }
	public record Snapshot(ResourceLocation dimension, long revision, long serverTick, List<Group> groups, List<Platform> platforms) {
		public void write(FriendlyByteBuf buffer) {
			buffer.writeResourceLocation(dimension); buffer.writeVarLong(revision); buffer.writeVarLong(serverTick);
			buffer.writeVarInt(groups.size());
			for (Group group : groups) {
				buffer.writeBlockPos(group.anchor); buffer.writeLong(group.platformId); buffer.writeEnum(group.eligibility);
			}
			buffer.writeVarInt(platforms.size());
			for (Platform platform : platforms) { buffer.writeLong(platform.id); buffer.writeByte(platform.warnings); }
		}
		public static Snapshot read(FriendlyByteBuf buffer) {
			ResourceLocation dimension = buffer.readResourceLocation();
			long revision = buffer.readVarLong(), tick = buffer.readVarLong();
			int groupCount = count(buffer, MAX_GROUPS);
			List<Group> groups = new ArrayList<>(groupCount);
			for (int i = 0; i < groupCount; i++) groups.add(new Group(buffer.readBlockPos(), buffer.readLong(), buffer.readEnum(DoorLampRules.Eligibility.class)));
			int platformCount = count(buffer, MAX_GROUPS);
			List<Platform> platforms = new ArrayList<>(platformCount);
			for (int i = 0; i < platformCount; i++) {
				long id = buffer.readLong(); int flags = buffer.readUnsignedByte();
				if (flags > (DoorLampRules.APPROACH | DoorLampRules.PASSING)) throw new DecoderException("Invalid lamp warning");
				platforms.add(new Platform(id, flags));
			}
			return new Snapshot(dimension, revision, tick, List.copyOf(groups), List.copyOf(platforms));
		}
	}
	private static int count(FriendlyByteBuf buffer, int max) {
		int count = buffer.readVarInt();
		if (count < 0 || count > max) throw new DecoderException("Invalid lamp packet count");
		return count;
	}
	private DoorLampPackets() { }
}
