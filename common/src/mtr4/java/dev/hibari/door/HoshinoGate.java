package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mapping.holder.BlockView;
import org.mtr.mapping.holder.BooleanProperty;
import org.mtr.mapping.holder.ShapeContext;
import org.mtr.mapping.holder.VoxelShape;
import org.mtr.mapping.holder.WorldAccess;
import org.mtr.mapping.tool.HolderBase;
import org.mtr.mod.block.IBlock;

import java.util.List;

public final class HoshinoGate extends HibariRailworksFacilities.HalfDoor {
	public static final BooleanProperty REAR_TRACK = BooleanProperty.of("rear_track");

	@Override public void addBlockProperties(List<HolderBase<?>> properties) {
		super.addBlockProperties(properties);
		properties.add(REAR_TRACK);
	}

	@Override public VoxelShape getOutlineShape2(org.mtr.mapping.holder.BlockState state, BlockView level,
			org.mtr.mapping.holder.BlockPos pos, ShapeContext context) {
		boolean lower = state.data.getValue(HALF.data) == DoubleBlockHalf.LOWER;
		double inset = 4 - HoshinoApgTracks.offset(state.data.getValue(REAR_TRACK.data));
		return IBlock.getVoxelShapeByDirection(0, lower ? 2 : 0, inset - 0.75, 16, lower ? 16 : 4,
				inset + 0.75, IBlock.getStatePropertySafe(state, FACING));
	}

	@Override public org.mtr.mapping.holder.BlockState getStateForNeighborUpdate2(org.mtr.mapping.holder.BlockState state,
			org.mtr.mapping.holder.Direction direction, org.mtr.mapping.holder.BlockState neighbor, WorldAccess level,
			org.mtr.mapping.holder.BlockPos pos, org.mtr.mapping.holder.BlockPos other) {
		var result = super.getStateForNeighborUpdate2(state, direction, neighbor, level, pos, other);
		if (level.data.isClientSide() || !result.data.is(this)) return result;
		return new org.mtr.mapping.holder.BlockState(track(result.data, level.data, pos.data));
	}

	static BlockState track(BlockState state, LevelAccessor level, BlockPos pos) {
		Direction facing = state.getValue(FACING.data);
		BlockPos left = HoshinoApgTracks.leftLeaf(pos, facing, state.getValue(SIDE.data) == EnumSide.LEFT);
		BlockPos first = left.relative(facing.getCounterClockWise());
		BlockPos last = left.relative(facing.getClockWise(), 2);
		boolean shared = shared(level, first, state) || shared(level, last, state);
		if (!shared && (!level.hasChunkAt(first) || !level.hasChunkAt(last))) return state;
		return state.setValue(REAR_TRACK.data, HoshinoApgTracks.rear(left, facing, shared));
	}

	private static boolean shared(LevelAccessor level, BlockPos pos, BlockState door) {
		if (!level.hasChunkAt(pos)) return false;
		BlockState cabinet = level.getBlockState(pos);
		return cabinet.getBlock() instanceof HoshinoCabinet && cabinet.getValue(FACING.data) == door.getValue(FACING.data)
				&& cabinet.getValue(HALF.data) == door.getValue(HALF.data) && cabinet.getValue(SIDE_EXTENDED.data) == EnumSide.MIDDLE;
	}
}
