package dev.hibari.door.number;

import dev.hibari.common.PacketRateLimiter;
import dev.hibari.door.GuangzhouPsdDoorBlock;
import mtr.data.RailwayData;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shared, server-authoritative selection and persistence. Loader code only transports packets. */
public final class DoorNumberService {
	public static final int MAX_SYNC_ENTRIES = 128;
	private final Map<UUID, Selection> SELECTIONS = new HashMap<>();
	private final PacketRateLimiter queries = new PacketRateLimiter(1024, 512);
	private final PacketRateLimiter applications = new PacketRateLimiter(2, 1);
	private final PacketRateLimiter selectionsLimit = new PacketRateLimiter(4, 2);
	private final String namespace;
	private final Transport transport;

	public DoorNumberService(String namespace, Transport transport) {
		this.namespace = namespace;
		this.transport = transport;
	}

	/** Called on the network thread, before allocating a server-thread task. */
	public boolean allowQuery(UUID player, int count) {
		return count > 0 && count <= MAX_SYNC_ENTRIES && queries.allow(player, count);
	}

	public boolean allowApply(UUID player) { return applications.allow(player, 1); }

	public void forget(UUID player) {
		SELECTIONS.remove(player);
		queries.remove(player);
		applications.remove(player);
		selectionsLimit.remove(player);
	}

	public void clear() {
		SELECTIONS.clear();
		queries.clear();
		applications.clear();
		selectionsLimit.clear();
	}

	public void query(ServerPlayer player, List<BlockPos> anchors) {
		if (player.isRemoved()) return;
		//? if <1.20 {
		/*
		ServerLevel level = player.getLevel();
		*/
		//? } else {
		ServerLevel level = player.serverLevel();
		//? }
		DoorNumbers numbers = DoorNumbers.get(level);
		var entries = anchors.stream().filter(pos -> level.hasChunkAt(pos)
				&& pos.distSqr(player.blockPosition()) <= 192 * 192
				&& pos.equals(DoorNumbering.anchor(level, pos)))
				.map(pos -> Entry.saved(numbers, pos)).toList();
		if (!entries.isEmpty()) transport.sync(player, entries);
	}

	public void select(ServerPlayer player, BlockPos clicked) {
		if (player.isRemoved() || !selectionsLimit.allow(player.getUUID(), 1)) return;
		if (RailwayData.hasNoPermission(player)) {
			message(player, "door_number_permission");
			return;
		}
		if (player.isShiftKeyDown()) {
			SELECTIONS.remove(player.getUUID());
			message(player, "door_number_reset");
			return;
		}
		//? if <1.20 {
		/*
		final ServerLevel level = player.getLevel();
		*/
		//? } else {
		final ServerLevel level = player.serverLevel();
		//? }
		final BlockPos anchor = DoorNumbering.anchor(level, clicked);
		if (anchor == null) {
			message(player, "door_number_not_door");
			return;
		}
		final Selection current = SELECTIONS.get(player.getUUID());
		if (current == null || current.preview != null || !current.dimension.equals(level.dimension())) {
			SELECTIONS.put(player.getUUID(), new Selection(level.dimension(), anchor, null, null));
			message(player, "door_number_first");
			return;
		}
		final List<BlockPos> groups = DoorNumbering.groups(level, current.first, anchor);
		if (groups.isEmpty()) {
			message(player, "door_number_invalid_range");
			return;
		}
		final DoorNumbers saved = DoorNumbers.get(level);
		List<Entry> original = groups.stream().map(pos -> Entry.saved(saved, pos)).toList();
		SELECTIONS.put(player.getUUID(), new Selection(level.dimension(), current.first, groups, original));
		transport.preview(player, original,
				level.getBlockState(groups.get(0)).getBlock() instanceof GuangzhouPsdDoorBlock);
	}

	public void apply(ServerPlayer player, String start, List<String> inside, List<String> outside) {
		final Selection selection = SELECTIONS.get(player.getUUID());
		//? if <1.20 {
		/*
		if (selection == null || selection.preview == null || !selection.dimension.equals(player.level.dimension())
		*/
		//? } else {
		if (selection == null || selection.preview == null || !selection.dimension.equals(player.level().dimension())
		//? }
				|| player.isRemoved() || RailwayData.hasNoPermission(player)
				|| !(player.getMainHandItem().getItem() instanceof DoorNumberToolItem
						|| player.getOffhandItem().getItem() instanceof DoorNumberToolItem)) {
			result(player, false, 0);
			return;
		}
		//? if <1.20 {
		/*
		final ServerLevel level = player.getLevel();
		*/
		//? } else {
		final ServerLevel level = player.serverLevel();
		//? }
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
		if (!numbers.matches(selection.original)) {
			SELECTIONS.remove(player.getUUID());
			result(player, false, 0);
			return;
		}
		try {
			var root = level.getServer().getWorldPath(LevelResource.ROOT);
			//? if <1.18 {
			/*
			var directory = DimensionType.getStorageFolder(level.dimension(), root.toFile()).toPath().resolve("data");
			*/
			//? } else {
			var directory = DimensionType.getStorageFolder(level.dimension(), root).resolve("data");
			//? }
			numbers.commit(directory, current, inside, outside);
		} catch (IOException | RuntimeException exception) {
			org.slf4j.LoggerFactory.getLogger(DoorNumberService.class).error("Could not confirm door-number save", exception);
			result(player, false, 0);
			return;
		}
		SELECTIONS.remove(player.getUUID());
		final List<Entry> updated = current.stream().map(pos -> Entry.saved(numbers, pos)).toList();
		for (final ServerPlayer watcher : level.players()) {
			var nearby = updated.stream().filter(entry -> entry.anchor().distSqr(watcher.blockPosition()) <= 192 * 192).toList();
			if (!nearby.isEmpty()) transport.sync(watcher, nearby);
		}
		result(player, true, current.size());
	}


	private void result(ServerPlayer player, boolean success, int count) { transport.result(player, success, count); }

	private void message(ServerPlayer player, String key) {
		//? if <1.19 {
		/*
		player.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent("message." + namespace + "." + key), true);
		*/
		//? } else {
		player.displayClientMessage(Component.translatable("message." + namespace + "." + key), true);
		//? }
	}

	public record Entry(BlockPos anchor, String inside, String outside) {
		private static Entry saved(DoorNumbers numbers, BlockPos pos) {
			return new Entry(pos, numbers.get(pos), numbers.getOutside(pos));
		}

		public void write(FriendlyByteBuf buffer) {
			buffer.writeBlockPos(anchor);
			buffer.writeUtf(inside, 24);
			buffer.writeUtf(outside, 24);
		}

		public static Entry read(FriendlyByteBuf buffer) {
			return new Entry(buffer.readBlockPos(), buffer.readUtf(24), buffer.readUtf(24));
		}
	}
	private record Selection(ResourceKey<Level> dimension, BlockPos first, List<BlockPos> preview, List<Entry> original) { }

	public interface Transport {
		void preview(ServerPlayer player, List<Entry> entries, boolean guangzhou);
		void sync(ServerPlayer player, List<Entry> entries);
		void result(ServerPlayer player, boolean success, int count);
	}
}
