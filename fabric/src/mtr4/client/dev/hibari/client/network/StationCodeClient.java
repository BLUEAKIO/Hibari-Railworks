package dev.hibari.client.network;

import dev.hibari.client.render.TransitCoverRenderer;
import dev.hibari.station.BranchEdit;
import dev.hibari.station.ExpressEdit;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.StationCodeEdit;
import dev.hibari.station.StationCodeNetworking;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Map;

public final class StationCodeClient {
	private static final StationCodeSnapshot CODES = new StationCodeSnapshot();

	public static StationCodeSnapshot codes() { return CODES; }

	private StationCodeClient() { }

	public static void register() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
		ClientPlayNetworking.registerGlobalReceiver(StationCodeNetworking.SNAPSHOT, (client, handler, packet, responseSender) -> {
			final CompoundTag snapshot = packet.readNbt();
			client.execute(() -> apply(snapshot));
		});
	}

	public static void request() {
		if (ClientPlayNetworking.canSend(StationCodeNetworking.REQUEST)) {
			ClientPlayNetworking.send(StationCodeNetworking.REQUEST, new FriendlyByteBuf(Unpooled.buffer()));
		}
	}

	public static void update(boolean station, long id, int color, String value) {
		if (!ClientPlayNetworking.canSend(StationCodeNetworking.UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		new StationCodeEdit(station, id, color, value).write(packet);
		ClientPlayNetworking.send(StationCodeNetworking.UPDATE, packet);
	}

	public static void updateStationBatch(long routeId, int color, Map<Long, String> changes) {
		if (changes.isEmpty() || changes.size() > StationCodeEdit.MAX_BATCH_ENTRIES
				|| !ClientPlayNetworking.canSend(StationCodeNetworking.BATCH_UPDATE)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		new StationCodeEdit.Batch(routeId, color, changes).write(packet);
		ClientPlayNetworking.send(StationCodeNetworking.BATCH_UPDATE, packet);
	}

	public static void migrateColor(int oldColor, int newColor) {
		if (oldColor == newColor || !CODES.isReady()
				|| !ClientPlayNetworking.canSend(StationCodeNetworking.COLOR_MIGRATION)) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeInt(oldColor);
		packet.writeInt(newColor);
		ClientPlayNetworking.send(StationCodeNetworking.COLOR_MIGRATION, packet);
	}

	public static String lineCode(int color) {
		return CODES.lineCode(color);
	}

	public static LinePowerSupply powerSupply(long routeId) {
		return CODES.powerSupply(routeId);
	}

	public static boolean canEditExpress() {
		return CODES.isReady() && ClientPlayNetworking.canSend(StationCodeNetworking.EXPRESS_UPDATE);
	}

	public static void updateExpress(ExpressEdit edit) {
		if (!canEditExpress()) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		edit.write(packet);
		ClientPlayNetworking.send(StationCodeNetworking.EXPRESS_UPDATE, packet);
	}

	public static boolean canEditBranch() {
		return CODES.isReady() && ClientPlayNetworking.canSend(StationCodeNetworking.BRANCH_UPDATE);
	}

	public static void updateBranch(BranchEdit edit) {
		if (!canEditBranch()) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		edit.write(packet);
		ClientPlayNetworking.send(StationCodeNetworking.BRANCH_UPDATE, packet);
	}

	public static boolean canEditPowerSupply() {
		return CODES.isReady() && ClientPlayNetworking.canSend(StationCodeNetworking.POWER_SUPPLY_UPDATE);
	}

	public static void updatePowerSupply(long routeId, LinePowerSupply supply) {
		if (!canEditPowerSupply()) return;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeLong(routeId);
		packet.writeUtf(supply.id(), LinePowerSupply.MAX_ID_LENGTH);
		ClientPlayNetworking.send(StationCodeNetworking.POWER_SUPPLY_UPDATE, packet);
	}

	public static boolean isReady() { return CODES.isReady(); }
	public static int revision() { return CODES.revision(); }
	public static String stationNumber(long stationId, int color) { return CODES.stationNumber(stationId, color); }

	private static void clear() {
		CODES.apply(null);
		TransitCoverRenderer.disconnect();
	}

	public static void apply(CompoundTag snapshot) { CODES.apply(snapshot); }
}
