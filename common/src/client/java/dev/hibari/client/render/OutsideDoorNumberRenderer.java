package dev.hibari.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.hibari.client.network.DoorNumberCache;
import dev.hibari.door.HoshinoApgDoorBlock;
import dev.hibari.door.HoshinoApgTracks;
import dev.hibari.door.MainApgDoorBlockEntity;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** One track-side label per pair. The local +Z face points away from the platform. */
final class OutsideDoorNumberRenderer {
	private static final float OFFSET = 1F / 512;

	private OutsideDoorNumberRenderer() { }

	static void render(BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase entity, PoseStack pose,
			MultiBufferSource buffers, int light) {
		if (!(entity.getLevel() instanceof ClientLevel level)) return;
		var state = entity.getBlockState();
		if (state.getValue(BlockPSDAPGDoorBase.SIDE) != EnumSide.LEFT) return;
		boolean mainGate = entity instanceof MainApgDoorBlockEntity;
		boolean hoshinoGate = state.getBlock() instanceof HoshinoApgDoorBlock;
		boolean gate = mainGate || hoshinoGate;
		if (state.getValue(BlockPSDAPGDoorBase.HALF) != (mainGate ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER)) return;

		var pos = entity.getBlockPos();
		var facing = state.getValue(BlockPSDAPGDoorBase.FACING);
		var client = Minecraft.getInstance();
		var camera = client.gameRenderer.getMainCamera().getPosition();
		double depth = (camera.x - pos.getX() - 0.5) * facing.getStepX()
				+ (camera.z - pos.getZ() - 0.5) * facing.getStepZ();
		// Hoshino's top rail runs from Y=18 to 20, with the outer surface at Z=12.75.
		double face = hoshinoGate ? (4.75 + HoshinoApgTracks.offset(state.getValue(HoshinoApgDoorBlock.REAR_TRACK))) / 16
				: mainGate ? 7F / 16 : 0.5F;
		if (depth <= face + OFFSET) return;
		String label = DoorNumberCache.outsideAt(level, mainGate ? pos.below() : pos);
		if (label.isBlank()) return;
		if (!gate && !(level.getBlockState(pos.above(2)).getBlock() instanceof BlockPSDTop)) return;

		Font font = client.font;
		int width = font.width(label);
		if (width == 0) return;
		float scale = Math.min(gate ? 0.012F : 0.024F, (gate ? 0.78F : 1.62F) / (width + 2));
		// YMTR has already advanced the gate animation. Zero delta samples the same frame.
		float x = gate ? Math.min(entity.getOpen(0), 1) : -0.5F;
		if (hoshinoGate) x = HoshinoApgTracks.slide(true, x);
		pose.pushPose();
		pose.translate(0.5, 0, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		pose.translate(x, hoshinoGate ? 19D / 16 : mainGate ? 0.407 : 2.68, face + OFFSET);
		pose.scale(scale, -scale, -scale);
		font.drawInBatch(label, -width / 2F, -font.lineHeight / 2F, 0xFFFFFFFF, false,
				pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0xFF20242A, light);
		pose.popPose();
	}
}
