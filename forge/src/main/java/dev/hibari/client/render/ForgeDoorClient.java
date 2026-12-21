package dev.hibari.client.render;

import dev.hibari.door.EmergencyDoorTopBlockEntity;
import dev.hibari.door.HibariRailworksFacilities;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Forge client registration for Hibari door geometry and its local ground guides. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForgeDoorClient {
	private ForgeDoorClient() { }

	@SubscribeEvent
	public static void additionalModels(ModelEvent.RegisterAdditional event) {
		MtrDoorRenderer.registerModels(event::register);
		PsdLampRenderer.registerModels(event::register);
		SwingEmergencyRenderer.registerModels(event::register);
		HoshinoPsdDoorRenderer.registerModels(event::register);
		event.register(LanzhouPsdDoorRenderer.LEFT_LOWER);
		event.register(LanzhouPsdDoorRenderer.LEFT_UPPER);
		event.register(LanzhouPsdDoorRenderer.RIGHT_LOWER);
		event.register(LanzhouPsdDoorRenderer.RIGHT_UPPER);
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent stage) -> {
				if (stage.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) PsdRenderBatch.begin(stage.getFrustum());
				if (stage.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) PsdRenderBatch.finish();
			});
			MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent tick) -> {
				if (tick.phase == TickEvent.Phase.END) PsdClientResources.tick();
			});
			cutout(HibariRailworksFacilities.PSD_DOOR_BLOCK,
					HibariRailworksFacilities.PSD_GLASS_BLOCK, HibariRailworksFacilities.PSD_GLASS_END_BLOCK,
					HibariRailworksFacilities.PSD_GLASS_END_TOP_BLOCK,
					HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_BLOCK,
					HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_TOP_BLOCK,
					HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK,
					HibariRailworksFacilities.HOSHINO_PSD_TOP_BLOCK,
					HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK,
					HibariRailworksFacilities.LANZHOU_PSD_TOP_BLOCK,
					HibariRailworksFacilities.LANZHOU_PSD_END_TOP_BLOCK,
					HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK,
					HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK,
					HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK,
					HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK,
					HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK,
					HibariRailworksFacilities.APG_DOOR_BLOCK,
					HibariRailworksFacilities.APG_GLASS_BLOCK,
					HibariRailworksFacilities.APG_GLASS_END_BLOCK);
			translucent(HibariRailworksFacilities.HOSHINO_PSD_GLASS_BLOCK,
					HibariRailworksFacilities.HOSHINO_PSD_GLASS_END_BLOCK,
					HibariRailworksFacilities.TOKYU_PSD_GLASS_BLOCK,
					HibariRailworksFacilities.TOKYU_PSD_GLASS_END_BLOCK,
					HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK,
					HibariRailworksFacilities.LANZHOU_PSD_GLASS_BLOCK,
					HibariRailworksFacilities.LANZHOU_PSD_GLASS_END_BLOCK,
					HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK,
					HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK,
					HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK);

		});
	}

	@SubscribeEvent
	public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
			render(event, HibariRailworksFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE,
					context -> new MtrDoorRenderer<>());
			render(event, HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE,
					context -> new HoshinoPsdDoorRenderer<>());
			render(event, HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
					context -> new LanzhouPsdDoorRenderer());
			render(event, HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE,
					context -> HoshinoPsdDoorRenderer.tokyu());
			render(event, HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE,
					context -> HoshinoPsdDoorRenderer.guangzhou());
			render(event, HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE,
					context -> HoshinoPsdDoorRenderer.halfHeight());
			render(event, HibariRailworksFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE,
					context -> new MtrDoorRenderer<>());
			render(event, HibariRailworksFacilities.MAIN_APG_GLASS_BLOCK_ENTITY_TYPE,
					context -> new MainApgGlassRenderer(context.getBlockEntityRenderDispatcher()));
			render(event, HibariRailworksFacilities.MAIN_APG_EMERGENCY_TYPE, context -> new MtrEmergencyRenderer.HalfHeight());
			render(event, HibariRailworksFacilities.MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE,
					context -> new MtrEmergencyRenderer(context.getBlockEntityRenderDispatcher()));
			render(event, HibariRailworksFacilities.MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE,
					context -> new PsdGlassEndTopRenderer(context.getBlockEntityRenderDispatcher()));
			renderSign(event, HibariRailworksFacilities.HOSHINO_PSD_TOP_BLOCK_ENTITY_TYPE,
					context -> new HoshinoPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
			renderSign(event, HibariRailworksFacilities.LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
					context -> new LanzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
			render(event, HibariRailworksFacilities.LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE,
					context -> new LanzhouPsdEndTopRenderer(context.getBlockEntityRenderDispatcher()));
			renderSign(event, HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE,
					context -> new TokyuPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
			renderSign(event, HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE,
					context -> new GuangzhouPsdTopRenderer(context.getBlockEntityRenderDispatcher()));
	}

	@SubscribeEvent
	public static void reload(RegisterClientReloadListenersEvent event) {
		event.registerReloadListener(new SimplePreparableReloadListener<Void>() {
			@Override
			protected Void prepare(ResourceManager manager, ProfilerFiller profiler) { return null; }
			@Override
			protected void apply(Void unused, ResourceManager manager, ProfilerFiller profiler) {
				PsdClientResources.reload();
			}
		});
	}

	private static void cutout(Block... blocks) {
		for (Block block : blocks) layer(block, RenderType.cutout());
	}

	private static void translucent(Block... blocks) {
		for (Block block : blocks) layer(block, RenderType.translucent());
	}

	private static void layer(Block block, RenderType layer) {
		ItemBlockRenderTypes.setRenderLayer(block, layer);
		for (Block alias : HibariRailworksFacilities.aliasBlocks(block)) {
			ItemBlockRenderTypes.setRenderLayer(alias, layer);
		}
	}

	private static <T extends EmergencyDoorTopBlockEntity> void renderSign(EntityRenderersEvent.RegisterRenderers event,
			BlockEntityType<T> type, BlockEntityRendererProvider<T> provider) {
		render(event, type, context -> new PairedPsdTopRenderer<>(type, provider.create(context)));
	}

	private static <T extends BlockEntity> void render(EntityRenderersEvent.RegisterRenderers event, BlockEntityType<T> type, BlockEntityRendererProvider<T> provider) {
		event.registerBlockEntityRenderer(type, provider);
		for (BlockEntityType<T> alias : HibariRailworksFacilities.aliasTypes(type)) {
			event.registerBlockEntityRenderer(alias, provider);
		}
	}
}
