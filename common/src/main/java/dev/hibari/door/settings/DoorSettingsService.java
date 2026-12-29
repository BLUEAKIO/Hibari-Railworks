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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class DoorSettingsService {
	public record Open(int token, ResourceLocation dimension, BlockPos pos, boolean byDefault, DoorSettings settings, int count, boolean mixed) {
		public void write(FriendlyByteBuf buffer) {
			buffer.writeVarInt(token).writeResourceLocation(dimension);
			buffer.writeBlockPos(pos);
			buffer.writeBoolean(byDefault);
			buffer.writeVarInt(count);
			buffer.writeBoolean(mixed);
			settings.write(buffer);
		}

		public static Open read(FriendlyByteBuf buffer) {
			int token = buffer.readVarInt();
			ResourceLocation dimension = buffer.readResourceLocation();
			BlockPos pos = buffer.readBlockPos();
			boolean byDefault = buffer.readBoolean();
			int count = buffer.readVarInt();
			boolean mixed = buffer.readBoolean();
			return new Open(token, dimension, pos, byDefault, DoorSettings.read(buffer), count, mixed);
		}
	}

	public record Edit(int token, DoorSettings settings) {
		public void write(FriendlyByteBuf buffer) {
			buffer.writeVarInt(token);
			settings.write(buffer);
		}

		public static Edit read(FriendlyByteBuf buffer) { return new Edit(buffer.readVarInt(), DoorSettings.read(buffer)); }
	}

	private record Session(Open open, InteractionHand hand, DoorAssembly.Group group, long expires) { }
	private final Map<UUID, Session> sessions = new HashMap<>();
	private final PacketRateLimiter edits = new PacketRateLimiter(4, 2);
	private int nextToken;

	public boolean interact(Player player, Level level, InteractionHand hand, BlockPos pos, BiConsumer<ServerPlayer, Open> send) {
		if (!(player.getItemInHand(hand).getItem() instanceof UtilityKeyItem)) return false;
		if (level.isClientSide) return DoorAssembly.mayOpen(level, pos);
		DoorAssembly.Group group = DoorAssembly.at(level, pos);
		if (group == null) return false;
		if (player instanceof ServerPlayer serverPlayer) {
			if (!canEdit(serverPlayer, pos, hand) || !canEditGroup(serverPlayer, group)) {
				//? if <1.19 {
				/*
				serverPlayer.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_settings.denied"), true);
				*/
				//? } else {
				serverPlayer.displayClientMessage(Component.translatable("gui.hibarirail.door_settings.denied"), true);
				//? }
				return true;
			}
			Open open = new Open(++nextToken, level.dimension().location(), pos.immutable(),
					group.byDefault(), group.settings(), group.doors().size(), group.mixed());
			sessions.put(player.getUUID(), new Session(open, hand, group, level.getGameTime() + 6000));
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
		//? if <1.20 {
		/*
		var level = player.getLevel();
		*/
		//? } else {
		var level = player.serverLevel();
		//? }
		boolean valid = level.getGameTime() <= session.expires && level.dimension().location().equals(open.dimension)
				&& canEdit(player, open.pos, session.hand)
				&& canEditGroup(player, session.group)
				&& session.group.unchanged(DoorAssembly.at(level, open.pos));
		if (valid) session.group.apply(edit.settings);
		//? if <1.19 {
		/*
		player.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent(valid ? "gui.hibarirail.door_settings.saved" : "gui.hibarirail.door_settings.expired"), true);
		*/
		//? } else {
		player.displayClientMessage(Component.translatable(valid ? "gui.hibarirail.door_settings.saved" : "gui.hibarirail.door_settings.expired"), true);
		//? }
	}

	private static boolean canEdit(ServerPlayer player, BlockPos pos, InteractionHand hand) {
		return !player.isRemoved() && player.isAlive() && player.getItemInHand(hand).getItem() instanceof UtilityKeyItem
				//? if <1.18 {
				/*
				&& net.minecraft.world.phys.Vec3.atCenterOf(pos).distanceToSqr(player.getEyePosition()) <= 64 && player.getLevel().mayInteract(player, pos)
				*/
				//? } else if >=1.18 && <1.20 {
				/*
				&& pos.distToCenterSqr(player.getEyePosition()) <= 64 && player.getLevel().mayInteract(player, pos)
				*/
				//? } else {
				&& pos.distToCenterSqr(player.getEyePosition()) <= 64 && player.serverLevel().mayInteract(player, pos)
				//? }
				&& DoorNumbering.canEdit(player);
	}

	private static boolean canEditGroup(ServerPlayer player, DoorAssembly.Group group) {
		//? if <1.20 {
		/*
		return group.doors().stream().allMatch(door -> player.getLevel().mayInteract(player, door.anchor()));
		*/
		//? } else {
		return group.doors().stream().allMatch(door -> player.serverLevel().mayInteract(player, door.anchor()));
		//? }
	}

	public void forget(UUID player) { sessions.remove(player); edits.remove(player); }
	public void clear() { sessions.clear(); edits.clear(); }
}
