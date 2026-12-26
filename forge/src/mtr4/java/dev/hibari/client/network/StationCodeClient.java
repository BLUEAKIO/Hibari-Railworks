package dev.hibari.client.network;

import dev.hibari.forge.network.ForgeStationCodeNetwork;
import dev.hibari.client.render.TransitCoverRenderer;
import dev.hibari.station.BranchEdit;
import dev.hibari.station.ExpressEdit;
import dev.hibari.station.LinePowerSupply;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/** Forge client mirror of MTR 4 station codes and line metadata. */
@Mod.EventBusSubscriber(modid = "hibarirail", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StationCodeClient {
	private static final StationCodeSnapshot CODES = new StationCodeSnapshot();

	public static StationCodeSnapshot codes() { return CODES; }

	private StationCodeClient() { }

	public static String lineCode(int color) { return CODES.lineCode(color); }

	public static String stationNumber(long stationId, int color) {
		return CODES.stationNumber(stationId, color);
	}

	public static LinePowerSupply powerSupply(long routeId) { return CODES.powerSupply(routeId); }

	public static void request() { ForgeStationCodeNetwork.requestStationCodes(); }

	public static void update(boolean station, long id, int color, String value) {
		ForgeStationCodeNetwork.updateStationCode(station, id, color, value);
	}

	public static void updateStationBatch(long routeId, int color, Map<Long, String> changes) {
		ForgeStationCodeNetwork.updateStationBatch(routeId, color, changes);
	}

	public static void migrateColor(int oldColor, int newColor) {
		if (oldColor != newColor && CODES.isReady()) ForgeStationCodeNetwork.migrateColor(oldColor, newColor);
	}

	public static boolean canEditPowerSupply() { return CODES.isReady(); }

	public static void updatePowerSupply(long routeId, LinePowerSupply supply) {
		if (canEditPowerSupply()) ForgeStationCodeNetwork.updatePowerSupply(routeId, supply);
	}

	public static boolean canEditExpress() { return CODES.isReady(); }

	public static void updateExpress(ExpressEdit edit) {
		if (canEditExpress()) ForgeStationCodeNetwork.updateExpress(edit);
	}

	public static boolean canEditBranch() { return CODES.isReady(); }

	public static void updateBranch(BranchEdit edit) {
		if (canEditBranch()) ForgeStationCodeNetwork.updateBranch(edit);
	}

	public static int revision() { return CODES.revision(); }
	public static boolean isReady() { return CODES.isReady(); }

	@SubscribeEvent
	public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
		CODES.apply(null);
		TransitCoverRenderer.disconnect();
	}

	public static void apply(CompoundTag snapshot) { CODES.apply(snapshot); }
}
