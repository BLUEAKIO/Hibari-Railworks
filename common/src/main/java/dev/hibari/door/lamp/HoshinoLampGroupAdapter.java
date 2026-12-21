package dev.hibari.door.lamp;

import dev.hibari.door.HoshinoApgDoorBlock;
import dev.hibari.door.HoshinoPsdDoorBlock;
import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import dev.hibari.door.HoshinoPsdTopBlock;
import dev.hibari.door.HoshinoPsdTopBlockEntity;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import mtr.data.DataCache;
import mtr.data.Platform;
import mtr.data.RailwayData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Set;

/** Only Hoshino opts into train warning. The anchor is the left lower leaf. */
public final class HoshinoLampGroupAdapter implements DoorLampGroupAdapter {
	@Override
	public Group read(ServerLevel level, RailwayData railway, BlockPos anchor) {
		if (!level.hasChunkAt(anchor)) return null;
		BlockState first = level.getBlockState(anchor);
		if (!isAnchor(first)) return null;
		DoorLampRules.Eligibility control = control(level, anchor, first);
		if (control == DoorLampRules.Eligibility.UNKNOWN) return unknown(anchor);
		long platformId = first.getBlock() instanceof HoshinoApgDoorBlock
				? apgPlatformId(anchor, railway.platforms, railway.dataCache)
				: ((HoshinoPsdTopBlockEntity) level.getBlockEntity(anchor.above(2))).getPlatformId(railway.platforms, railway.dataCache);
		return new Group(anchor.immutable(), platformId, control);
	}

	// An APG has no cover. Sample at the same height as the PSD and use YMTR's position cache on both sides.
	public static long apgPlatformId(BlockPos anchor, Set<Platform> platforms, DataCache cache) {
		return RailwayData.getClosePlatformId(platforms, cache, anchor.above(2));
	}

	private static boolean isAnchor(BlockState state) {
		return (state.getBlock() instanceof HoshinoPsdDoorBlock || state.getBlock() instanceof HoshinoApgDoorBlock)
				&& state.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.LOWER
				&& state.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.LEFT;
	}

	/** The client may suppress a stale warning immediately when it receives a lock/control block update. */
	public static DoorLampRules.Eligibility control(Level level, BlockPos anchor) {
		if (!level.hasChunkAt(anchor)) return DoorLampRules.Eligibility.UNKNOWN;
		BlockState first = level.getBlockState(anchor);
		return isAnchor(first) ? control(level, anchor, first) : DoorLampRules.Eligibility.UNKNOWN;
	}

	private static DoorLampRules.Eligibility control(Level level, BlockPos anchor, BlockState first) {
		int rows = first.getBlock() instanceof HoshinoApgDoorBlock ? 2 : 3;
		Direction facing = first.getValue(BlockPSDAPGDoorBase.FACING);
		BlockPos second = anchor.relative(facing.getClockWise());
		boolean locked = false;
		boolean redstone = false;
		for (int leaf = 0; leaf < 2; leaf++) {
			BlockPos lower = leaf == 0 ? anchor : second;
			for (int height = 0; height < rows; height++) {
				BlockPos pos = lower.above(height);
				if (!level.hasChunkAt(pos)) return DoorLampRules.Eligibility.UNKNOWN;
				BlockState state = level.getBlockState(pos);
				if (height == 2) {
					if (!(state.getBlock() instanceof HoshinoPsdTopBlock)
							|| state.getValue(BlockPSDTop.FACING) != facing
							|| !(level.getBlockEntity(pos) instanceof HoshinoPsdTopBlockEntity)) return DoorLampRules.Eligibility.UNKNOWN;
				} else {
					if (state.getBlock() != first.getBlock() || state.getValue(BlockPSDAPGDoorBase.FACING) != facing
							|| state.getValue(BlockPSDAPGDoorBase.HALF) != (height == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
							|| state.getValue(BlockPSDAPGDoorBase.SIDE) != (leaf == 0 ? EnumSide.LEFT : EnumSide.RIGHT)
							|| !(level.getBlockEntity(pos) instanceof HoshinoPsdDoorBlockEntity entity)) return DoorLampRules.Eligibility.UNKNOWN;
					locked |= !state.getValue(BlockPSDAPGDoorBase.UNLOCKED);
					redstone |= entity.isOpenedByRedstone();
				}
			}
		}
		return DoorLampRules.eligibility(true, locked, redstone);
	}

	private static Group unknown(BlockPos anchor) {
		return new Group(anchor.immutable(), 0, DoorLampRules.Eligibility.UNKNOWN);
	}
}
