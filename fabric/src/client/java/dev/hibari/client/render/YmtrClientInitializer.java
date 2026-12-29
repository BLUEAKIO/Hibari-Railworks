package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;

import dev.hibari.door.EmergencyDoorTopBlockEntity;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.HibariRailworksMod;
//? if <1.19 {
/*
import net.fabricmc.fabric.api.client.model.ModelLoadingRegistry;
*/
//? } else {
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
//? }
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import mtr.render.RenderPSDTop;


/** Enables the alpha-tested glass and frame textures used by platform doors. */
public final class YmtrClientInitializer implements ClientModInitializer {
	private static void putLayer(Block block, RenderType layer) {
		BlockRenderLayerMap.INSTANCE.putBlock(block, layer);
		final Block old = HibariRailworksFacilities.oldBlock(block);
		if (old != null) BlockRenderLayerMap.INSTANCE.putBlock(old, layer);
	}

	private static <T extends EmergencyDoorTopBlockEntity> void registerSignRenderer(BlockEntityType<T> type,
			BlockEntityRendererProvider<T> provider) {
		registerRenderer(type, context -> new PairedPsdTopRenderer<>(type, provider.create(context)));
	}

	private static <T extends BlockEntity> void registerRenderer(BlockEntityType<T> type,
			BlockEntityRendererProvider<T> provider) {
		//? if <1.19 {
		/*
		net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(type, provider);
		*/
		//? } else {
		BlockEntityRenderers.register(type, provider);
		//? }
		final BlockEntityType<T> old = HibariRailworksFacilities.oldType(type);
		//? if <1.19 {
		/*
		if (old != null) net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(old, provider);
		*/
		//? } else {
		if (old != null) BlockEntityRenderers.register(old, provider);
		//? }
	}

	@Override
	public void onInitializeClient() {
		StationCodeClient.register();
		WorldRenderEvents.AFTER_ENTITIES.register(context -> PsdRenderBatch.begin(context.frustum()));
		//? if <1.19 {
		//? } else {
		WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> PsdRenderBatch.finish());
		//? }
		ClientTickEvents.END_CLIENT_TICK.register(client -> PsdClientResources.tick());
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return new ResourceLocation(HibariRailworksMod.MOD_ID, "display_textures");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				PsdClientResources.reload();
			}
		});
		//? if <1.19 {
		/*
		ModelLoadingRegistry.INSTANCE.registerModelProvider((manager, output) -> {
			MtrDoorRenderer.registerModels(output);
			HoshinoPsdDoorRenderer.registerModels(output);
			PsdLampRenderer.registerModels(output);
			SwingEmergencyRenderer.registerModels(output);
			java.util.List.of(LanzhouPsdDoorRenderer.LEFT_LOWER, LanzhouPsdDoorRenderer.LEFT_UPPER,
					LanzhouPsdDoorRenderer.RIGHT_LOWER, LanzhouPsdDoorRenderer.RIGHT_UPPER).forEach(output);

		*/
		//? } else {
		ModelLoadingPlugin.register(context -> {
			MtrDoorRenderer.registerModels(context::addModels);
			HoshinoPsdDoorRenderer.registerModels(context::addModels);
			PsdLampRenderer.registerModels(context::addModels);
			SwingEmergencyRenderer.registerModels(context::addModels);
			context.addModels(LanzhouPsdDoorRenderer.LEFT_LOWER, LanzhouPsdDoorRenderer.LEFT_UPPER,
					LanzhouPsdDoorRenderer.RIGHT_LOWER, LanzhouPsdDoorRenderer.RIGHT_UPPER);
			context.modifyModelAfterBake().register((model, bakeContext) -> DoorGlassModels.wrap(bakeContext.id(), model));
		//? }
		});
		putLayer(HibariRailworksFacilities.PSD_DOOR_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.PSD_GLASS_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.PSD_GLASS_END_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.PSD_GLASS_END_TOP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_TOP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK, RenderType.cutout());
		// Glass panes retain partial alpha; their baked model sends opaque frames to cutout.
		putLayer(HibariRailworksFacilities.HOSHINO_PSD_GLASS_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.HOSHINO_PSD_GLASS_END_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.HOSHINO_PSD_TOP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.LANZHOU_PSD_GLASS_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.LANZHOU_PSD_GLASS_END_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.LANZHOU_PSD_TOP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.LANZHOU_PSD_END_TOP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.TOKYU_PSD_GLASS_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.TOKYU_PSD_GLASS_END_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK, RenderType.translucent());
		putLayer(HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.APG_DOOR_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.APG_GLASS_BLOCK, RenderType.cutout());
		putLayer(HibariRailworksFacilities.APG_GLASS_END_BLOCK, RenderType.cutout());
		registerRenderer(HibariRailworksFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new MtrDoorRenderer<>());
		//? if <1.19 {
		/*
		net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(mtr.BlockEntityTypes.PSD_TOP_TILE_ENTITY.get(),
		*/
		//? } else {
		BlockEntityRenderers.register(mtr.BlockEntityTypes.PSD_TOP_TILE_ENTITY.get(),
		//? }
				context -> new RenderPSDTop(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new HoshinoPsdDoorRenderer<>());
		registerSignRenderer(HibariRailworksFacilities.HOSHINO_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new HoshinoPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new LanzhouPsdDoorRenderer());
		registerSignRenderer(HibariRailworksFacilities.LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new LanzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new LanzhouPsdEndTopRenderer(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> HoshinoPsdDoorRenderer.tokyu());
		registerSignRenderer(HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new TokyuPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> HoshinoPsdDoorRenderer.guangzhou());
		registerSignRenderer(HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new GuangzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE,
				context -> HoshinoPsdDoorRenderer.halfHeight());
		registerRenderer(HibariRailworksFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE,
				context -> new MtrDoorRenderer<>());
		registerRenderer(HibariRailworksFacilities.MAIN_APG_GLASS_BLOCK_ENTITY_TYPE,
				context -> new MainApgGlassRenderer(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.MAIN_APG_EMERGENCY_TYPE, context -> new MtrEmergencyRenderer.HalfHeight());
		registerRenderer(HibariRailworksFacilities.MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE,
				context -> new MtrEmergencyRenderer(context.getBlockEntityRenderDispatcher()));
		registerRenderer(HibariRailworksFacilities.MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new PsdGlassEndTopRenderer(context.getBlockEntityRenderDispatcher()));
	}
}
