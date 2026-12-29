package dev.hibari.client.render;

import dev.hibari.door.GuangzhouPsdDoorBlock;
import dev.hibari.door.GuangzhouPsdDoorBlockEntity;
import dev.hibari.door.waist.GuangzhouDoorWaist;
import dev.hibari.door.waist.DoorWaistGeometry;
import dev.hibari.door.waist.GuangzhouDoorWaist.Mode;
import dev.hibari.door.waist.GuangzhouDoorWaist.ModeContents;
import dev.hibari.door.waist.GuangzhouDoorWaist.Style;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Standalone static textures, drawn inside the already transformed animated leaf pose. */
public final class GuangzhouDoorWaistRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger(GuangzhouDoorWaistRenderer.class);
	@FunctionalInterface
	public interface ModeResolver {
		Mode resolve(Level level, BlockPos groupAnchor);
	}
	@FunctionalInterface
	public interface StyleResolver {
		Style resolve(Level level, BlockPos groupAnchor);
	}

	private static final Map<GuangzhouDoorWaist.Artwork, ResourceLocation> TEXTURES = new java.util.EnumMap<>(GuangzhouDoorWaist.Artwork.class);
	private static final Map<BlockPos, Style> PAIRS = new HashMap<>();
	private record Model(DoorWaistGeometry geometry, Map<String, ResourceLocation> fixedTextures) { }
	private static final Model EMPTY = new Model(DoorWaistGeometry.EMPTY, Map.of());
	private static final Map<Boolean, Model> GEOMETRY = new HashMap<>();
	private static WeakReference<Level> cachedWorld = new WeakReference<>(null);
	private static long cachedTick = Long.MIN_VALUE;
	private static StyleResolver resolver = GuangzhouDoorWaistRenderer::serverStyle;
	private static ModeContents modeContents = GuangzhouDoorWaist.DEFAULT_CONTENTS;
	static {
		for (var artwork : GuangzhouDoorWaist.Artwork.values()) {
			TEXTURES.put(artwork, new ResourceLocation("hibarirail", artwork.texturePath()));
		}
	}

	private GuangzhouDoorWaistRenderer() { }

	/** Select a mode for the whole pair, keyed by dimension and the left lower leaf. Call on the client thread. */
	public static void setModeResolver(ModeResolver value) {
		Objects.requireNonNull(value);
		setStyleResolver((level, anchor) -> {
			Mode mode = value.resolve(level, anchor);
			return modeContents.styleFor(mode == null ? GuangzhouDoorWaist.DEFAULT_MODE : mode);
		});
	}

	/** Final material selection is independent of the reserved two-slot mode configuration. */
	public static void setStyleResolver(StyleResolver value) {
		resolver = Objects.requireNonNull(value);
		clearPairCache();
	}

	public static void resetModeResolver() { setStyleResolver(GuangzhouDoorWaistRenderer::serverStyle); }

	private static Style serverStyle(Level level, BlockPos anchor) {
		return level.hasChunkAt(anchor) && level.getBlockEntity(anchor) instanceof GuangzhouPsdDoorBlockEntity door
				? door.waistSelection().style() : null;
	}

	/** Replace both modes' contents together, so callers cannot leave a half-updated configuration. */
	public static void setModeContents(ModeContents value) {
		modeContents = Objects.requireNonNull(value);
		clearPairCache();
	}

	public static ModeContents modeContents() { return modeContents; }

	public static void resetModeContents() { setModeContents(GuangzhouDoorWaist.DEFAULT_CONTENTS); }

	public static void invalidate() {
		clearPairCache();
		GEOMETRY.clear();
		// TextureManager owns the shared SimpleTextures and reloads them, including resource-pack overrides.
	}

	static void collectTextures(Set<ResourceLocation> textures) {
		textures.addAll(TEXTURES.values());
		textures.addAll(geometryFor(false).fixedTextures().values());
		textures.addAll(geometryFor(true).fixedTextures().values());
	}

	private static void clearPairCache() {
		PAIRS.clear(); cachedWorld.clear(); cachedTick = Long.MIN_VALUE;
	}

	private static Model geometryFor(boolean right) {
		return GEOMETRY.computeIfAbsent(right, side -> {
			ResourceLocation model = new ResourceLocation("hibarirail", GuangzhouDoorWaist.geometryPath(side));
			//? if <1.19 {
			/*
			try (var reader = new java.io.InputStreamReader(Minecraft.getInstance().getResourceManager().getResource(model).getInputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
			*/
			//? } else {
			try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(model).openAsReader()) {
			//? }
				DoorWaistGeometry geometry = DoorWaistGeometry.parse(reader);
				Map<String, ResourceLocation> fixed = new HashMap<>();
				geometry.textures().forEach((name, path) -> fixed.put(name, new ResourceLocation(path)));
				return new Model(geometry, Map.copyOf(fixed));
			} catch (IOException | RuntimeException failure) {
				// Cache failure until reload: a broken resource pack hides only the waist, without per-frame log spam.
				LOGGER.error("Could not load door waist geometry {}; hiding this waist until resource reload", model, failure);
				return EMPTY;
			}
		});
	}

	public static Style styleFor(BlockEntity entity) {
		Level level = entity.getLevel();
		if (level == null) return modeContents.styleFor(GuangzhouDoorWaist.DEFAULT_MODE);
		var state = entity.getBlockState();
		if (!(state.getBlock() instanceof GuangzhouPsdDoorBlock)) return modeContents.styleFor(GuangzhouDoorWaist.DEFAULT_MODE);
		if (cachedWorld.get() != level || cachedTick != level.getGameTime()) {
			PAIRS.clear(); cachedWorld = new WeakReference<>(level); cachedTick = level.getGameTime();
		}
		BlockPos lower = state.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER
				? entity.getBlockPos().below() : entity.getBlockPos();
		BlockPos anchor = GuangzhouDoorWaist.groupAnchor(lower, state.getValue(BlockPSDAPGDoorBase.FACING),
				state.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT);
		return PAIRS.computeIfAbsent(anchor, key -> {
			Style style = resolver.resolve(level, key);
			if (style == null && entity instanceof GuangzhouPsdDoorBlockEntity door) style = door.waistSelection().style();
			return style == null ? GuangzhouDoorWaist.DEFAULT_STYLE : style;
		});
	}

	public static ResourceLocation texture(Style style) { return TEXTURES.get(style.artwork()); }

	public static void render(BlockEntity entity, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		var state = entity.getBlockState();
		if (!(state.getBlock() instanceof GuangzhouPsdDoorBlock)
				|| state.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER) return;
		var model = geometryFor(state.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT);
		if (model.geometry().quads().isEmpty()) return;
		ResourceLocation waist = texture(styleFor(entity));
		PoseStack.Pose pose = poses.last();
		for (var quad : model.geometry().quads()) {
			ResourceLocation material = "waist".equals(quad.material()) ? waist : model.fixedTextures().get(quad.material());
			VertexConsumer vertices = PsdRenderBatch.buffer(buffers, RenderType.entityCutout(material));
			for (var vertex : quad.vertices()) {
				vertices.vertex(pose.pose(), vertex.x(), vertex.y(), vertex.z()).color(255, 255, 255, 255)
						.uv(vertex.u(), vertex.v()).overlayCoords(overlay).uv2(light)
						.normal(pose.normal(), quad.normalX(), quad.normalY(), quad.normalZ()).endVertex();
			}
		}
	}
}
