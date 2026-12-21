package dev.hibari.door;

import mtr.block.IBlock;
import mtr.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The return follows the row, while SIDE_EXTENDED still describes only the sliding leaves. */
public final class HoshinoApgGlassEndBlock extends HoshinoApgGlassBlock {
	public static final EnumProperty<EnumSide> END = EnumProperty.create("end", EnumSide.class,
			EnumSide.LEFT, EnumSide.RIGHT, EnumSide.MIDDLE);

	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(END);
	}

	@Override public Item asItem() { return HibariRailworksFacilities.HOSHINO_APG_GLASS_END; }

	static BlockState initialEnd(BlockState state, BlockPos pos, Vec3 hit) {
		Direction right = state.getValue(FACING).getClockWise();
		double offset = (hit.x - pos.getX() - 0.5) * right.getStepX() + (hit.z - pos.getZ() - 0.5) * right.getStepZ();
		return state.setValue(END, offset > 0 ? EnumSide.RIGHT : EnumSide.LEFT);
	}

	@Override
	protected BlockState withConnections(BlockState state, BlockState onRight, BlockState onLeft) {
		BlockState result = super.withConnections(state, onRight, onLeft);
		EnumSide doors = result.getValue(SIDE_EXTENDED);
		EnumSide end = state.getValue(END);
		boolean right = joined(state, onRight, doors, EnumSide.LEFT, end);
		boolean left = joined(state, onLeft, doors, EnumSide.RIGHT, end);
		if (right && left) end = EnumSide.MIDDLE;
		else if (right) end = EnumSide.LEFT;
		else if (left) end = EnumSide.RIGHT;
		return result.setValue(END, end);
	}

	private static boolean joined(BlockState state, BlockState neighbor, EnumSide doors, EnumSide side, EnumSide end) {
		if (neighbor == null) return end == EnumSide.MIDDLE || end == side;
		return doors == EnumSide.MIDDLE || doors == side
				|| neighbor.getBlock() instanceof HoshinoApgGlassBlock && aligned(state, neighbor);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape cabinet = super.getShape(state, level, pos, context);
		EnumSide end = state.getValue(END);
		if (end == EnumSide.MIDDLE) return cabinet;
		// The helper uses north-facing coordinates. The return stops at the platform face of the cabinet.
		int x = end == EnumSide.LEFT ? 0 : 12;
		int height = state.getValue(HALF) == DoubleBlockHalf.LOWER ? 16 : 6;
		return Shapes.or(cabinet, IBlock.getVoxelShapeByDirection(x, 0, 5, x + 4, height, 16, state.getValue(FACING)));
	}

	@Override public BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override public BlockState mirror(BlockState state, Mirror mirror) {
		if (mirror == Mirror.NONE) return state;
		return rotate(state, mirror.getRotation(state.getValue(FACING)))
				.setValue(END, swap(state.getValue(END))).setValue(SIDE_EXTENDED, swap(state.getValue(SIDE_EXTENDED)));
	}

	private static EnumSide swap(EnumSide side) {
		return side == EnumSide.LEFT ? EnumSide.RIGHT : side == EnumSide.RIGHT ? EnumSide.LEFT : side;
	}
}
