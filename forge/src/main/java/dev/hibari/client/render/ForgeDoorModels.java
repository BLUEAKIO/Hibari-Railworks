package dev.hibari.client.render;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForgeDoorModels {
	private ForgeDoorModels() { }

	@SubscribeEvent
	public static void bake(ModelEvent.ModifyBakingResult event) {
		DoorModelLayers.install(event.getModels());
	}

	static void setGlassLayers(Block block) {
		ItemBlockRenderTypes.setRenderLayer(block, RenderType.translucent());
	}

	static final class Glass extends BakedModelWrapper<BakedModel> {
		private static final ChunkRenderTypeSet LAYERS = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());

		Glass(BakedModel model) { super(model); }

		@Override
		public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
			return LAYERS;
		}

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
			// Multipart children may declare only translucent. Get the full geometry before splitting it.
			return DoorModelLayers.select(originalModel.getQuads(state, side, random, data, null), state, layer);
		}
	}

	static final class Platform extends BakedModelWrapper<BakedModel> {
		private static final ModelProperty<BlockState> PLAIN = new ModelProperty<>();
		private final BakedModel clean;

		Platform(BakedModel original, BakedModel clean) {
			super(original);
			this.clean = clean;
		}

		@Override
		public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
			BlockState plain = PlatformArrowVisibility.withoutNativeArrow(state, pos, level);
			if (plain == state) return originalModel.getModelData(level, pos, state, data);
			return clean.getModelData(level, pos, plain, data).derive().with(PLAIN, plain).build();
		}

		@Override
		public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
			BlockState plain = data.get(PLAIN);
			return plain == null ? originalModel.getRenderTypes(state, random, data) : clean.getRenderTypes(plain, random, data);
		}

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
			BlockState plain = data.get(PLAIN);
			return plain == null ? originalModel.getQuads(state, side, random, data, layer)
					: clean.getQuads(plain, side, random, data, layer);
		}
	}
}
