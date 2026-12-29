package dev.hibari.forge.network;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.BranchEdit;
import dev.hibari.station.ExpressEdit;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.LinePowerSupplyService;
import dev.hibari.station.StationCodeEdit;
import dev.hibari.station.StationCodeService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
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

import java.util.Optional;
import java.util.function.Supplier;

/** Forge transport for MTR 4 station codes and line metadata. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeStationCodeNetwork {
	private static final StationCodeService CODES = new StationCodeService();
	private static final LinePowerSupplyService POWER_SUPPLIES = new LinePowerSupplyService();
	private static SimpleChannel CHANNEL;

	private ForgeStationCodeNetwork() { }

	public static void register(SimpleChannel transport) {
		CHANNEL = transport;
		CHANNEL.registerMessage(0, StationSnapshot.class, StationSnapshot::encode,
				StationSnapshot::decode, StationSnapshot::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, StationRequest.class, StationRequest::encode,
				StationRequest::decode, StationRequest::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(2, PowerSupplyUpdate.class, PowerSupplyUpdate::encode,
				PowerSupplyUpdate::decode, PowerSupplyUpdate::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, StationCodeEdit.class, StationCodeEdit::write,
				StationCodeEdit::read, ForgeStationCodeNetwork::updateCode, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(4, StationCodeEdit.Batch.class, StationCodeEdit.Batch::write,
				StationCodeEdit.Batch::read, ForgeStationCodeNetwork::updateBatch, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(5, BranchEdit.class, BranchEdit::write,
				BranchEdit::read, ForgeStationCodeNetwork::updateBranch, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(6, ExpressEdit.class, ExpressEdit::write,
				ExpressEdit::read, ForgeStationCodeNetwork::updateExpress, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(7, ColorMigration.class, ColorMigration::encode,
				ColorMigration::decode, ForgeStationCodeNetwork::migrateColor, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	@SubscribeEvent
	public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
	}

	@SubscribeEvent
	public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
		POWER_SUPPLIES.forget(event.getEntity().getUUID());
		CODES.forget(event.getEntity().getUUID());
	}

	@SubscribeEvent
	public static void stopped(ServerStoppedEvent event) {
		POWER_SUPPLIES.clear();
		CODES.clear();
	}

	@SubscribeEvent
	public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
	}

	@SubscribeEvent
	public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
	}

	@SubscribeEvent
	public static void endTick(TickEvent.ServerTickEvent event) {
		if (event.phase == TickEvent.Phase.END) CODES.flush(event.getServer(), ForgeStationCodeNetwork::sendSnapshot);
	}

	private static void sendSnapshot(ServerPlayer player) {
		sendSnapshot(player, CODES.snapshot(player.serverLevel()));
	}

	private static void sendSnapshot(ServerPlayer player, CompoundTag snapshot) {
		send(player, new StationSnapshot(snapshot));
	}

	public static void updateStationCode(boolean station, long id, int color, String value) {
		CHANNEL.sendToServer(new StationCodeEdit(station, id, color, value));
	}

	public static void updateStationBatch(long routeId, int color, java.util.Map<Long, String> changes) {
		if (changes.isEmpty() || changes.size() > StationCodeEdit.MAX_BATCH_ENTRIES) return;
		CHANNEL.sendToServer(new StationCodeEdit.Batch(routeId, color, java.util.Map.copyOf(changes)));
	}

	public static void updateExpress(ExpressEdit edit) { CHANNEL.sendToServer(edit); }

	private static void updateExpress(ExpressEdit edit, Supplier<NetworkEvent.Context> supplier) {
		final NetworkEvent.Context context = supplier.get();
		final ServerPlayer player = context.getSender();
		if (player != null && CODES.allowUpdate(player.getUUID())) {
			context.enqueueWork(() -> {
				if (!CODES.updateExpress(player, edit) && !player.isRemoved()) sendSnapshot(player);
			});
		}
		context.setPacketHandled(true);
	}

	public static void updateBranch(BranchEdit edit) { CHANNEL.sendToServer(edit); }

	private static void updateBranch(BranchEdit edit, Supplier<NetworkEvent.Context> supplier) {
		final NetworkEvent.Context context = supplier.get();
		final ServerPlayer player = context.getSender();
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
			context.enqueueWork(() -> CODES.update(player, edit.station(), edit.id(), edit.color(), edit.value()));
		}
		context.setPacketHandled(true);
	}

	private static void updateBatch(StationCodeEdit.Batch edit, Supplier<NetworkEvent.Context> supplier) {
		final NetworkEvent.Context context = supplier.get();
		final ServerPlayer player = context.getSender();
		if (player != null && CODES.allowBatch(player.getUUID())) {
			context.enqueueWork(() -> CODES.updateBatch(player, edit.routeId(), edit.color(), edit.changes()));
		}
		context.setPacketHandled(true);
	}

	private static void migrateColor(ColorMigration edit, Supplier<NetworkEvent.Context> supplier) {
		final NetworkEvent.Context context = supplier.get();
		final ServerPlayer player = context.getSender();
		if (player != null && CODES.allowUpdate(player.getUUID())) {
			context.enqueueWork(() -> CODES.migrateColor(player, edit.oldColor(), edit.newColor()));
		}
		context.setPacketHandled(true);
	}

	private static void send(ServerPlayer player, Object packet) {
		//? if >=1.20.4 {
		/*
		CHANNEL.send(PacketDistributor.PLAYER.with(player), packet);
		*/
		//? } else {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
		//? }
	}

	public static void requestStationCodes() { CHANNEL.sendToServer(new StationRequest()); }

	public static void migrateColor(int oldColor, int newColor) {
		CHANNEL.sendToServer(new ColorMigration(oldColor, newColor));
	}

	public static void updatePowerSupply(long routeId, LinePowerSupply supply) {
		CHANNEL.sendToServer(new PowerSupplyUpdate(routeId, supply.id()));
	}

	private record StationSnapshot(CompoundTag data) {
		private static void encode(StationSnapshot packet, FriendlyByteBuf buffer) { buffer.writeNbt(packet.data); }
		private static StationSnapshot decode(FriendlyByteBuf buffer) { return new StationSnapshot(buffer.readNbt()); }
		private static void handle(StationSnapshot packet, Supplier<NetworkEvent.Context> supplier) {
			final NetworkEvent.Context context = supplier.get();
			context.enqueueWork(() -> StationCodeClient.apply(packet.data));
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
						CODES.markDirty(player.serverLevel());
					} else if (!player.isRemoved()) sendSnapshot(player);
				});
			}
			context.setPacketHandled(true);
		}
	}

	private record ColorMigration(int oldColor, int newColor) {
		private static void encode(ColorMigration packet, FriendlyByteBuf buffer) {
			buffer.writeInt(packet.oldColor);
			buffer.writeInt(packet.newColor);
		}
		private static ColorMigration decode(FriendlyByteBuf buffer) {
			return new ColorMigration(buffer.readInt(), buffer.readInt());
		}
	}
}
