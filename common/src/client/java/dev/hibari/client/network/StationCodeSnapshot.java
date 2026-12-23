package dev.hibari.client.network;

import dev.hibari.station.BranchTopology;
import dev.hibari.station.StationCodes;
import dev.hibari.station.LinePowerSupply;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Client-thread mirror. Receipt of an authoritative reply and a change of content are distinct. */
public final class StationCodeSnapshot {
	private Map<Integer, String> lines = Map.of();
	private Map<Long, Map<Integer, String>> stations = Map.of();
	private Map<Long, LinePowerSupply> supplies = Map.of();
	private Map<BranchTopology.Key, Long> branches = Map.of();
	private int branchRevision;
	private Set<Long> expressRoutes = Set.of();
	private int expressRevision;
	private int revision, lineRevision, stationRevision, powerRevision, receipt;
	private boolean ready;

	public boolean isReady() { return ready; }
	public int revision() { return revision; }
	public int lineRevision() { return lineRevision; }
	public int stationRevision() { return stationRevision; }
	public int powerRevision() { return powerRevision; }
	public int branchRevision() { return branchRevision; }
	public int expressRevision() { return expressRevision; }
	public boolean isExpress(long routeId) { return expressRoutes.contains(routeId); }
	public Long mainArm(BranchTopology.Key key) { return branches.get(key); }
	public int receipt() { return receipt; }

	public String lineCode(int color) { return lines.getOrDefault(color, ""); }

	public String stationNumber(long stationId, int color) {
		return stations.getOrDefault(stationId, Map.of()).getOrDefault(color, "");
	}

	public LinePowerSupply powerSupply(long routeId) {
		return supplies.getOrDefault(routeId, LinePowerSupply.DEFAULT);
	}

	void apply(CompoundTag snapshot) {
		Map<Integer, String> newLines = snapshot == null ? Map.of() : codes(snapshot.getCompound("lines"));
		Map<Long, Map<Integer, String>> newStations = new HashMap<>();
		Map<Long, LinePowerSupply> newSupplies = new HashMap<>();
		Set<Long> newExpress = new HashSet<>();
		if (snapshot != null) {
			for (long id : snapshot.getLongArray("express_routes")) newExpress.add(id);
			CompoundTag numbers = snapshot.getCompound("stations");
			for (String key : numbers.getAllKeys()) {
				try {
					long id = Long.parseLong(key);
					Map<Integer, String> values = codes(numbers.getCompound(key));
					if (!values.isEmpty()) newStations.put(id, values);
				} catch (NumberFormatException ignored) { }
			}
			CompoundTag power = snapshot.getCompound("power_supplies");
			for (String key : power.getAllKeys()) {
				try {
					LinePowerSupply supply = LinePowerSupply.byId(power.getString(key)).orElse(LinePowerSupply.DEFAULT);
					if (supply != LinePowerSupply.DEFAULT) newSupplies.put(Long.parseLong(key), supply);
				} catch (NumberFormatException ignored) { }
			}
		}
		receipt++;
		boolean changed = ready != (snapshot != null);
		if (!expressRoutes.equals(newExpress)) {
			expressRoutes = newExpress;
			expressRevision++;
			changed = true;
		}
		Map<BranchTopology.Key, Long> newBranches = snapshot == null ? Map.of() : StationCodes.readBranches(snapshot);
		if (!branches.equals(newBranches)) {
			branches = newBranches;
			branchRevision++;
			changed = true;
		}
		if (!lines.equals(newLines)) {
			lines = newLines;
			lineRevision++;
			changed = true;
		}
		if (!stations.equals(newStations)) {
			stations = newStations;
			stationRevision++;
			changed = true;
		}
		if (!supplies.equals(newSupplies)) {
			supplies = newSupplies;
			powerRevision++;
			changed = true;
		}
		ready = snapshot != null;
		if (changed) revision++;
	}

	private static Map<Integer, String> codes(CompoundTag tag) {
		Map<Integer, String> result = new HashMap<>();
		for (String color : tag.getAllKeys()) {
			try {
				String value = tag.getString(color);
				if (!value.isEmpty()) result.put(Integer.parseInt(color), value);
			} catch (NumberFormatException ignored) { }
		}
		return result;
	}
}
