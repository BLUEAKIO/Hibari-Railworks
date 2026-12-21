package dev.hibari.door;

import mtr.block.BlockPSDAPGGlassBase;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock;
import mtr.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A stationary, two-block cabinet. The side property describes the openings it serves. */
public class HoshinoApgGlassBlock extends BlockPSDAPGGlassBase {
	public HoshinoApgGlassBlock() {
		registerDefaultState(defaultBlockState().setValue(SIDE_EXTENDED, EnumSide.SINGLE));
	}

	@Override public Item asItem() { return HibariRailworksFacilities.HOSHINO_APG_GLASS; }
	@Override protected boolean isAPG() { return true; }

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return IBlock.getVoxelShapeByDirection(0, 0, 1, 16,
				state.getValue(HALF) == DoubleBlockHalf.LOWER ? 16 : 6, 5, state.getValue(FACING));
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		// The YMTR glass brush would replace the automatically determined connections.
		return InteractionResult.PASS;
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos from) {
		BlockState updated = super.updateShape(state, direction, neighbor, level, pos, from);
		return !level.isClientSide() && updated.is(this) && direction.getAxis() == state.getValue(FACING).getClockWise().getAxis()
				? connected(updated, level, pos) : updated;
	}

	BlockState connected(BlockState state, LevelAccessor level, BlockPos pos) {
		Direction right = state.getValue(FACING).getClockWise();
		BlockState onRight = neighbor(level, pos.relative(right));
		BlockState onLeft = neighbor(level, pos.relative(right.getOpposite()));
		return withConnections(state, onRight, onLeft);
	}

	// An unloaded neighbor must keep its saved connection, unlike an air block.
	private static BlockState neighbor(LevelAccessor level, BlockPos pos) {
		return level.hasChunkAt(pos) ? level.getBlockState(pos) : null;
	}

	protected BlockState withConnections(BlockState state, BlockState onRight, BlockState onLeft) {
		EnumSide before = state.getValue(SIDE_EXTENDED);
		boolean leftLeaf = accepts(state, onRight, EnumSide.LEFT, before);
		boolean rightLeaf = accepts(state, onLeft, EnumSide.RIGHT, before);
		return state.setValue(SIDE_EXTENDED, leftLeaf ? (rightLeaf ? EnumSide.MIDDLE : EnumSide.LEFT)
				: (rightLeaf ? EnumSide.RIGHT : EnumSide.SINGLE));
	}

	private static boolean accepts(BlockState cabinet, BlockState door, EnumSide side, EnumSide before) {
		if (door == null) return before == EnumSide.MIDDLE || before == side;
		return door.getBlock() instanceof HoshinoApgDoorBlock && door.getValue(BlockPSDAPGDoorBase.SIDE) == side
				&& aligned(cabinet, door);
	}

	protected static boolean aligned(BlockState cabinet, BlockState other) {
		return other.getValue(FACING) == cabinet.getValue(FACING) && other.getValue(HALF) == cabinet.getValue(HALF);
	}
}
