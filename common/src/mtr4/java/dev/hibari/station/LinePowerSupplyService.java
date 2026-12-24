package dev.hibari.station;

import dev.hibari.common.PacketRateLimiter;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** MTR 4 keeps the same saved power-supply metadata as YMTR; route-id validation happens on the client. */
public final class LinePowerSupplyService {
	private final PacketRateLimiter requests = new PacketRateLimiter(2, 1);
	private final PacketRateLimiter updates = new PacketRateLimiter(8, 4);

	public boolean allowRequest(UUID player) { return requests.allow(player, 1); }
	public boolean allowUpdate(UUID player) { return updates.allow(player, 1); }

	public boolean update(ServerPlayer player, long routeId, String supplyId) {
		final LinePowerSupply supply = LinePowerSupply.byId(supplyId).orElse(null);
		if (supply == null || !StationCodeService.canEdit(player)) return false;
		if (TransitServerData.data(player.serverLevel()) != null
				&& !StationCodeService.routeExists(player.serverLevel(), routeId)) return false;
		StationCodes.get(player.serverLevel()).setPowerSupply(routeId, supply);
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
