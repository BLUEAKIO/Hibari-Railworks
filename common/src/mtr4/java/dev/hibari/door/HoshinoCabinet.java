package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.mtr.mapping.holder.ActionResult;
import org.mtr.mapping.holder.BlockHitResult;
import org.mtr.mapping.holder.BlockView;
import org.mtr.mapping.holder.EnumProperty;
import org.mtr.mapping.holder.Hand;
import org.mtr.mapping.holder.Item;
import org.mtr.mapping.holder.PlayerEntity;
import org.mtr.mapping.holder.ShapeContext;
import org.mtr.mapping.holder.VoxelShape;
import org.mtr.mapping.holder.World;
import org.mtr.mapping.holder.WorldAccess;
import org.mtr.mapping.tool.HolderBase;
import org.mtr.mod.block.BlockPSDAPGGlassBase;
import org.mtr.mod.block.IBlock;

import java.util.List;

public class HoshinoCabinet extends BlockPSDAPGGlassBase {
	@Override public Item asItem2() { return HibariRailworksFacilities.itemFor(this); }
	@Override protected boolean isAPG() { return true; }

	@Override public ActionResult onUse2(org.mtr.mapping.holder.BlockState state, World world,
			org.mtr.mapping.holder.BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		return ActionResult.PASS;
	}

	@Override public VoxelShape getOutlineShape2(org.mtr.mapping.holder.BlockState state, BlockView level,
			org.mtr.mapping.holder.BlockPos pos, ShapeContext context) {
		int height = state.data.getValue(HALF.data) == DoubleBlockHalf.LOWER ? 16 : 6;
		var facing = IBlock.getStatePropertySafe(state, FACING);
		VoxelShape body = IBlock.getVoxelShapeByDirection(0, 0, 1, 16, height, 5, facing);
		if (!(this instanceof End)) return body;
		EnumSide end = state.data.getValue(End.RETURN.data);
		if (end == EnumSide.MIDDLE) return body;
		int start = end == EnumSide.LEFT ? 0 : 12;
		return new VoxelShape(Shapes.or(body.data, IBlock.getVoxelShapeByDirection(start, 0, 5, start + 4, height, 16, facing).data));
	}

	BlockState initial(BlockState state, LevelAccessor level, BlockPos pos, Vec3 hit) {
		if (this instanceof End) {
			Direction right = state.getValue(FACING.data).getClockWise();
			double offset = (hit.x - pos.getX() - 0.5) * right.getStepX() + (hit.z - pos.getZ() - 0.5) * right.getStepZ();
			state = state.setValue(End.RETURN.data, offset > 0 ? EnumSide.RIGHT : EnumSide.LEFT);
		}
		return connected(state, level, pos);
	}

	@Override public org.mtr.mapping.holder.BlockState getStateForNeighborUpdate2(org.mtr.mapping.holder.BlockState state,
			org.mtr.mapping.holder.Direction direction, org.mtr.mapping.holder.BlockState neighbor, WorldAccess level,
			org.mtr.mapping.holder.BlockPos pos, org.mtr.mapping.holder.BlockPos other) {
		var result = super.getStateForNeighborUpdate2(state, direction, neighbor, level, pos, other);
		if (level.data.isClientSide() || !result.data.is(this)) return result;
		return new org.mtr.mapping.holder.BlockState(connected(result.data, level.data, pos.data));
	}

	private BlockState connected(BlockState state, LevelAccessor level, BlockPos pos) {
		Direction right = state.getValue(FACING.data).getClockWise();
		BlockState onRight = neighbor(level, pos.relative(right));
		BlockState onLeft = neighbor(level, pos.relative(right.getOpposite()));
		boolean leftLeaf = accepts(state, onRight, EnumSide.LEFT);
		boolean rightLeaf = accepts(state, onLeft, EnumSide.RIGHT);
		BlockState result = state.setValue(SIDE_EXTENDED.data, leftLeaf ? (rightLeaf ? EnumSide.MIDDLE : EnumSide.LEFT)
				: (rightLeaf ? EnumSide.RIGHT : EnumSide.SINGLE));
		if (!(this instanceof End)) return result;
		EnumSide end = state.getValue(End.RETURN.data);
		boolean joinedRight = onRight == null ? end != EnumSide.RIGHT : leftLeaf || alignedCabinet(state, onRight);
		boolean joinedLeft = onLeft == null ? end != EnumSide.LEFT : rightLeaf || alignedCabinet(state, onLeft);
		if (joinedRight && joinedLeft) end = EnumSide.MIDDLE;
		else if (joinedRight) end = EnumSide.LEFT;
		else if (joinedLeft) end = EnumSide.RIGHT;
		return result.setValue(End.RETURN.data, end);
	}

	private static BlockState neighbor(LevelAccessor level, BlockPos pos) {
		return level.hasChunkAt(pos) ? level.getBlockState(pos) : null;
	}

	private static boolean alignedCabinet(BlockState state, BlockState other) {
		return other.getBlock() instanceof HoshinoCabinet && aligned(state, other);
	}

	private static boolean accepts(BlockState state, BlockState other, EnumSide side) {
		if (other == null) return state.getValue(SIDE_EXTENDED.data) == EnumSide.MIDDLE || state.getValue(SIDE_EXTENDED.data) == side;
		return other.getBlock() instanceof HoshinoGate && other.getValue(SIDE.data) == side && aligned(state, other);
	}

	private static boolean aligned(BlockState state, BlockState other) {
		return other.getValue(FACING.data) == state.getValue(FACING.data) && other.getValue(HALF.data) == state.getValue(HALF.data);
	}

	static final class End extends HoshinoCabinet {
		private static final EnumProperty<EnumSide> RETURN = EnumProperty.of("end", EnumSide.class, List.of(EnumSide.LEFT, EnumSide.RIGHT, EnumSide.MIDDLE));

		@Override public void addBlockProperties(List<HolderBase<?>> properties) {
			super.addBlockProperties(properties);
			properties.add(RETURN);
		}
	}
}
