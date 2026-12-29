package dev.hibari.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Group camera-relative cutout vertices only within one block entity pass. */
//? if <1.19 {
/*
public final class PsdRenderBatch {
*/
//? } else {
final class PsdRenderBatch {
//? }
	static final ResourceLocation TRANSPARENT = new ResourceLocation("mtr", "textures/block/transparent.png");
	private static final int MAX_LAYERS = 128;
	private static final Map<RenderType, BufferBuilder> LAYERS = new LinkedHashMap<>();
	private static final ArrayList<BufferBuilder> POOL = new ArrayList<>();
	private static MultiBufferSource worldBuffers;
	private static Frustum frustum;

	private PsdRenderBatch() { }

	static void begin(Frustum view) {
		PsdClientResources.beginFrame();
		if (worldBuffers != null) reset();
		worldBuffers = Minecraft.getInstance().renderBuffers().bufferSource();
		frustum = view;
	}

	static boolean worldPass(MultiBufferSource source) {
		return worldBuffers != null && source == worldBuffers;
	}

	static boolean visible(MultiBufferSource source, AABB bounds) {
		return !worldPass(source) || frustum == null || frustum.isVisible(bounds);
	}

	static VertexConsumer buffer(MultiBufferSource source, RenderType layer) {
		// Keep break overlays, previews and custom providers in their own pass.
		if (!worldPass(source)) return source.getBuffer(layer);
		BufferBuilder existing = LAYERS.get(layer);
		if (existing != null) return existing;
		int index = LAYERS.size();
		if (index >= MAX_LAYERS) return source.getBuffer(layer);
		if (index == POOL.size()) POOL.add(new BufferBuilder(4096));
		BufferBuilder builder = POOL.get(index);
		builder.begin(layer.mode(), layer.format());
		LAYERS.put(layer, builder);
		return builder;
	}

	//? if <1.19 {
	/*
	public static void finish() {
	*/
	//? } else {
	static void finish() {
	//? }
		try {
			//? if <1.20 {
			/*
			LAYERS.forEach((layer, builder) -> layer.end(builder, 0, 0, 0));
			*/
			//? } else {
			LAYERS.forEach((layer, builder) -> layer.end(builder, RenderSystem.getVertexSorting()));
			//? }
			LAYERS.clear();
		} finally {
			reset();
		}
	}

	static void reset() {
		worldBuffers = null;
		frustum = null;
		// An interrupted pass must never replay old positions or recycled texture IDs.
		if (!LAYERS.isEmpty()) {
			POOL.clear();
			LAYERS.clear();
		}
	}
}
