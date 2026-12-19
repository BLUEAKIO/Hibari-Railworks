package dev.hibari.mtr4;

import org.mtr.mod.client.MinecraftClientData;
import net.minecraft.client.Minecraft;

/** The dashboard has a separate, full set of stops; never mix its data with the loaded world. */
public final class ClientData {
	private static MinecraftClientData owner;
	private static DataCache cache;
	private static long next;
	public static DataCache current() {
		var data = MinecraftClientData.getInstance();
		long now = System.currentTimeMillis();
		if (owner != data || now >= next || now < next - 1000) {
			owner = data;
			cache = new DataCache(data);
			next = now + 1000;
		}
		return cache;
	}
	public static DataCache dashboard() { return new DataCache(MinecraftClientData.getDashboardInstance()); }
	public static Route edit(org.mtr.core.data.Route route) { return new Route(route); }
	public static Station edit(org.mtr.core.data.Station station) { return new Station(station.getId(), station.getName()); }
	public static boolean hasPermission() {
		var player = Minecraft.getInstance().player;
		return player != null && player.isCreative() && MinecraftClientData.hasPermission();
	}
}
