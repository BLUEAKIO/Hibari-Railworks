package dev.hibari.client;

import dev.hibari.HibariRailworksFacilities;
import dev.hibari.HibariRailworksMod;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import mtr.render.RenderPSDAPGDoor;
import mtr.render.RenderPSDTop;

/** Enables the alpha-tested glass and frame textures used by platform doors. */
public final class YmtrClientInitializer implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		StationCodeClient.register();
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_display_textures");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				LanzhouPsdSignTextureCache.invalidate();
				LanzhouPsdRouteTextureCache.invalidate();
				TokyuPsdTextureCache.invalidate();
				GuangzhouPsdTextureCache.invalidate();
				PsdRouteVisibility.invalidate();
			}
		});
		ModelLoadingPlugin.register(context -> {
			context.addModels(HoshinoPsdDoorRenderer.GUANGZHOU_LEFT_MODEL,
					HoshinoPsdDoorRenderer.GUANGZHOU_RIGHT_MODEL);
			context.addModels(LanzhouPsdDoorRenderer.LEFT_LOWER, LanzhouPsdDoorRenderer.LEFT_UPPER,
					LanzhouPsdDoorRenderer.RIGHT_LOWER, LanzhouPsdDoorRenderer.RIGHT_UPPER);
			context.modifyModelAfterBake().register((model, bakeContext) -> {
				final ResourceLocation id = bakeContext.id();
				if (model == null || !id.getNamespace().equals(HibariRailworksMod.MOD_ID)) {
					return model;
				}
				if (id.getPath().startsWith("block/railway/guangzhou-railway-platform-door/guangzhou_psd_glass_")
						&& id.getPath().endsWith("_full")) {
					return new HoshinoPsdLayeredModel(model);
				}
				if (id.getPath().startsWith("block/railway/lanzhou-railway-platform-door/lanzhou_")
						&& (id.getPath().contains("glass_lower") || id.getPath().contains("glass_upper")
						|| id.getPath().contains("end_lower") || id.getPath().contains("end_upper"))) {
					return new LanzhouPsdLayeredModel(model);
				}
				return model;
			});
		});
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.PSD_GLASS_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.PSD_GLASS_END_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.PSD_GLASS_END_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_TOP_BLOCK, RenderType.cutout());
		// Lanzhou glass retains partial alpha; its baked model separates opaque frames.
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.LANZHOU_PSD_GLASS_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.LANZHOU_PSD_GLASS_END_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.LANZHOU_PSD_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.LANZHOU_PSD_END_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.TOKYU_PSD_GLASS_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.TOKYU_PSD_GLASS_END_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.APG_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.APG_GLASS_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(HibariRailworksFacilities.APG_GLASS_END_BLOCK, RenderType.cutout());
		BlockEntityRenderers.register(HibariRailworksFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new GuidedPsdDoorRenderer<>(context.getBlockEntityRenderDispatcher(), 0));
		BlockEntityRenderers.register(mtr.BlockEntityTypes.PSD_TOP_TILE_ENTITY.get(),
				context -> new RenderPSDTop(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new LanzhouPsdDoorRenderer());
		BlockEntityRenderers.register(HibariRailworksFacilities.LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new LanzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(HibariRailworksFacilities.LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new LanzhouPsdEndTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new GuidedPsdDoorRenderer<>(context.getBlockEntityRenderDispatcher(), 0));
		BlockEntityRenderers.register(HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new TokyuPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new HoshinoPsdDoorRenderer<>(true));
		BlockEntityRenderers.register(HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new GuangzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(HibariRailworksFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE,
				context -> new GuidedPsdDoorRenderer<>(context.getBlockEntityRenderDispatcher(), 2));
		BlockEntityRenderers.register(HibariRailworksFacilities.MAIN_APG_GLASS_BLOCK_ENTITY_TYPE,
				context -> new MainApgGlassRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(HibariRailworksFacilities.MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE,
				context -> new PsdGlassColorStripTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(HibariRailworksFacilities.MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new PsdGlassEndTopRenderer(context.getBlockEntityRenderDispatcher()));
	}
}
