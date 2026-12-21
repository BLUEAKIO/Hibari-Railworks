package dev.hibari.client.render;

import dev.hibari.door.EmergencyDoorTopBlockEntity;
import dev.hibari.door.HibariRailworksFacilities;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDDoor;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Either visible half can submit a two-block sign. Its data and pose always belong to the left cover. */
final class PairedPsdTopRenderer<T extends EmergencyDoorTopBlockEntity> implements BlockEntityRenderer<T> {
	private final BlockEntityType<T> type;
	private final BlockEntityRenderer<T> delegate;
	private final LongOpenHashSet drawn = new LongOpenHashSet();
	private long frame = Long.MIN_VALUE;

	PairedPsdTopRenderer(BlockEntityType<T> type, BlockEntityRenderer<T> delegate) {
		this.type = type;
		this.delegate = delegate;
	}

	@Override
	public boolean shouldRenderOffScreen(T entity) {
		return delegate.shouldRenderOffScreen(entity);
	}

	@Override
	public void render(T entity, float partial, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		Level level = entity.getLevel();
		if (level == null) return;
		BlockPos pos = entity.getBlockPos();
		BlockState top = entity.getBlockState();
		if (!PsdRenderBatch.worldPass(buffers) || !(top.getBlock() instanceof BlockPSDTop)) {
			delegate.render(entity, partial, poses, buffers, light, overlay);
			return;
		}
		// Glass also has a side property. Only an actual sliding door owns a paired sign.
		BlockState door = level.getBlockState(pos.below());
		if (!(door.getBlock() instanceof BlockPSDDoor)) {
			delegate.render(entity, partial, poses, buffers, light, overlay);
			return;
		}
		if (frame != PsdClientResources.frame()) {
			frame = PsdClientResources.frame();
			drawn.clear();
		}
		if (door.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.LEFT) {
			if (drawn.add(pos.asLong())) delegate.render(entity, partial, poses, buffers, light, overlay);
			return;
		}

		Direction facing = top.getValue(BlockPSDTop.FACING);
		Direction step = facing.getCounterClockWise();
		BlockPos left = pos.relative(step);
		if (drawn.contains(left.asLong()) || !level.hasChunkAt(left)) return;
		T owner = HibariRailworksFacilities.typeFor(top.getBlock(), type).getBlockEntity(level, left);
		if (owner == null || owner.isRemoved() || !owner.getBlockState().is(top.getBlock())
				|| owner.getBlockState().getValue(BlockPSDTop.FACING) != facing) return;
		BlockState other = level.getBlockState(left.below());
		if (!other.is(door.getBlock()) || other.getValue(BlockPSDAPGDoorBase.SIDE) != EnumSide.LEFT
				|| other.getValue(BlockPSDAPGDoorBase.FACING) != facing) return;

		drawn.add(left.asLong());
		poses.pushPose();
		try {
			poses.translate(step.getStepX(), 0, step.getStepZ());
			delegate.render(owner, partial, poses, buffers, LevelRenderer.getLightColor(level, left), overlay);
		} finally {
			poses.popPose();
		}
	}
}
