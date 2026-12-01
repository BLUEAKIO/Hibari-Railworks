package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayFacilities;
import com.kivotosrailway.KivotosRailwayMod;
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
public final class KrYmtrClientInitializer implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KrStationCodeClient.register();
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_display_textures");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				KrLanzhouPsdSignTextureCache.invalidate();
				KrLanzhouPsdRouteTextureCache.invalidate();
				KrTokyuPsdTextureCache.invalidate();
				KrGuangzhouPsdTextureCache.invalidate();
				KrGuangzhouGroundGuideTextureCache.invalidate();
				KrPsdRouteVisibility.invalidate();
			}
		});
		ModelLoadingPlugin.register(context -> {
			context.addModels(KrHoshinoPsdDoorRenderer.LEFT_MODEL, KrHoshinoPsdDoorRenderer.RIGHT_MODEL);
			context.addModels(KrLanzhouPsdDoorRenderer.LEFT_LOWER, KrLanzhouPsdDoorRenderer.LEFT_UPPER,
					KrLanzhouPsdDoorRenderer.RIGHT_LOWER, KrLanzhouPsdDoorRenderer.RIGHT_UPPER);
			context.modifyModelAfterBake().register((model, bakeContext) -> {
				final ResourceLocation id = bakeContext.id();
				if (model == null || !id.getNamespace().equals(KivotosRailwayMod.MOD_ID)) {
					return model;
				}
				if (id.getPath().startsWith("block/railway/hoshino-railway-platform-door/hoshino_psd_glass_")
						&& id.getPath().endsWith("_full")) {
					return new KrHoshinoPsdLayeredModel(model);
				}
				if (id.getPath().startsWith("block/railway/lanzhou-railway-platform-door/lanzhou_")
						&& (id.getPath().contains("glass_lower") || id.getPath().contains("glass_upper")
						|| id.getPath().contains("end_lower") || id.getPath().contains("end_upper"))) {
					return new KrLanzhouPsdLayeredModel(model);
				}
				return model;
			});
		});
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.PSD_GLASS_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.PSD_GLASS_END_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.PSD_GLASS_END_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.PSD_GLASS_COLOR_STRIP_TOP_BLOCK, RenderType.cutout());
		// Lanzhou glass retains partial alpha; its baked model separates opaque frames.
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.LANZHOU_PSD_GLASS_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.LANZHOU_PSD_GLASS_END_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.LANZHOU_PSD_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.LANZHOU_PSD_END_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.TOKYU_PSD_GLASS_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.TOKYU_PSD_GLASS_END_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.TOKYU_PSD_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.GUANGZHOU_PSD_TOP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.APG_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.APG_GLASS_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.APG_GLASS_END_BLOCK, RenderType.cutout());
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new KrGuidedPsdDoorRenderer<>(context.getBlockEntityRenderDispatcher(), 0));
		BlockEntityRenderers.register(mtr.BlockEntityTypes.PSD_TOP_TILE_ENTITY.get(),
				context -> new RenderPSDTop(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new KrLanzhouPsdDoorRenderer());
		BlockEntityRenderers.register(KivotosRailwayFacilities.LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrLanzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrLanzhouPsdEndTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new KrGuidedPsdDoorRenderer<>(context.getBlockEntityRenderDispatcher(), 0));
		BlockEntityRenderers.register(KivotosRailwayFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrTokyuPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new KrHoshinoPsdDoorRenderer<>());
		BlockEntityRenderers.register(KivotosRailwayFacilities.GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrGuangzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE,
				context -> new KrGuidedPsdDoorRenderer<>(context.getBlockEntityRenderDispatcher(), 2));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_APG_GLASS_BLOCK_ENTITY_TYPE,
				context -> new KrMainApgGlassRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrPsdGlassColorStripTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrPsdGlassEndTopRenderer(context.getBlockEntityRenderDispatcher()));
	}
}
