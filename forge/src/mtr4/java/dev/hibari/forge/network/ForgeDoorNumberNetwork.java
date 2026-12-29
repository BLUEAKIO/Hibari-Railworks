package dev.hibari.forge.network;

import dev.hibari.client.network.DoorNumberClient;
import dev.hibari.client.screen.DoorSettingsScreen;
import dev.hibari.door.settings.DoorSettingsService;
import dev.hibari.door.EmergencyDoorBlock;
import dev.hibari.door.number.DoorNumberService;
import dev.hibari.door.number.DoorNumberSync;
import dev.hibari.door.number.DoorNumberToolItem;
import dev.hibari.door.number.DoorNumbering;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
//? if >=1.20.4 {
/*
import dev.hibari.forge.network.compat.NetworkEvent;
*/
//? } else {
import net.minecraftforge.network.NetworkEvent;
//? }
import net.minecraftforge.network.PacketDistributor;
//? if >=1.20.4 {
/*
import dev.hibari.forge.network.compat.SimpleChannel;
*/
//? } else {
import net.minecraftforge.network.simple.SimpleChannel;
//? }

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeDoorNumberNetwork {
	private static SimpleChannel channel;
	private static final DoorNumberService SERVICE = new DoorNumberService("hibarirail", new DoorNumberService.Transport() {
		@Override
		public void preview(ServerPlayer player, List<DoorNumberService.Entry> entries, boolean guangzhou) {
			send(player, new DoorNumberPreview(player.serverLevel().dimension().location(), entries, guangzhou));
		}

		@Override
		public void sync(ServerPlayer player, List<DoorNumberService.Entry> entries) {
			send(player, new DoorNumberSync(player.serverLevel().dimension().location(), entries));
		}

		@Override
		public void result(ServerPlayer player, boolean success, int count) { send(player, new DoorNumberResult(success, count)); }
	});

	private static final DoorSettingsService SETTINGS = new DoorSettingsService();

	private ForgeDoorNumberNetwork() { }

	public static void register(SimpleChannel transport) {
		channel = transport;
		channel.registerMessage(12, DoorSettingsService.Open.class, DoorSettingsService.Open::write, DoorSettingsService.Open::read, (packet, supplier) -> {
			var context = supplier.get();
			context.enqueueWork(() -> DoorSettingsScreen.show(packet, channel::sendToServer));
			context.setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		channel.registerMessage(13, DoorSettingsService.Edit.class, DoorSettingsService.Edit::write, DoorSettingsService.Edit::read, (packet, supplier) -> {
			var context = supplier.get();
			var player = context.getSender();
			if (player != null && SETTINGS.allow(player.getUUID())) context.enqueueWork(() -> SETTINGS.save(player, packet));
			context.setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		channel.registerMessage(1, DoorNumberQuery.class, DoorNumberQuery::encode,
				DoorNumberQuery::decode, DoorNumberQuery::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		channel.registerMessage(2, DoorNumberSync.class, DoorNumberSync::write,
				DoorNumberSync::read, ForgeDoorNumberNetwork::handleDoorNumbers, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		channel.registerMessage(3, DoorNumberPreview.class, DoorNumberPreview::encode,
				DoorNumberPreview::decode, DoorNumberPreview::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		channel.registerMessage(4, DoorNumberApply.class, DoorNumberApply::encode,
				DoorNumberApply::decode, DoorNumberApply::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		channel.registerMessage(5, DoorNumberResult.class, DoorNumberResult::encode,
				DoorNumberResult::decode, DoorNumberResult::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void useTool(PlayerInteractEvent.RightClickBlock event) {
		if (SETTINGS.interact(event.getEntity(), event.getLevel(), event.getHand(), event.getPos(), ForgeDoorNumberNetwork::send)) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			event.setCanceled(true);
			return;
		}
		if (!(event.getEntity().getItemInHand(event.getHand()).getItem() instanceof DoorNumberToolItem)) return;
		if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof EmergencyDoorBlock) return;
		if (event.getEntity() instanceof ServerPlayer player) SERVICE.select(player, event.getPos());
		event.setCancellationResult(InteractionResult.SUCCESS);
		event.setCanceled(true);
	}

	@SubscribeEvent
	public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
		SETTINGS.forget(event.getEntity().getUUID());
		SERVICE.forget(event.getEntity().getUUID());
	}

	@SubscribeEvent
	public static void stopped(ServerStoppedEvent event) {
		SETTINGS.clear();
		SERVICE.clear();
	}

	@SubscribeEvent
	public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		SETTINGS.forget(event.getEntity().getUUID());
		SERVICE.forget(event.getEntity().getUUID());
	}

	@SubscribeEvent
	public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
		SETTINGS.forget(event.getEntity().getUUID());
		SERVICE.forget(event.getEntity().getUUID());
	}

	//? if >=1.20.4 {
	/*
	private static void send(ServerPlayer player, Object packet) { channel.send(PacketDistributor.PLAYER.with(player), packet); }
	*/
	//? } else {
	private static void send(ServerPlayer player, Object packet) { channel.send(PacketDistributor.PLAYER.with(() -> player), packet); }
	//? }

	public static void requestDoorNumbers(List<BlockPos> anchors) { channel.sendToServer(new DoorNumberQuery(List.copyOf(anchors))); }

	public static void applyDoorNumbers(String start, List<String> inside, List<String> outside) {
		channel.sendToServer(new DoorNumberApply(start, List.copyOf(inside), List.copyOf(outside)));
	}

	private static int readCount(FriendlyByteBuf buffer) {
		int count = buffer.readVarInt();
		if (count < 1 || count > DoorNumbering.MAX_GROUPS) throw new DecoderException("Invalid door-number count");
		return count;
	}

	private record DoorNumberQuery(List<BlockPos> anchors) {
		private static void encode(DoorNumberQuery packet, FriendlyByteBuf buffer) {
			buffer.writeVarInt(packet.anchors.size());
			packet.anchors.forEach(buffer::writeBlockPos);
		}
		private static DoorNumberQuery decode(FriendlyByteBuf buffer) {
			int count = readCount(buffer);
			List<BlockPos> anchors = new ArrayList<>(count);
			for (int index = 0; index < count; index++) anchors.add(buffer.readBlockPos());
			return new DoorNumberQuery(List.copyOf(anchors));
		}
		private static void handle(DoorNumberQuery packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			ServerPlayer player = context.getSender();
			if (player != null && SERVICE.allowQuery(player.getUUID(), packet.anchors.size())) {
				context.enqueueWork(() -> SERVICE.query(player, packet.anchors));
			}
			context.setPacketHandled(true);
		}
	}

	private static void handleDoorNumbers(DoorNumberSync packet, Supplier<NetworkEvent.Context> supplier) {
		NetworkEvent.Context context = supplier.get();
		context.enqueueWork(() -> DoorNumberClient.doorNumbers(packet));
		context.setPacketHandled(true);
	}

	private record DoorNumberPreview(ResourceLocation dimension, List<DoorNumberService.Entry> entries, boolean guangzhou) {
		private static void encode(DoorNumberPreview packet, FriendlyByteBuf buffer) {
			buffer.writeResourceLocation(packet.dimension);
			buffer.writeVarInt(packet.entries.size());
			buffer.writeBoolean(packet.guangzhou);
			for (var entry : packet.entries) {
				buffer.writeBlockPos(entry.anchor()); buffer.writeUtf(entry.inside(), 24); buffer.writeUtf(entry.outside(), 24);
			}
		}
		private static DoorNumberPreview decode(FriendlyByteBuf buffer) {
			ResourceLocation dimension = buffer.readResourceLocation();
			int count = readCount(buffer);
			boolean guangzhou = buffer.readBoolean();
			List<DoorNumberService.Entry> entries = new ArrayList<>(count);
			for (int index = 0; index < count; index++) entries.add(new DoorNumberService.Entry(buffer.readBlockPos(), buffer.readUtf(24), buffer.readUtf(24)));
			return new DoorNumberPreview(dimension, List.copyOf(entries), guangzhou);
		}
		private static void handle(DoorNumberPreview packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			context.enqueueWork(() -> DoorNumberClient.preview(packet.dimension, packet.entries, packet.guangzhou));
			context.setPacketHandled(true);
		}
	}

	private record DoorNumberApply(String start, List<String> inside, List<String> outside) {
		private static void encode(DoorNumberApply packet, FriendlyByteBuf buffer) {
			buffer.writeUtf(packet.start, 24); buffer.writeVarInt(packet.inside.size());
			for (int index = 0; index < packet.inside.size(); index++) { buffer.writeUtf(packet.inside.get(index), 24); buffer.writeUtf(packet.outside.get(index), 24); }
		}
		private static DoorNumberApply decode(FriendlyByteBuf buffer) {
			String start = buffer.readUtf(24).trim();
			int count = readCount(buffer);
			List<String> inside = new ArrayList<>(count);
			List<String> outside = new ArrayList<>(count);
			for (int index = 0; index < count; index++) { inside.add(buffer.readUtf(24).trim()); outside.add(buffer.readUtf(24).trim()); }
			return new DoorNumberApply(start, List.copyOf(inside), List.copyOf(outside));
		}
		private static void handle(DoorNumberApply packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			ServerPlayer player = context.getSender();
			if (player != null && SERVICE.allowApply(player.getUUID())) {
				context.enqueueWork(() -> SERVICE.apply(player, packet.start, packet.inside, packet.outside));
			}
			context.setPacketHandled(true);
		}
	}

	private record DoorNumberResult(boolean success, int count) {
		private static void encode(DoorNumberResult packet, FriendlyByteBuf buffer) { buffer.writeBoolean(packet.success); buffer.writeVarInt(packet.count); }
		private static DoorNumberResult decode(FriendlyByteBuf buffer) {
			boolean success = buffer.readBoolean(); int count = buffer.readVarInt();
			if (count < 0 || count > DoorNumbering.MAX_GROUPS) throw new DecoderException("Invalid door-number result");
			return new DoorNumberResult(success, count);
		}
		private static void handle(DoorNumberResult packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			context.enqueueWork(() -> DoorNumberClient.result(packet.success, packet.count));
			context.setPacketHandled(true);
		}
	}
}
