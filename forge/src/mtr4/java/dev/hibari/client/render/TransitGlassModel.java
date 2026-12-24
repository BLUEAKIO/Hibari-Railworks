package dev.hibari.client.render;

import dev.hibari.client.mtr4.TransitRenderers;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.PlatformDesign;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
import org.mtr.mod.block.IBlock;
import org.mtr.mod.block.BlockPlatform;
import org.mtr.mod.block.PlatformHelper;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TransitGlassModel extends BakedModelWrapper<BakedModel> {
	private static final ChunkRenderTypeSet LAYERS = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());

	private TransitGlassModel(BakedModel model) { super(model); }

	@SubscribeEvent
	public static void bake(ModelEvent.ModifyBakingResult event) {
		HibariRailworksFacilities.blocks((id, block) -> {
			if (!TransitRenderers.layered(block)) return;
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
						(key, model) -> new TransitGlassModel(model));
			}
		});
		for (Block block : BuiltInRegistries.BLOCK) {
			if (!(block instanceof BlockPlatform)) continue;
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				if (!state.hasProperty(PlatformHelper.SIDE.data) || state.getValue(PlatformHelper.SIDE.data) == 0) continue;
				BlockState plainState = state.setValue(PlatformHelper.SIDE.data, 0);
				BakedModel clean = event.getModels().get(BlockModelShaper.stateToModelLocation(plainState));
				if (clean != null) event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
						(key, model) -> new Platform(model, clean));
			}
		}
	}

	@Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
		return LAYERS;
	}

	@Override public List<BakedQuad> getQuads(BlockState state, Direction face, RandomSource random, ModelData data, RenderType layer) {
		List<BakedQuad> quads = originalModel.getQuads(state, face, random, data, null);
		if (state == null || layer == null || quads.isEmpty()) return quads;
		if (layer != RenderType.cutout() && layer != RenderType.translucent()) return List.of();
		boolean lanzhou = HibariRailworksFacilities.design(state.getBlock()) == PlatformDesign.LANZHOU;
		boolean upper = state.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.UPPER;
		boolean pane = layer == RenderType.translucent();
		List<BakedQuad> selected = new ArrayList<>();
		for (BakedQuad quad : quads) if (DoorLeafModel.isPane(quad, lanzhou, upper) == pane) selected.add(quad);
		return selected;
	}

	private static final class Platform extends BakedModelWrapper<BakedModel> {
		private static final ModelProperty<BlockState> PLAIN = new ModelProperty<>();
		private final BakedModel clean;

		private Platform(BakedModel original, BakedModel clean) {
			super(original);
			this.clean = clean;
		}

		@Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
			BlockState plain = PlatformArrowVisibility.withoutNativeArrow(state, pos, level);
			if (plain == state) return originalModel.getModelData(level, pos, state, data);
			return clean.getModelData(level, pos, plain, data).derive().with(PLAIN, plain).build();
		}

		@Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
			BlockState plain = data.get(PLAIN);
			return plain == null ? originalModel.getRenderTypes(state, random, data) : clean.getRenderTypes(plain, random, data);
		}

		@Override public List<BakedQuad> getQuads(BlockState state, Direction face, RandomSource random, ModelData data, RenderType layer) {
			BlockState plain = data.get(PLAIN);
			return plain == null ? originalModel.getQuads(state, face, random, data, layer)
					: clean.getQuads(plain, face, random, data, layer);
		}
	}
}
