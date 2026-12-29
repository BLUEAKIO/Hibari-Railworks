package dev.hibari.station;

import dev.hibari.common.PacketRateLimiter;
import mtr.data.RailwayData;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Both loaders validate edits against the live route and YMTR editing permission. */
public final class LinePowerSupplyService {
	private final PacketRateLimiter requests = new PacketRateLimiter(2, 1);
	private final PacketRateLimiter updates = new PacketRateLimiter(8, 4);

	public boolean allowRequest(UUID player) { return requests.allow(player, 1); }
	public boolean allowUpdate(UUID player) { return updates.allow(player, 1); }

	/** Must run on the server thread, after allowUpdate on the network thread. */
	public boolean update(ServerPlayer player, long routeId, String supplyId) {
		final LinePowerSupply supply = LinePowerSupply.byId(supplyId).orElse(null);
		if (supply == null || player.isRemoved() || RailwayData.hasNoPermission(player)) return false;
		//? if <1.20 {
		/*
		final RailwayData railway = RailwayData.getInstance(player.getLevel());
		*/
		//? } else {
		final RailwayData railway = RailwayData.getInstance(player.serverLevel());
		//? }
		if (railway == null || railway.routes.stream().noneMatch(route -> route.id == routeId)) return false;
		//? if <1.20 {
		/*
		StationCodes.get(player.getLevel()).setPowerSupply(routeId, supply);
		*/
		//? } else {
		StationCodes.get(player.serverLevel()).setPowerSupply(routeId, supply);
		//? }
		return true;
	}

	public void forget(UUID player) {
		requests.remove(player);
		updates.remove(player);
	}

	public void clear() {
		requests.clear();
		updates.clear();
	}
}
