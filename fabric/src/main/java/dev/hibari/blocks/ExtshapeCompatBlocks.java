package dev.hibari.blocks;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** Keep Fabric's player-relative placement for the two facing-based shapes. */
final class ExtshapeCompatBlocks {
	private ExtshapeCompatBlocks() { }

	static final class VerticalSlab extends ExtendedShapeBlocks.VerticalSlab {
		VerticalSlab(Properties properties) { super(properties); }

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(FACING, context.getHorizontalDirection().getOpposite());
		}
	}

	static final class QuarterPiece extends ExtendedShapeBlocks.QuarterPiece {
		QuarterPiece(Properties properties) { super(properties); }

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(FACING, context.getHorizontalDirection().getOpposite());
		}
	}
}
