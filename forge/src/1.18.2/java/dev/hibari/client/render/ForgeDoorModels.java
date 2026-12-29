package dev.hibari.client.render;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.IModelData;
import net.minecraftforge.client.model.data.ModelDataMap;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Random;

@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForgeDoorModels {
	private ForgeDoorModels() { }

	@SubscribeEvent
	public static void bake(ModelBakeEvent event) {
		DoorModelLayers.install(event.getModelRegistry());
	}

	static void setGlassLayers(Block block) {
		ItemBlockRenderTypes.setRenderLayer(block, layer -> layer == RenderType.cutout() || layer == RenderType.translucent());
	}

	static final class Glass extends BakedModelWrapper<BakedModel> {
		Glass(BakedModel model) { super(model); }

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, Random random, IModelData data) {
			//? if <1.18 {
			/*
			return DoorModelLayers.select(originalModel.getQuads(state, side, random, data), state, MinecraftForgeClient.getRenderLayer());
			*/
			//? } else {
			return DoorModelLayers.select(originalModel.getQuads(state, side, random, data), state, MinecraftForgeClient.getRenderType());
			//? }
		}
	}

	static final class Platform extends BakedModelWrapper<BakedModel> {
		private record Plain(BlockState state, IModelData data) { }
		private static final ModelProperty<Plain> PLAIN = new ModelProperty<>();
		private final BakedModel clean;

		Platform(BakedModel original, BakedModel clean) {
			super(original);
			this.clean = clean;
		}

		@Override
		public IModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, IModelData data) {
			BlockState plain = PlatformArrowVisibility.withoutNativeArrow(state, pos, level);
			if (plain == state) return originalModel.getModelData(level, pos, state, data);
			// Forge 40 model data may be shared. Never mutate the incoming data or the empty singleton.
			Plain choice = new Plain(plain, clean.getModelData(level, pos, plain, data));
			return new ModelDataMap.Builder().withInitial(PLAIN, choice).build();
		}

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, Random random, IModelData data) {
			Plain plain = data.getData(PLAIN);
			return plain == null ? originalModel.getQuads(state, side, random, data)
					: clean.getQuads(plain.state(), side, random, plain.data());
		}
	}
}
