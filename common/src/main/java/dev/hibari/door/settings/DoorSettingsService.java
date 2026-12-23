package dev.hibari.door.settings;

import dev.hibari.common.PacketRateLimiter;
import dev.hibari.door.number.DoorNumbering;
import dev.hibari.item.UtilityKeyItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class DoorSettingsService {
	public record Open(int token, ResourceLocation dimension, BlockPos pos, boolean byDefault, DoorSettings settings) {
		public void write(FriendlyByteBuf buffer) {
			buffer.writeVarInt(token).writeResourceLocation(dimension);
			buffer.writeBlockPos(pos).writeBoolean(byDefault);
			settings.write(buffer);
		}

		public static Open read(FriendlyByteBuf buffer) {
			return new Open(buffer.readVarInt(), buffer.readResourceLocation(), buffer.readBlockPos(), buffer.readBoolean(), DoorSettings.read(buffer));
		}
	}

	public record Edit(int token, DoorSettings settings) {
		public void write(FriendlyByteBuf buffer) {
			buffer.writeVarInt(token);
			settings.write(buffer);
		}

		public static Edit read(FriendlyByteBuf buffer) { return new Edit(buffer.readVarInt(), DoorSettings.read(buffer)); }
	}

	private record Session(Open open, InteractionHand hand, WeakReference<DoorSettings.Target> target, long expires) { }
	private final Map<UUID, Session> sessions = new HashMap<>();
	private final PacketRateLimiter edits = new PacketRateLimiter(4, 2);
	private int nextToken;

	public boolean interact(Player player, Level level, InteractionHand hand, BlockPos pos, BiConsumer<ServerPlayer, Open> send) {
		if (!(player.getItemInHand(hand).getItem() instanceof UtilityKeyItem)) return false;
		DoorSettings.Target target = DoorPair.clicked(level, pos);
		if (target == null) return false;
		if (player instanceof ServerPlayer serverPlayer) {
			if (!canEdit(serverPlayer, pos, hand)) {
				serverPlayer.displayClientMessage(Component.translatable("gui.hibarirail.door_settings.denied"), true);
				return true;
			}
			Open open = new Open(++nextToken, level.dimension().location(), pos.immutable(), target.warningByDefault(), target.settings());
			sessions.put(player.getUUID(), new Session(open, hand, new WeakReference<>(target), level.getGameTime() + 6000));
			send.accept(serverPlayer, open);
		}
		return true;
	}

	public boolean allow(UUID player) { return edits.allow(player, 1); }

	public void save(ServerPlayer player, Edit edit) {
		Session session = sessions.get(player.getUUID());
		if (session == null || session.open.token != edit.token) return;
		sessions.remove(player.getUUID());
		Open open = session.open;
		var level = player.serverLevel();
		DoorSettings.Target target = session.target.get();
		boolean valid = target != null && level.getGameTime() <= session.expires && level.dimension().location().equals(open.dimension)
				&& canEdit(player, open.pos, session.hand) && DoorPair.clicked(level, open.pos) == target && target.settings().equals(open.settings);
		if (valid) target.setSettings(edit.settings);
		player.displayClientMessage(Component.translatable(valid ? "gui.hibarirail.door_settings.saved" : "gui.hibarirail.door_settings.expired"), true);
	}

	private static boolean canEdit(ServerPlayer player, BlockPos pos, InteractionHand hand) {
		return !player.isRemoved() && player.isAlive() && player.getItemInHand(hand).getItem() instanceof UtilityKeyItem
				&& pos.distToCenterSqr(player.getEyePosition()) <= 64 && player.serverLevel().mayInteract(player, pos)
				&& DoorNumbering.canEdit(player);
	}

	public void forget(UUID player) { sessions.remove(player); edits.remove(player); }
	public void clear() { sessions.clear(); edits.clear(); }
}
