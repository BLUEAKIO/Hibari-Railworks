package dev.hibari;

import dev.hibari.door.number.DoorNumberNetworking;
import dev.hibari.blocks.HibariRailworksBlocks;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.station.StationCodeNetworking;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class HibariRailworksMod implements ModInitializer {
	public static final String MOD_ID = "hibarirail";

	@Override
	public void onInitialize() {
		HibariRailworksBlocks.registerAll();
		HibariRailworksFacilities.blocks((id, block) -> Registry.register(BuiltInRegistries.BLOCK, id, block));
		HibariRailworksFacilities.items((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));
		HibariRailworksFacilities.types((id, type) -> Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, type));
		HibariRailworksCreativeTabs.registerAll();
		DoorNumberNetworking.register();
		StationCodeNetworking.register();
	}
}
