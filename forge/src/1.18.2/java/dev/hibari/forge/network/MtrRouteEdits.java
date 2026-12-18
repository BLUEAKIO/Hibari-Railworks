package dev.hibari.forge.network;

import dev.hibari.station.StationCodeEdit;
import dev.hibari.station.StationCodeService;
import mtr.data.RailwayData;
import mtr.data.Route;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Forge 40: MTR's route update and our edits can reach the server thread in different ticks. */
public final class MtrRouteEdits {
	private record Pending(ServerPlayer player, ServerLevel level, Route route, int color, int deadline, Runnable apply) { }
	private final List<Pending> waiting = new ArrayList<>();

	public void update(StationCodeService codes, ServerPlayer player, StationCodeEdit edit) {
		Runnable apply = () -> codes.update(player, edit.station(), edit.id(), edit.color(), edit.value());
		if (edit.station()) apply.run();
		else afterRecolor(player, edit.id(), edit.color(), apply);
	}

	public void updateBatch(StationCodeService codes, ServerPlayer player, StationCodeEdit.Batch edit) {
		afterRecolor(player, edit.routeId(), edit.color(), () -> codes.updateBatch(player, edit.routeId(), edit.color(), edit.changes()));
	}

	private void afterRecolor(ServerPlayer player, long id, int color, Runnable apply) {
		if (player.isRemoved() || RailwayData.hasNoPermission(player)) return;
		ServerLevel level = player.getLevel();
		RailwayData data = RailwayData.getInstance(level);
		if (data == null) return;
		Route route = data.routes.stream().filter(r -> r.id == id).findFirst().orElse(null);
		if (route == null) return;
		if (route.color == color) {
			if (!waiting.isEmpty()) flush();
			apply.run();
		} else {
			waiting.add(new Pending(player, level, route, color, level.getServer().getTickCount() + 2, apply));
		}
	}

	public void flush() {
		waiting.removeIf(edit -> {
			if (edit.player.isRemoved() || edit.player.getLevel() != edit.level || RailwayData.hasNoPermission(edit.player)) return true;
			int now = edit.level.getServer().getTickCount();
			if (now > edit.deadline) return true;
			if (edit.route.color != edit.color) return now == edit.deadline;
			// Reuse the normal service to validate the actual route, stations and permissions at write time.
			edit.apply.run();
			return true;
		});
	}

	public void clear() { waiting.clear(); }
}
