package dev.hibari.door.number;

import dev.hibari.HibariRailworksMod;

import dev.hibari.door.GuangzhouPsdDoorBlock;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.PsdDoorBlock;

import io.netty.buffer.Unpooled;
import mtr.data.RailwayData;
import net.minecraft.SharedConstants;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;

import java.io.IOException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative selection, preview and batch save for door labels. */
public final class DoorNumberNetworking {
	public static final ResourceLocation PREVIEW = id("door_number_preview");
	public static final ResourceLocation APPLY = id("door_number_apply");
	public static final ResourceLocation RESULT = id("door_number_result");
	public static final ResourceLocation QUERY = id("door_number_query");
	public static final ResourceLocation SYNC = id("door_number_sync");
	private static final int MAX_SYNC_ENTRIES = 128;
	private static final Map<UUID, Selection> SELECTIONS = new HashMap<>();

	private DoorNumberNetworking() {
	}

	public static void register() {
		// YMTR doors return FAIL for non-brush items, before Item.useOn can run.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!player.getItemInHand(hand).is(HibariRailworksFacilities.DOOR_NUMBER_TOOL)) return InteractionResult.PASS;
			if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) select(serverPlayer, hit.getBlockPos());
			return InteractionResult.SUCCESS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SELECTIONS.remove(handler.player.getUUID()));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> SELECTIONS.remove(player.getUUID()));
		ServerPlayNetworking.registerGlobalReceiver(APPLY, (server, player, handler, packet, sender) -> {
			final String start = packet.readUtf(24).trim();
			final int count = packet.readVarInt();
			if (count < 1 || count > DoorNumbering.MAX_GROUPS) return;
			final List<String> inside = new java.util.ArrayList<>(count);
			final List<String> outside = new java.util.ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				inside.add(packet.readUtf(24).trim());
				outside.add(packet.readUtf(24).trim());
			}
			server.execute(() -> apply(player, start, List.copyOf(inside), List.copyOf(outside)));
		});
		ServerPlayNetworking.registerGlobalReceiver(QUERY, (server, player, handler, packet, sender) -> {
			final int count = packet.readVarInt();
			if (count < 1 || count > MAX_SYNC_ENTRIES) return;
			final List<BlockPos> anchors = new java.util.ArrayList<>(count);
			for (int i = 0; i < count; i++) anchors.add(packet.readBlockPos());
			server.execute(() -> {
				final ServerLevel level = player.serverLevel();
				final DoorNumbers numbers = DoorNumbers.get(level);
				final List<String> labels = new java.util.ArrayList<>(anchors.size());
				for (final BlockPos anchor : anchors) {
					labels.add(level.hasChunkAt(anchor) && anchor.distSqr(player.blockPosition()) <= 192 * 192
							&& DoorNumbering.anchor(level, anchor) != null ? numbers.get(anchor) : "");
				}
				sync(player, anchors, labels);
			});
		});
	}

	public static void select(ServerPlayer player, BlockPos clicked) {
		if (RailwayData.hasNoPermission(player)) {
			message(player, "door_number_permission");
			return;
		}
		if (player.isShiftKeyDown()) {
			SELECTIONS.remove(player.getUUID());
			message(player, "door_number_reset");
			return;
		}
		final ServerLevel level = player.serverLevel();
		final BlockPos anchor = DoorNumbering.anchor(level, clicked);
		if (anchor == null) {
			message(player, "door_number_not_door");
			return;
		}
		final Selection current = SELECTIONS.get(player.getUUID());
		if (current == null || current.preview != null || !current.dimension.equals(level.dimension())) {
			SELECTIONS.put(player.getUUID(), new Selection(level.dimension(), anchor, null));
			message(player, "door_number_first");
			return;
		}
		final List<BlockPos> groups = DoorNumbering.groups(level, current.first, anchor);
		if (groups.isEmpty()) {
			message(player, "door_number_invalid_range");
			return;
		}
		SELECTIONS.put(player.getUUID(), new Selection(level.dimension(), current.first, groups));
		final DoorNumbers saved = DoorNumbers.get(level);
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeVarInt(groups.size());
		packet.writeBoolean(level.getBlockState(groups.get(0)).getBlock() instanceof GuangzhouPsdDoorBlock);
		for (final BlockPos pos : groups) {
			packet.writeBlockPos(pos);
			packet.writeUtf(saved.get(pos), 24);
			packet.writeUtf(saved.getOutside(pos), 24);
		}
		ServerPlayNetworking.send(player, PREVIEW, packet);
	}

	private static void apply(ServerPlayer player, String start, List<String> inside, List<String> outside) {
		final Selection selection = SELECTIONS.get(player.getUUID());
		if (selection == null || selection.preview == null || !selection.dimension.equals(player.level().dimension())
				|| RailwayData.hasNoPermission(player)
				|| !(player.getMainHandItem().is(HibariRailworksFacilities.DOOR_NUMBER_TOOL)
				|| player.getOffhandItem().is(HibariRailworksFacilities.DOOR_NUMBER_TOOL))) {
			result(player, false, 0);
			return;
		}
		final ServerLevel level = player.serverLevel();
		final List<BlockPos> current = DoorNumbering.groups(level, selection.first,
				selection.preview.get(selection.preview.size() - 1));
		if (!current.equals(selection.preview) || DoorNumbering.labels(start, current.size()).isEmpty()
				|| inside.size() != current.size() || outside.size() != current.size()) {
			result(player, false, 0);
			return;
		}
		for (int i = 0; i < current.size(); i++) {
			if (!DoorNumbering.validLabel(inside.get(i), false)
					|| !DoorNumbering.validLabel(outside.get(i), true)) {
				result(player, false, 0);
				return;
			}
		}
		final DoorNumbers numbers = DoorNumbers.get(level);
		numbers.setBatchCodes(current, inside, outside);
		level.getDataStorage().save();
		try {
			final var disk = level.getDataStorage().readTagFromDisk(DoorNumbers.DATA_NAME,
					SharedConstants.getCurrentVersion().getDataVersion().getVersion());
			if (disk == null) throw new IOException("Door-number data file is missing after save");
			final var entries = disk.getCompound("data").getCompound("numbers");
			final var outsideEntries = disk.getCompound("data").getCompound("outside_numbers");
			for (int i = 0; i < current.size(); i++) {
				final String key = Long.toString(current.get(i).asLong());
				if (!inside.get(i).equals(entries.getString(key))
						|| !outside.get(i).equals(outsideEntries.getString(key))) {
					throw new IOException("Door-number data differs from the saved preview");
				}
			}
		} catch (IOException | RuntimeException exception) {
			numbers.setDirty();
			HibariRailworksMod.LOGGER.error("Could not confirm door-number save", exception);
			result(player, false, 0);
			return;
		}
		SELECTIONS.remove(player.getUUID());
		for (final ServerPlayer watcher : level.players()) sync(watcher, current, inside);
		result(player, true, current.size());
	}

	private static void sync(ServerPlayer player, List<BlockPos> anchors, List<String> labels) {
		if (!ServerPlayNetworking.canSend(player, SYNC)) return;
		for (int start = 0; start < anchors.size(); start += MAX_SYNC_ENTRIES) {
			final int end = Math.min(start + MAX_SYNC_ENTRIES, anchors.size());
			final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
			packet.writeResourceLocation(player.level().dimension().location());
			packet.writeVarInt(end - start);
			for (int i = start; i < end; i++) {
				packet.writeBlockPos(anchors.get(i));
				packet.writeUtf(labels.get(i), 24);
			}
			ServerPlayNetworking.send(player, SYNC, packet);
		}
	}

	private static void result(ServerPlayer player, boolean success, int count) {
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeBoolean(success);
		packet.writeVarInt(count);
		ServerPlayNetworking.send(player, RESULT, packet);
	}

	private static void message(ServerPlayer player, String key) {
		player.displayClientMessage(Component.translatable("message.hibarirail." + key), true);
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation(HibariRailworksMod.MOD_ID, path);
	}

	private record Selection(ResourceKey<Level> dimension, BlockPos first, List<BlockPos> preview) {
	}
}
