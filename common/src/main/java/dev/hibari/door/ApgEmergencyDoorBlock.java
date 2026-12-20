package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;

/** APGs have no cover. Only the stationary upper anchor of each leaf needs a renderer. */
public final class ApgEmergencyDoorBlock extends SwingEmergencyDoorBlock implements EntityBlock {
	ApgEmergencyDoorBlock(EmergencyDoorSet doors) {
		super(doors, false);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER && state.getValue(PART) != EmergencyDoorPart.MIDDLE
				? new Anchor(pos, state) : null;
	}

	public static final class Anchor extends EmergencyDoorTopBlockEntity {
		public Anchor(BlockPos pos, BlockState state) {
			super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.MAIN_APG_EMERGENCY_TYPE), pos, state, 1);
		}
	}
}
