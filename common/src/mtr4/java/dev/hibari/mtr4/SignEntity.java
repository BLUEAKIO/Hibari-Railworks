package dev.hibari.mtr4;

import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mapping.mapper.BlockEntityExtension;
import org.mtr.mod.block.BlockPSDTop;

public abstract class SignEntity extends BlockPSDTop.BlockEntityBase {
	private Object lastSnapshot;
	private long platformId;

	protected SignEntity(BlockEntityType<? extends BlockEntityExtension> type, BlockPos pos, BlockState state) {
		super(new org.mtr.mapping.holder.BlockEntityType<>(type), new org.mtr.mapping.holder.BlockPos(pos), new org.mtr.mapping.holder.BlockState(state));
	}

	public final long getPlatformId(Collection<Platform> platforms, DataCache data) {
		if (lastSnapshot != data.identity) {
			lastSnapshot = data.identity;
			platformId = data.nearest(worldPosition.below(2));
		}
		return platformId;
	}
}
