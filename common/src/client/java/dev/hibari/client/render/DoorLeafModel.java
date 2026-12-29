package dev.hibari.client.render;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
//? if <1.19 {
/*
import java.util.Random;
*/
//? } else {
import net.minecraft.util.RandomSource;
//? }
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** One frame/pane split per baked leaf and culling face, shared by both render passes. */
final class DoorLeafModel implements BakedModel {
	record Parts(BakedModel source, BakedModel frame, BakedModel pane) { }
	private record Split(List<BakedQuad> frame, List<BakedQuad> pane) { }

	private final BakedModel source;
	private final boolean upper;
	private final boolean pane;
	private final boolean lanzhou;
	private final Split[] faces;

	private DoorLeafModel(BakedModel source, boolean upper, boolean pane, boolean lanzhou, Split[] faces) {
		this.source = source;
		this.upper = upper;
		this.pane = pane;
		this.lanzhou = lanzhou;
		this.faces = faces;
	}

	static Parts split(BakedModel source, boolean lanzhou, boolean upper) {
		// Resource packs can supply state-dependent or randomized models. Only vanilla
		// simple models guarantee a fixed quad list for each side (plus unculled faces).
		Split[] faces = source instanceof SimpleBakedModel ? new Split[7] : null;
		return new Parts(source, new DoorLeafModel(source, upper, false, lanzhou, faces),
				new DoorLeafModel(source, upper, true, lanzhou, faces));
	}

	@Override
	//? if <1.19 {
	/*
	public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
	*/
	//? } else {
	public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
	//? }
		int index = side == null ? 6 : side.ordinal();
		Split split = faces == null ? null : faces[index];
		if (split == null) {
			List<BakedQuad> quads = source.getQuads(state, side, random);
			if (faces == null) {
				if (quads.isEmpty()) return List.of();
				List<BakedQuad> selected = new ArrayList<>();
				for (BakedQuad quad : quads) if (isPane(quad) == pane) selected.add(quad);
				return selected;
			}
			List<BakedQuad> frames = new ArrayList<>();
			List<BakedQuad> panes = new ArrayList<>();
			for (BakedQuad quad : quads) (isPane(quad) ? panes : frames).add(quad);
			faces[index] = split = new Split(List.copyOf(frames), List.copyOf(panes));
		}
		return pane ? split.pane() : split.frame();
	}

	private boolean isPane(BakedQuad quad) {
		return isPane(quad, lanzhou, upper);
	}

	static boolean isPane(BakedQuad quad, boolean lanzhou, boolean upper) {
		return lanzhou ? lanzhouPane(quad, upper) : hoshinoPane(quad);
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
