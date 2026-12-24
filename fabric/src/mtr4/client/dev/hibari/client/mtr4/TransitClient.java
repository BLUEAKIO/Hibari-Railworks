package dev.hibari.client.mtr4;

import dev.hibari.client.network.DoorNumberClient;
import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.render.DoorGlassModels;
import dev.hibari.client.render.TransitCoverRenderer;
import dev.hibari.client.render.TransitDoorRenderer;
import dev.hibari.door.HibariRailworksFacilities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.renderer.RenderType;

public final class TransitClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DoorNumberClient.register();
		StationCodeClient.register();
		ModelLoadingPlugin.register(context -> {
			TransitCoverRenderer.reload();
			TransitDoorRenderer.registerModels(context::addModels);
			context.modifyModelAfterBake().register((model, bake) -> DoorGlassModels.wrap(bake.id(), model));
		});
		HibariRailworksFacilities.blocks((id, block) -> BlockRenderLayerMap.INSTANCE.putBlock(block,
				TransitRenderers.layered(block) ? RenderType.translucent() : RenderType.cutout()));
		HibariRailworksFacilities.doors((design, type) -> BlockEntityRendererRegistry.register(type, TransitRenderers.door(design)));
		HibariRailworksFacilities.covers((block, type) -> BlockEntityRendererRegistry.register(type, context -> new TransitCoverRenderer()));
		HibariRailworksFacilities.glassTypes(type -> BlockEntityRendererRegistry.register(type, TransitRenderers::glass));
		HibariRailworksFacilities.emergencyTypes(type -> BlockEntityRendererRegistry.register(type, context -> new TransitCoverRenderer.HalfEmergency()));
	}
}
