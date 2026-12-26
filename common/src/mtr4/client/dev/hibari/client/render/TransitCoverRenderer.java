package dev.hibari.client.render;

import dev.hibari.door.ApgEmergencyDoorBlock;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.HibariRailworksFacilities.CoverEntity;
import dev.hibari.door.PlatformDesign;
import dev.hibari.door.SwingEmergencyDoorBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDDoor;
import org.mtr.mod.block.IBlock;

public final class TransitCoverRenderer implements BlockEntityRenderer<CoverEntity> {
	@Override public void render(CoverEntity entity, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		var level = entity.getLevel();
		if (level == null) return;
		PsdClientResources.tick(level);
		var pos = entity.getBlockPos();
		var upper = level.getBlockState(pos.below());
		if (SwingEmergencyDoorBlock.supports(upper, entity.getBlockState())) {
			var style = HibariRailworksFacilities.emergencyDesign(upper.getBlock());
			var renderer = style == PlatformDesign.DEFAULT ? SwingEmergencyRenderer.MTR_PSD : SwingEmergencyRenderer.valueOf(style.name());
			renderer.draw(entity, upper, level, partialTick, poses, buffers, overlay);
			if (style == PlatformDesign.GUANGZHOU) {
				final var facing = entity.getBlockState().getValue(BlockPSDAPGBase.FACING.data);
				TransitGroundGuide.fromCover(level, pos, facing, true, poses, buffers, overlay);
			}
			return;
		}
		PlatformDesign design = HibariRailworksFacilities.design(upper.getBlock());
		if (design == null || design == PlatformDesign.HOSHINO_APG || design == PlatformDesign.DEFAULT_APG) return;
		if (design == PlatformDesign.DEFAULT) {
			TransitColorStrip.renderDefault(level, pos, entity.getBlockState(),
					HibariRailworksFacilities.part(upper.getBlock()), poses, buffers, light);
			return;
		}
		var facing = entity.getBlockState().getValue(BlockPSDAPGBase.FACING.data);
		if (upper.getBlock() instanceof BlockPSDDoor) {
			if (upper.getValue(IBlock.SIDE.data) != IBlock.EnumSide.LEFT) return;
			boolean lit = TransitDoorWarnings.lit(level, pos.below(2));
			PsdLampRenderer.valueOf(design.name()).render(facing, lit, poses, buffers, light, overlay);
			final var part = HibariRailworksFacilities.part(upper.getBlock());
			if (design == PlatformDesign.HOSHINO) {
				TransitHoshinoSigns.render(level, pos, entity.getBlockState(), upper, part, poses, buffers, light, overlay);
			} else if (design == PlatformDesign.TOKYU) {
				TransitTokyuSigns.render(level, pos, entity.getBlockState(), upper, part, poses, buffers, light, overlay);
			} else if (design == PlatformDesign.LANZHOU) {
				TransitLanzhouSigns.render(level, pos, entity.getBlockState(), upper, part, poses, buffers, light, overlay);
			} else if (design == PlatformDesign.GUANGZHOU) {
				TransitGuangzhouSigns.render(level, pos, entity.getBlockState(), upper,
						part, null, poses, buffers, light, overlay);
				TransitDoorNumber.render(entity, facing, poses, buffers, light, overlay);
			}
		} else {
			final var part = HibariRailworksFacilities.part(upper.getBlock());
			if (design == PlatformDesign.HOSHINO) {
				TransitHoshinoSigns.render(level, pos, entity.getBlockState(), upper, part, poses, buffers, light, overlay);
			} else if (design == PlatformDesign.TOKYU) {
				TransitTokyuSigns.render(level, pos, entity.getBlockState(), upper, part, poses, buffers, light, overlay);
			} else if (design == PlatformDesign.LANZHOU) {
				if (part == PlatformDesign.Part.GLASS_END) {
					TransitColorStrip.renderLanzhouEnd(level, pos, entity.getBlockState(), poses, buffers, light);
				} else {
					TransitLanzhouSigns.render(level, pos, entity.getBlockState(), upper, part, poses, buffers, light, overlay);
				}
			} else if (design == PlatformDesign.GUANGZHOU) {
				var run = GuangzhouDoorWaistRenderer.glass(level, pos, facing, upper.getBlock(), poses, buffers, overlay);
				TransitGuangzhouSigns.render(level, pos, entity.getBlockState(), upper, part, run,
						poses, buffers, light, overlay);
			}
		}
	}

	@Override public boolean shouldRenderOffScreen(CoverEntity entity) { return true; }

	public static final class HalfEmergency implements BlockEntityRenderer<ApgEmergencyDoorBlock.Anchor> {
		@Override public void render(ApgEmergencyDoorBlock.Anchor entity, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
			var level = entity.getLevel();
			if (level != null && entity.getBlockState().getBlock() instanceof ApgEmergencyDoorBlock) {
				SwingEmergencyRenderer.MTR_APG.draw(entity, entity.getBlockState(), level, partialTick, poses, buffers, overlay);
			}
		}

		@Override public boolean shouldRenderOffScreen(ApgEmergencyDoorBlock.Anchor entity) { return true; }
	}

	static void clearRenderState() {
		TransitDoorWarnings.clear();
		GuangzhouDoorWaistRenderer.clear();
		TransitDoorNumber.clear();
		TransitTokyuSigns.clearRuns();
		TransitLanzhouSigns.clearRuns();
		TransitGroundGuide.clear();
	}

	public static void disconnect() {
		PsdClientResources.clear();
	}

	public static void reload() {
		PsdClientResources.reload();
	}
}
