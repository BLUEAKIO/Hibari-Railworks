package dev.hibari.forge;

import dev.hibari.client.mtr4.TransitRenderers;
import dev.hibari.client.render.TransitCoverRenderer;
import dev.hibari.client.render.TransitDoorRenderer;
import dev.hibari.door.HibariRailworksFacilities;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TransitClient {
	private TransitClient() { }

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> HibariRailworksFacilities.blocks((id, block) -> ItemBlockRenderTypes.setRenderLayer(block,
				TransitRenderers.layered(block) ? RenderType.translucent() : RenderType.cutout())));
	}

	@SubscribeEvent
	public static void models(ModelEvent.RegisterAdditional event) {
		TransitDoorRenderer.registerModels(event::register);
	}

	@SubscribeEvent
	public static void reload(ModelEvent.BakingCompleted event) {
		TransitCoverRenderer.reload();
	}

	@SubscribeEvent
	public static void register(EntityRenderersEvent.RegisterRenderers event) {
		HibariRailworksFacilities.doors((design, type) -> event.registerBlockEntityRenderer(type, TransitRenderers.door(design)));
		HibariRailworksFacilities.covers((block, type) -> event.registerBlockEntityRenderer(type, context -> new TransitCoverRenderer()));
		HibariRailworksFacilities.glassTypes(type -> event.registerBlockEntityRenderer(type, TransitRenderers::glass));
		HibariRailworksFacilities.emergencyTypes(type -> event.registerBlockEntityRenderer(type, context -> new TransitCoverRenderer.HalfEmergency()));
	}
}
