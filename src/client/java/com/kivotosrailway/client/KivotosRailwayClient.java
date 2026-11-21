package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayFacilities;
import com.kivotosrailway.KivotosRailwayMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.phys.HitResult;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import mtr.render.RenderPSDAPGDoor;
import org.lwjgl.glfw.GLFW;

/** Enables the alpha-tested glass and frame textures used by platform doors. */
public final class KivotosRailwayClient implements ClientModInitializer {
	private static KeyMapping imguiProbeKey;

	@Override
	public void onInitializeClient() {
	if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
		imguiProbeKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.hibarirail.imgui_probe", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F10,
				"key.categories.hibarirail"));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (imguiProbeKey.consumeClick()) {
				if (client.level != null && client.screen == null) KrImGuiProbeScreen.open(client);
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> KrImGuiProbeScreen.shutdown());
	}
		KrStationCodeClient.register();
		KrPsdDisplayClient.register();
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!level.isClientSide || !player.getItemInHand(hand).is(KivotosRailwayFacilities.KR_CONSOLE)) {
				return InteractionResult.PASS;
			}
			if (KrConsolePsdTarget.isSupported(level, hit.getBlockPos())) {
				final KrConsolePsdTarget.Target target = KrConsolePsdTarget.find(level, hit.getBlockPos());
				if (target == null) {
					player.displayClientMessage(Component.translatable("gui.hibarirail.psd_target_unresolved"), true);
				} else {
					final Minecraft client = Minecraft.getInstance();
					client.execute(() -> KrImGuiScreen.open(client,
							new KrImGuiPsdConfigScreen(target.style(), target.station(), target.platform(),
								target.front(), target.displayPos())));
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			final var stack = player.getItemInHand(hand);
			if (!stack.is(KivotosRailwayFacilities.KR_CONSOLE) || !level.isClientSide) {
				return InteractionResultHolder.pass(stack);
			}
			final Minecraft client = Minecraft.getInstance();
			if (client.hitResult != null && client.hitResult.getType() != HitResult.Type.MISS) {
				return InteractionResultHolder.pass(stack);
			}
			client.execute(() -> KrImGuiScreen.open(client, new KrImGuiConsoleScreen()));
			return InteractionResultHolder.success(stack);
		});
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_pids_geometry");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				KrPidsGeometry.invalidate();
				KrLanzhouPsdSignTextureCache.invalidate();
				KrLanzhouPsdRouteTextureCache.invalidate();
				KrTokyuPsdTextureCache.invalidate();
				KrBasicPsdRouteTextureCache.invalidate();
				KrPsdMultiServiceTextureCache.invalidate();
			}
		});
		ModelLoadingPlugin.register(context -> {
			context.addModels(KrLanzhouPsdDoorRenderer.LEFT_LOWER, KrLanzhouPsdDoorRenderer.LEFT_UPPER,
					KrLanzhouPsdDoorRenderer.RIGHT_LOWER, KrLanzhouPsdDoorRenderer.RIGHT_UPPER);
			context.modifyModelAfterBake().register((model, bakeContext) -> {
				final ResourceLocation id = bakeContext.id();
				if (model == null || !id.getNamespace().equals(KivotosRailwayMod.MOD_ID)) {
					return model;
				}
				if (id.getPath().startsWith("block/railway/lanzhou-railway-platform-door/lanzhou_")
						&& (id.getPath().contains("glass_lower") || id.getPath().contains("glass_upper")
						|| id.getPath().contains("end_lower") || id.getPath().contains("end_upper"))) {
					return new KrLanzhouPsdLayeredModel(model);
				}
				return model;
			});
		});
		// This pack overrides YMTR's shared platform-arrow models after ordinary mod resources are loaded.
		if (!ResourceManagerHelper.registerBuiltinResourcePack(
				new ResourceLocation(KivotosRailwayMod.MOD_ID, "platform_door_guide"),
				FabricLoader.getInstance().getModContainer(KivotosRailwayMod.MOD_ID).orElseThrow(),
				ResourcePackActivationType.ALWAYS_ENABLED)) {
			KivotosRailwayMod.LOGGER.warn("Could not register the platform-door guide resource pack");
		}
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
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.APG_DOOR_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.APG_GLASS_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KivotosRailwayFacilities.APG_GLASS_END_BLOCK, RenderType.cutout());
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new RenderPSDAPGDoor<>(context.getBlockEntityRenderDispatcher(), 0));
		BlockEntityRenderers.register(mtr.BlockEntityTypes.PSD_TOP_TILE_ENTITY.get(),
				context -> new KrMainPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.KR_PIDS_BLOCK_ENTITY_TYPE, KrPidsRenderer::new);
		BlockEntityRenderers.register(KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new KrLanzhouPsdDoorRenderer());
		BlockEntityRenderers.register(KivotosRailwayFacilities.LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrLanzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrLanzhouPsdEndTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE,
				context -> new RenderPSDAPGDoor<>(context.getBlockEntityRenderDispatcher(), 0));
		BlockEntityRenderers.register(KivotosRailwayFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrTokyuPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE,
				context -> new RenderPSDAPGDoor<>(context.getBlockEntityRenderDispatcher(), 2));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_APG_GLASS_BLOCK_ENTITY_TYPE,
				context -> new KrMainApgGlassRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrPsdGlassColorStripTopRenderer(context.getBlockEntityRenderDispatcher()));
		BlockEntityRenderers.register(KivotosRailwayFacilities.MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE,
				context -> new KrPsdGlassEndTopRenderer(context.getBlockEntityRenderDispatcher()));
	}
}
