package dev.hibari.client.render;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import java.util.ArrayList;
import java.util.List;

/** Splits a baked door leaf into opaque frame and translucent pane on Forge. */
final class ForgeLeafPartModel implements BakedModel {
	private final BakedModel source;
	private final boolean upper;
	private final boolean pane;
	private final boolean lanzhou;

	private ForgeLeafPartModel(BakedModel source, boolean upper, boolean pane, boolean lanzhou) {
		this.source = source;
		this.upper = upper;
		this.pane = pane;
		this.lanzhou = lanzhou;
	}

	static BakedModel hoshino(BakedModel source, boolean pane) {
		return new ForgeLeafPartModel(source, false, pane, false);
	}

	static BakedModel lanzhou(BakedModel source, boolean upper, boolean pane) {
		return new ForgeLeafPartModel(source, upper, pane, true);
	}

	@Override
	public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
		List<BakedQuad> result = new ArrayList<>();
		for (BakedQuad quad : source.getQuads(state, side, random)) {
			if ((lanzhou ? lanzhouPane(quad, upper) : hoshinoPane(quad)) == pane) result.add(quad);
		}
		return result;
	}

	private static boolean hoshinoPane(BakedQuad quad) {
		int[] data = quad.getVertices();
		int stride = data.length / 4;
		float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
		for (int i = 0; i < 4; i++) {
			int offset = i * stride;
			float x = Float.intBitsToFloat(data[offset]);
			float y = Float.intBitsToFloat(data[offset + 1]);
			float z = Float.intBitsToFloat(data[offset + 2]);
			if (halfVoxel(x) || halfVoxel(z)) return true;
			minY = Math.min(minY, y);
			maxY = Math.max(maxY, y);
		}
		return Math.abs(minY - 1F / 16) < 0.001F && Math.abs(maxY - 31F / 16) < 0.001F;
	}

	private static boolean halfVoxel(float coordinate) {
		float scaled = coordinate * 16;
		return Math.abs(scaled - Math.round(scaled)) > 0.25F;
	}

	private static boolean lanzhouPane(BakedQuad quad, boolean upper) {
		int[] data = quad.getVertices();
		int stride = data.length / 4;
		float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
		float minZ = Float.POSITIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
		for (int i = 0; i < 4; i++) {
			int offset = i * stride;
			float x = Float.intBitsToFloat(data[offset]);
			float y = Float.intBitsToFloat(data[offset + 1]);
			float z = Float.intBitsToFloat(data[offset + 2]);
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minY = Math.min(minY, y);
			maxY = Math.max(maxY, y);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);
		}
		return Math.max(maxX - minX, maxZ - minZ) > 0.49F
				&& (upper ? maxY <= 15F / 16 + 0.001F : minY >= 2F / 16 - 0.001F);
	}

	@Override public boolean useAmbientOcclusion() { return source.useAmbientOcclusion(); }
	@Override public boolean isGui3d() { return source.isGui3d(); }
	@Override public boolean usesBlockLight() { return source.usesBlockLight(); }
	@Override public boolean isCustomRenderer() { return source.isCustomRenderer(); }
	@Override public TextureAtlasSprite getParticleIcon() { return source.getParticleIcon(); }
	@Override public ItemTransforms getTransforms() { return source.getTransforms(); }
	@Override public ItemOverrides getOverrides() { return source.getOverrides(); }
}
