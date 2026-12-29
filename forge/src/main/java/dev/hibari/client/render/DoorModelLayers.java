package dev.hibari.client.render;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.LanzhouPsdGlassBlock;
import dev.hibari.door.LanzhouPsdGlassEndBlock;
import mtr.block.BlockPSDAPGBase;
import mtr.block.BlockPlatform;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
//? if <1.19 {
/*
import net.minecraft.core.Registry;
*/
//? } else {
import net.minecraft.core.registries.BuiltInRegistries;
//? }
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Bind only world models. Each resource reload supplies a fresh registry. */
final class DoorModelLayers {
	private DoorModelLayers() { }

	static void forEachGlass(Consumer<Block> action) {
		for (Block block : List.of(HibariRailworksFacilities.HOSHINO_PSD_GLASS_BLOCK,
				HibariRailworksFacilities.HOSHINO_PSD_GLASS_END_BLOCK,
				HibariRailworksFacilities.TOKYU_PSD_GLASS_BLOCK,
				HibariRailworksFacilities.TOKYU_PSD_GLASS_END_BLOCK,
				HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK,
				HibariRailworksFacilities.LANZHOU_PSD_GLASS_BLOCK,
				HibariRailworksFacilities.LANZHOU_PSD_GLASS_END_BLOCK,
				HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK,
				HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK,
				HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK)) {
			action.accept(block);
			HibariRailworksFacilities.aliasBlocks(block).forEach(action);
		}
	}

	static void install(Map<ResourceLocation, BakedModel> models) {
		forEachGlass(block -> {
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				models.computeIfPresent(BlockModelShaper.stateToModelLocation(state),
						(id, model) -> new ForgeDoorModels.Glass(model));
			}
		});
		//? if <1.19 {
		/*
		for (Block block : Registry.BLOCK) {
		*/
		//? } else {
		for (Block block : BuiltInRegistries.BLOCK) {
		//? }
			if (!(block instanceof BlockPlatform)) continue;
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				if (!state.hasProperty(BlockPlatform.SIDE) || state.getValue(BlockPlatform.SIDE) == 0) continue;
				BlockState plain = state.setValue(BlockPlatform.SIDE, 0);
				BakedModel clean = models.get(BlockModelShaper.stateToModelLocation(plain));
				if (clean != null) models.computeIfPresent(BlockModelShaper.stateToModelLocation(state),
						(id, model) -> new ForgeDoorModels.Platform(model, clean));
			}
		}
	}

	static List<BakedQuad> select(List<BakedQuad> quads, BlockState state, RenderType layer) {
		if (state == null || layer == null || quads.isEmpty()) return quads;
		if (layer != RenderType.cutout() && layer != RenderType.translucent()) return List.of();
		boolean pane = layer == RenderType.translucent();
		boolean lanzhou = state.getBlock() instanceof LanzhouPsdGlassBlock || state.getBlock() instanceof LanzhouPsdGlassEndBlock;
		boolean upper = lanzhou && state.getValue(BlockPSDAPGBase.HALF) == DoubleBlockHalf.UPPER;
		List<BakedQuad> selected = new ArrayList<>();
		for (BakedQuad quad : quads) {
			if (DoorLeafModel.isPane(quad, lanzhou, upper) == pane) selected.add(quad);
		}
		return selected;
	}
}
