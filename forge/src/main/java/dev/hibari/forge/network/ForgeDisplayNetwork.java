package dev.hibari.forge.network;

import dev.hibari.door.number.DoorNumbers;
import dev.hibari.station.StationCodes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.function.Supplier;

/** Sends existing world display data to Forge clients without changing its NBT format. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeDisplayNetwork {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
			new ResourceLocation("hibarirail", "display"), () -> VERSION,
			VERSION::equals, VERSION::equals);

	private ForgeDisplayNetwork() { }

	public static void register() {
		CHANNEL.registerMessage(0, StationSnapshot.class, StationSnapshot::encode,
				StationSnapshot::decode, StationSnapshot::handle);
		CHANNEL.registerMessage(1, DoorNumberQuery.class, DoorNumberQuery::encode,
				DoorNumberQuery::decode, DoorNumberQuery::handle);
		CHANNEL.registerMessage(2, DoorNumberResponse.class, DoorNumberResponse::encode,
				DoorNumberResponse::decode, DoorNumberResponse::handle);
	}

	@SubscribeEvent
	public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
	}

	@SubscribeEvent
	public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
	}

	@SubscribeEvent
	public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
	}

	private static void sendSnapshot(ServerPlayer player) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
				new StationSnapshot(StationCodes.get(player.serverLevel()).displaySnapshot()));
	}

	public static void requestDoorNumber(BlockPos pos) {
		CHANNEL.sendToServer(new DoorNumberQuery(pos));
	}

	private record StationSnapshot(CompoundTag data) {
		private static void encode(StationSnapshot packet, FriendlyByteBuf buffer) { buffer.writeNbt(packet.data); }
		private static StationSnapshot decode(FriendlyByteBuf buffer) { return new StationSnapshot(buffer.readNbt()); }
		private static void handle(StationSnapshot packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			if (context.getDirection().getReceptionSide().isClient()) {
				context.enqueueWork(() -> ForgeClientPackets.stationSnapshot(packet.data));
			}
			context.setPacketHandled(true);
		}
	}

	private record DoorNumberQuery(BlockPos pos) {
		private static void encode(DoorNumberQuery packet, FriendlyByteBuf buffer) { buffer.writeBlockPos(packet.pos); }
		private static DoorNumberQuery decode(FriendlyByteBuf buffer) { return new DoorNumberQuery(buffer.readBlockPos()); }
		private static void handle(DoorNumberQuery packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			ServerPlayer player = context.getSender();
			if (player != null) context.enqueueWork(() -> {
				if (!player.serverLevel().isLoaded(packet.pos) || !player.blockPosition().closerThan(packet.pos, 64)) return;
				String label = DoorNumbers.get(player.serverLevel()).get(packet.pos);
				CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
						new DoorNumberResponse(player.serverLevel().dimension().location(), packet.pos, label));
			});
			context.setPacketHandled(true);
		}
	}

	private record DoorNumberResponse(ResourceLocation dimension, BlockPos pos, String label) {
		private static void encode(DoorNumberResponse packet, FriendlyByteBuf buffer) {
			buffer.writeResourceLocation(packet.dimension);
			buffer.writeBlockPos(packet.pos);
			buffer.writeUtf(packet.label, 24);
		}
		private static DoorNumberResponse decode(FriendlyByteBuf buffer) {
			return new DoorNumberResponse(buffer.readResourceLocation(), buffer.readBlockPos(), buffer.readUtf(24));
		}
		private static void handle(DoorNumberResponse packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			if (context.getDirection().getReceptionSide().isClient()) {
				context.enqueueWork(() -> ForgeClientPackets.doorNumber(packet.dimension, packet.pos, packet.label));
			}
			context.setPacketHandled(true);
		}
	}
}
