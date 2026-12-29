package dev.hibari.door.number;

import dev.hibari.door.EmergencyDoorBlock;
import dev.hibari.door.settings.DoorSettingsService;
import dev.hibari.HibariRailworksMod;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import java.util.ArrayList;
import java.util.List;

/** Fabric transport for the shared, server-authoritative door-number service. */
public final class DoorNumberNetworking {
	public static final ResourceLocation SETTINGS_OPEN = id("door_settings_open");
	public static final ResourceLocation SETTINGS_SAVE = id("door_settings_save");
	private static final DoorSettingsService SETTINGS = new DoorSettingsService();
	public static final ResourceLocation PREVIEW = id("door_number_preview");
	public static final ResourceLocation APPLY = id("door_number_apply");
	public static final ResourceLocation RESULT = id("door_number_result");
	public static final ResourceLocation QUERY = id("door_number_query_v2");
	public static final ResourceLocation SYNC = id("door_number_sync_v2");
	private static final DoorNumberService SERVICE = new DoorNumberService(HibariRailworksMod.MOD_ID, new DoorNumberService.Transport() {
		@Override
		public void preview(ServerPlayer player, List<DoorNumberService.Entry> entries, boolean guangzhou) {
			final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
			packet.writeVarInt(entries.size());
			packet.writeBoolean(guangzhou);
			for (var entry : entries) entry.write(packet);
			ServerPlayNetworking.send(player, PREVIEW, packet);
		}

		@Override
		public void sync(ServerPlayer player, List<DoorNumberService.Entry> entries) {
			if (!ServerPlayNetworking.canSend(player, SYNC)) return;
			final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
			//? if <1.20 {
			/*
			packet.writeResourceLocation(player.level.dimension().location());
			*/
			//? } else {
			packet.writeResourceLocation(player.level().dimension().location());
			//? }
			packet.writeVarInt(entries.size());
			for (var entry : entries) entry.write(packet);
			ServerPlayNetworking.send(player, SYNC, packet);
		}

		@Override
		public void result(ServerPlayer player, boolean success, int count) {
			final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
			packet.writeBoolean(success);
			packet.writeVarInt(count);
			ServerPlayNetworking.send(player, RESULT, packet);
		}
	});

	private DoorNumberNetworking() { }

	private static void forget(ServerPlayer player) {
		SERVICE.forget(player.getUUID());
		SETTINGS.forget(player.getUUID());
	}

	public static void register() {
		// YMTR consumes non-brush interactions before Item.useOn can run.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (SETTINGS.interact(player, level, hand, hit.getBlockPos(), (serverPlayer, open) -> {
				if (!ServerPlayNetworking.canSend(serverPlayer, SETTINGS_OPEN)) return;
				FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
				open.write(packet);
				ServerPlayNetworking.send(serverPlayer, SETTINGS_OPEN, packet);
			})) return InteractionResult.SUCCESS;
			if (!(player.getItemInHand(hand).getItem() instanceof DoorNumberToolItem)) return InteractionResult.PASS;
			if (level.getBlockState(hit.getBlockPos()).getBlock() instanceof EmergencyDoorBlock) return InteractionResult.PASS;
			if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) select(serverPlayer, hit.getBlockPos());
			return InteractionResult.SUCCESS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.player));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> forget(player));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> { SERVICE.clear(); SETTINGS.clear(); });
		ServerPlayNetworking.registerGlobalReceiver(SETTINGS_SAVE, (server, player, handler, packet, sender) -> {
			if (!SETTINGS.allow(player.getUUID())) return;
			var edit = DoorSettingsService.Edit.read(packet);
			server.execute(() -> SETTINGS.save(player, edit));
		});
		ServerPlayNetworking.registerGlobalReceiver(APPLY, (server, player, handler, packet, sender) -> {
			if (!SERVICE.allowApply(player.getUUID())) return;
			final String start = packet.readUtf(24).trim();
			final int count = packet.readVarInt();
			if (count < 1 || count > DoorNumbering.MAX_GROUPS) return;
			final List<String> inside = new ArrayList<>(count);
			final List<String> outside = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				inside.add(packet.readUtf(24).trim());
				outside.add(packet.readUtf(24).trim());
			}
			server.execute(() -> SERVICE.apply(player, start, List.copyOf(inside), List.copyOf(outside)));
		});
		ServerPlayNetworking.registerGlobalReceiver(QUERY, (server, player, handler, packet, sender) -> {
			final int count = packet.readVarInt();
			if (!SERVICE.allowQuery(player.getUUID(), count)) return;
			final List<BlockPos> anchors = new ArrayList<>(count);
			for (int i = 0; i < count; i++) anchors.add(packet.readBlockPos());
			server.execute(() -> SERVICE.query(player, anchors));
		});
	}

	public static void select(ServerPlayer player, BlockPos clicked) { SERVICE.select(player, clicked); }

	private static ResourceLocation id(String path) { return new ResourceLocation(HibariRailworksMod.MOD_ID, path); }
}
