package dev.hibari.forge.network;

import dev.hibari.door.EmergencyDoorBlock;
import dev.hibari.client.screen.DoorSettingsScreen;
import dev.hibari.door.number.DoorNumberService;
import dev.hibari.door.number.DoorNumberToolItem;
import dev.hibari.door.number.DoorNumbering;
import dev.hibari.door.settings.DoorSettingsService;
import dev.hibari.station.BranchEdit;
import dev.hibari.station.ExpressEdit;
import dev.hibari.station.StationCodeEdit;
import dev.hibari.station.StationCodeService;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.LinePowerSupplyService;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//? if <1.18 {
/*
import net.minecraftforge.fmlserverevents.FMLServerStoppedEvent;
*/
//? } else {
import net.minecraftforge.event.server.ServerStoppedEvent;
//? }
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
//? if <1.18 {
/*
import net.minecraftforge.fmllegacy.network.NetworkDirection;
import net.minecraftforge.fmllegacy.network.NetworkEvent;
import net.minecraftforge.fmllegacy.network.NetworkRegistry;
import net.minecraftforge.fmllegacy.network.PacketDistributor;
import net.minecraftforge.fmllegacy.network.simple.SimpleChannel;
*/
//? } else {
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
//? }

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Forge transport for shared display data and server-authoritative door numbering. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeDisplayNetwork {
	private static final String VERSION = "8";
	//? if <1.20 {
	/*
	private static final MtrRouteEdits ROUTE_EDITS = new MtrRouteEdits();
	*/
	//? }
	private static final StationCodeService CODES = new StationCodeService();
	private static final LinePowerSupplyService POWER_SUPPLIES = new LinePowerSupplyService();
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
			new ResourceLocation("hibarirail", "display"), () -> VERSION, VERSION::equals, VERSION::equals);
	private static final DoorNumberService SERVICE = new DoorNumberService("hibarirail", new DoorNumberService.Transport() {
		@Override
		public void preview(ServerPlayer player, List<DoorNumberService.Entry> entries, boolean guangzhou) {
			//? if <1.20 {
			/*
			send(player, new DoorNumberPreview(player.getLevel().dimension().location(), entries, guangzhou));
			*/
			//? } else {
			send(player, new DoorNumberPreview(player.serverLevel().dimension().location(), entries, guangzhou));
			//? }
		}

		@Override
		public void sync(ServerPlayer player, List<DoorNumberService.Entry> entries) {
			//? if <1.20 {
			/*
			send(player, new DoorNumberResponse(player.getLevel().dimension().location(), entries));
			*/
			//? } else {
			send(player, new DoorNumberResponse(player.serverLevel().dimension().location(), entries));
			//? }
		}

		@Override
		public void result(ServerPlayer player, boolean success, int count) { send(player, new DoorNumberResult(success, count)); }
	});
	private static final DoorSettingsService SETTINGS = new DoorSettingsService();

	private ForgeDisplayNetwork() { }

	public static void register() {
		CHANNEL.registerMessage(0, StationSnapshot.class, StationSnapshot::encode,
				StationSnapshot::decode, StationSnapshot::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, DoorNumberQuery.class, DoorNumberQuery::encode,
				DoorNumberQuery::decode, DoorNumberQuery::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(2, DoorNumberResponse.class, DoorNumberResponse::encode,
				DoorNumberResponse::decode, DoorNumberResponse::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(3, DoorNumberPreview.class, DoorNumberPreview::encode,
				DoorNumberPreview::decode, DoorNumberPreview::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(4, DoorNumberApply.class, DoorNumberApply::encode,
				DoorNumberApply::decode, DoorNumberApply::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(5, DoorNumberResult.class, DoorNumberResult::encode,
				DoorNumberResult::decode, DoorNumberResult::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(6, StationRequest.class, StationRequest::encode,
				StationRequest::decode, StationRequest::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(7, PowerSupplyUpdate.class, PowerSupplyUpdate::encode,
				PowerSupplyUpdate::decode, PowerSupplyUpdate::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(8, StationCodeEdit.class, StationCodeEdit::write,
				StationCodeEdit::read, ForgeDisplayNetwork::updateCode, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(9, StationCodeEdit.Batch.class, StationCodeEdit.Batch::write,
				StationCodeEdit.Batch::read, ForgeDisplayNetwork::updateBatch, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(10, BranchEdit.class, BranchEdit::write,
				BranchEdit::read, ForgeDisplayNetwork::updateBranch, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(11, ExpressEdit.class, ExpressEdit::write,
				ExpressEdit::read, ForgeDisplayNetwork::updateExpress, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(12, DoorSettingsService.Open.class, DoorSettingsService.Open::write,
				DoorSettingsService.Open::read, (packet, supplier) -> {
			var context = supplier.get();
			context.enqueueWork(() -> DoorSettingsScreen.show(packet, edit -> CHANNEL.sendToServer(edit)));
			context.setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(13, DoorSettingsService.Edit.class, DoorSettingsService.Edit::write,
				DoorSettingsService.Edit::read, (packet, supplier) -> {
			var context = supplier.get();
			var player = context.getSender();
			if (player != null && SETTINGS.allow(player.getUUID())) context.enqueueWork(() -> SETTINGS.save(player, packet));
			context.setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void useTool(PlayerInteractEvent.RightClickBlock event) {
		//? if <1.19 {
		/*
		if (SETTINGS.interact(event.getPlayer(), event.getWorld(), event.getHand(), event.getPos(),
		*/
		//? } else {
		if (SETTINGS.interact(event.getEntity(), event.getLevel(), event.getHand(), event.getPos(),
		//? }
				(player, open) -> send(player, open))) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			event.setCanceled(true);
			return;
		}
		//? if <1.19 {
		/*
		if (!(event.getPlayer().getItemInHand(event.getHand()).getItem() instanceof DoorNumberToolItem)) return;
		if (event.getWorld().getBlockState(event.getPos()).getBlock() instanceof EmergencyDoorBlock) return;
		if (event.getPlayer() instanceof ServerPlayer player) SERVICE.select(player, event.getPos());
		*/
		//? } else {
		if (!(event.getEntity().getItemInHand(event.getHand()).getItem() instanceof DoorNumberToolItem)) return;
		if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof EmergencyDoorBlock) return;
		if (event.getEntity() instanceof ServerPlayer player) SERVICE.select(player, event.getPos());
		//? }
		event.setCancellationResult(InteractionResult.SUCCESS);
		event.setCanceled(true);
	}

	@SubscribeEvent
	public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		//? if <1.19 {
		/*
		if (event.getPlayer() instanceof ServerPlayer player) sendSnapshot(player);
		*/
		//? } else {
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
		//? }
	}

	@SubscribeEvent
	public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
		//? if <1.19 {
		/*
		SETTINGS.forget(event.getPlayer().getUUID());
		SERVICE.forget(event.getPlayer().getUUID());
		POWER_SUPPLIES.forget(event.getPlayer().getUUID());
		CODES.forget(event.getPlayer().getUUID());
		*/
		//? } else {
		SETTINGS.forget(event.getEntity().getUUID());
		SERVICE.forget(event.getEntity().getUUID());
		POWER_SUPPLIES.forget(event.getEntity().getUUID());
		CODES.forget(event.getEntity().getUUID());
		//? }
	}

	@SubscribeEvent
	//? if <1.18 {
	/*
	public static void stopped(FMLServerStoppedEvent event) {
	*/
	//? } else {
	public static void stopped(ServerStoppedEvent event) {
	//? }
		SETTINGS.clear();
		SERVICE.clear();
		POWER_SUPPLIES.clear();
		//? if <1.20 {
		/*
		ROUTE_EDITS.clear();
		*/
		//? }
		CODES.clear();
	}

	@SubscribeEvent
	public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		//? if <1.19 {
		/*
		SETTINGS.forget(event.getPlayer().getUUID());
		SERVICE.forget(event.getPlayer().getUUID());
		if (event.getPlayer() instanceof ServerPlayer player) sendSnapshot(player);
		*/
		//? } else {
		SETTINGS.forget(event.getEntity().getUUID());
		SERVICE.forget(event.getEntity().getUUID());
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
		//? }
	}

	@SubscribeEvent
	public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
		//? if <1.19 {
		/*
		SETTINGS.forget(event.getPlayer().getUUID());
		SERVICE.forget(event.getPlayer().getUUID());
		if (event.getPlayer() instanceof ServerPlayer player) sendSnapshot(player);
		*/
		//? } else {
		SETTINGS.forget(event.getEntity().getUUID());
		SERVICE.forget(event.getEntity().getUUID());
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
		//? }
	}

	@SubscribeEvent
	public static void endTick(TickEvent.ServerTickEvent event) {
		//? if <1.18 {
		/*
		if (event.phase != TickEvent.Phase.END) return;
		ROUTE_EDITS.flush();
		CODES.flush(net.minecraftforge.fmllegacy.server.ServerLifecycleHooks.getCurrentServer(), ForgeDisplayNetwork::sendSnapshot);
		*/
		//? } else if 1.18.2 {
		/*
		if (event.phase != TickEvent.Phase.END) return;
		ROUTE_EDITS.flush();
		CODES.flush(net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer(), ForgeDisplayNetwork::sendSnapshot);
		*/
		//? } else if 1.19.4 {
		/*
		if (event.phase != TickEvent.Phase.END) return;
		ROUTE_EDITS.flush();
		CODES.flush(event.getServer(), ForgeDisplayNetwork::sendSnapshot);
		*/
		//? } else {
		if (event.phase == TickEvent.Phase.END) CODES.flush(event.getServer(), ForgeDisplayNetwork::sendSnapshot);
		//? }
	}

	private static void sendSnapshot(ServerPlayer player) {
		//? if <1.20 {
		/*
		sendSnapshot(player, CODES.snapshot(player.getLevel()));
		*/
		//? } else {
		sendSnapshot(player, CODES.snapshot(player.serverLevel()));
		//? }
	}

	private static void sendSnapshot(ServerPlayer player, CompoundTag snapshot) {
		send(player, new StationSnapshot(snapshot));
	}

	public static void updateStationCode(boolean station, long id, int color, String value) {
		CHANNEL.sendToServer(new StationCodeEdit(station, id, color, value));
	}

	public static void updateStationBatch(long routeId, int color, Map<Long, String> changes) {
		if (changes.isEmpty() || changes.size() > StationCodeEdit.MAX_BATCH_ENTRIES) return;
		CHANNEL.sendToServer(new StationCodeEdit.Batch(routeId, color, Map.copyOf(changes)));
	}

	public static void updateBranch(BranchEdit edit) { CHANNEL.sendToServer(edit); }

	public static void updateExpress(ExpressEdit edit) { CHANNEL.sendToServer(edit); }

	private static void updateExpress(ExpressEdit edit, Supplier<NetworkEvent.Context> supplier) {
		NetworkEvent.Context context = supplier.get();
		ServerPlayer player = context.getSender();
		if (player != null && CODES.allowUpdate(player.getUUID())) {
			context.enqueueWork(() -> {
				if (!CODES.updateExpress(player, edit) && !player.isRemoved()) sendSnapshot(player);
			});
		}
		context.setPacketHandled(true);
	}

	private static void updateBranch(BranchEdit edit, Supplier<NetworkEvent.Context> supplier) {
		NetworkEvent.Context context = supplier.get();
		ServerPlayer player = context.getSender();
		if (player != null && CODES.allowBranch(player.getUUID())) {
			context.enqueueWork(() -> {
				if (!CODES.updateBranch(player, edit) && !player.isRemoved()) sendSnapshot(player);
			});
		}
		context.setPacketHandled(true);
	}

	private static void updateCode(StationCodeEdit edit, Supplier<NetworkEvent.Context> supplier) {
		final NetworkEvent.Context context = supplier.get();
		final ServerPlayer player = context.getSender();
		if (player != null && CODES.allowUpdate(player.getUUID())) {
			//? if <1.20 {
			/*
			context.enqueueWork(() -> ROUTE_EDITS.update(CODES, player, edit));
			*/
			//? } else {
			context.enqueueWork(() -> CODES.update(player, edit.station(), edit.id(), edit.color(), edit.value()));
			//? }
		}
		context.setPacketHandled(true);
	}

	private static void updateBatch(StationCodeEdit.Batch edit, Supplier<NetworkEvent.Context> supplier) {
		final NetworkEvent.Context context = supplier.get();
		final ServerPlayer player = context.getSender();
		if (player != null && CODES.allowBatch(player.getUUID())) {
			//? if <1.20 {
			/*
			context.enqueueWork(() -> ROUTE_EDITS.updateBatch(CODES, player, edit));
			*/
			//? } else {
			context.enqueueWork(() -> CODES.updateBatch(player, edit.routeId(), edit.color(), edit.changes()));
			//? }
		}
		context.setPacketHandled(true);
	}

	private static void send(ServerPlayer player, Object packet) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet); }

	public static void requestStationCodes() { CHANNEL.sendToServer(new StationRequest()); }

	public static void updatePowerSupply(long routeId, LinePowerSupply supply) {
		CHANNEL.sendToServer(new PowerSupplyUpdate(routeId, supply.id()));
	}

	public static void requestDoorNumbers(List<BlockPos> anchors) { CHANNEL.sendToServer(new DoorNumberQuery(List.copyOf(anchors))); }

	public static void applyDoorNumbers(String start, List<String> inside, List<String> outside) {
		CHANNEL.sendToServer(new DoorNumberApply(start, List.copyOf(inside), List.copyOf(outside)));
	}

	private static int readCount(FriendlyByteBuf buffer) {
		int count = buffer.readVarInt();
		if (count < 1 || count > DoorNumbering.MAX_GROUPS) throw new DecoderException("Invalid door-number count");
		return count;
	}

	private record StationSnapshot(CompoundTag data) {
		private static void encode(StationSnapshot packet, FriendlyByteBuf buffer) { buffer.writeNbt(packet.data); }
		private static StationSnapshot decode(FriendlyByteBuf buffer) { return new StationSnapshot(buffer.readNbt()); }
		private static void handle(StationSnapshot packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			context.enqueueWork(() -> ForgeClientPackets.stationSnapshot(packet.data));
			context.setPacketHandled(true);
		}
	}

	private record StationRequest() {
		private static void encode(StationRequest packet, FriendlyByteBuf buffer) { }
		private static StationRequest decode(FriendlyByteBuf buffer) { return new StationRequest(); }
		private static void handle(StationRequest packet, Supplier<NetworkEvent.Context> supplier) {
			final NetworkEvent.Context context = supplier.get();
			final ServerPlayer player = context.getSender();
			if (player != null && POWER_SUPPLIES.allowRequest(player.getUUID())) {
				context.enqueueWork(() -> { if (!player.isRemoved()) sendSnapshot(player); });
			}
			context.setPacketHandled(true);
		}
	}

	private record PowerSupplyUpdate(long routeId, String supplyId) {
		private static void encode(PowerSupplyUpdate packet, FriendlyByteBuf buffer) {
			buffer.writeLong(packet.routeId);
			buffer.writeUtf(packet.supplyId, LinePowerSupply.MAX_ID_LENGTH);
		}
		private static PowerSupplyUpdate decode(FriendlyByteBuf buffer) {
			return new PowerSupplyUpdate(buffer.readLong(), buffer.readUtf(LinePowerSupply.MAX_ID_LENGTH));
		}
		private static void handle(PowerSupplyUpdate packet, Supplier<NetworkEvent.Context> supplier) {
			final NetworkEvent.Context context = supplier.get();
			final ServerPlayer player = context.getSender();
			if (player != null && POWER_SUPPLIES.allowUpdate(player.getUUID())) {
				context.enqueueWork(() -> {
					if (POWER_SUPPLIES.update(player, packet.routeId, packet.supplyId)) {
						//? if <1.20 {
						/*
						CODES.markDirty(player.getLevel());
						*/
						//? } else {
						CODES.markDirty(player.serverLevel());
						//? }
					} else if (!player.isRemoved()) sendSnapshot(player);
				});
			}
			context.setPacketHandled(true);
		}
	}

	private record DoorNumberQuery(List<BlockPos> anchors) {
		private static void encode(DoorNumberQuery packet, FriendlyByteBuf buffer) {
			buffer.writeVarInt(packet.anchors.size());
			packet.anchors.forEach(buffer::writeBlockPos);
		}
		private static DoorNumberQuery decode(FriendlyByteBuf buffer) {
			int count = readCount(buffer);
			List<BlockPos> anchors = new ArrayList<>(count);
			for (int i = 0; i < count; i++) anchors.add(buffer.readBlockPos());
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

	private static List<DoorNumberService.Entry> readEntries(FriendlyByteBuf buffer, int count) {
		List<DoorNumberService.Entry> entries = new ArrayList<>(count);
		for (int i = 0; i < count; i++) entries.add(DoorNumberService.Entry.read(buffer));
		return List.copyOf(entries);
	}

	private record DoorNumberResponse(ResourceLocation dimension, List<DoorNumberService.Entry> entries) {
		private static void encode(DoorNumberResponse packet, FriendlyByteBuf buffer) {
			buffer.writeResourceLocation(packet.dimension);
			buffer.writeVarInt(packet.entries.size());
			for (var entry : packet.entries) entry.write(buffer);
		}
		private static DoorNumberResponse decode(FriendlyByteBuf buffer) {
			ResourceLocation dimension = buffer.readResourceLocation();
			return new DoorNumberResponse(dimension, readEntries(buffer, readCount(buffer)));
		}
		private static void handle(DoorNumberResponse packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			context.enqueueWork(() -> ForgeClientPackets.doorNumbers(packet.dimension, packet.entries));
			context.setPacketHandled(true);
		}
	}

	private record DoorNumberPreview(ResourceLocation dimension, List<DoorNumberService.Entry> entries, boolean guangzhou) {
		private static void encode(DoorNumberPreview packet, FriendlyByteBuf buffer) {
			buffer.writeResourceLocation(packet.dimension);
			buffer.writeVarInt(packet.entries.size());
			buffer.writeBoolean(packet.guangzhou);
			for (var entry : packet.entries) entry.write(buffer);
		}
		private static DoorNumberPreview decode(FriendlyByteBuf buffer) {
			ResourceLocation dimension = buffer.readResourceLocation();
			int count = readCount(buffer);
			boolean guangzhou = buffer.readBoolean();
			return new DoorNumberPreview(dimension, readEntries(buffer, count), guangzhou);
		}
		private static void handle(DoorNumberPreview packet, Supplier<NetworkEvent.Context> supplier) {
			NetworkEvent.Context context = supplier.get();
			context.enqueueWork(() -> ForgeClientPackets.preview(packet.dimension, packet.entries, packet.guangzhou));
			context.setPacketHandled(true);
		}
	}

	private record DoorNumberApply(String start, List<String> inside, List<String> outside) {
		private static void encode(DoorNumberApply packet, FriendlyByteBuf buffer) {
			buffer.writeUtf(packet.start, 24); buffer.writeVarInt(packet.inside.size());
			for (int i = 0; i < packet.inside.size(); i++) { buffer.writeUtf(packet.inside.get(i), 24); buffer.writeUtf(packet.outside.get(i), 24); }
		}
		private static DoorNumberApply decode(FriendlyByteBuf buffer) {
			String start = buffer.readUtf(24).trim();
			int count = readCount(buffer);
			List<String> inside = new ArrayList<>(count);
			List<String> outside = new ArrayList<>(count);
			for (int i = 0; i < count; i++) { inside.add(buffer.readUtf(24).trim()); outside.add(buffer.readUtf(24).trim()); }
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
			context.enqueueWork(() -> ForgeClientPackets.result(packet.success, packet.count));
			context.setPacketHandled(true);
		}
	}
}
