package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import mtr.data.DataCache;
import mtr.data.Platform;
import mtr.data.RailwayData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/** A contiguous, same-platform row of KR display faces. Never groups by color or route name. */
public final class KrPsdDoorGroup {
	private static final int MAX_SCAN = 127;

	private KrPsdDoorGroup() {
	}

	public record Range(BlockPos first, BlockPos last) {
		public Range {
			first = first.immutable();
			last = last.immutable();
		}

		public int length() {
			return Math.abs(first.getX() - last.getX()) + Math.abs(first.getZ() - last.getZ()) + 1;
		}
	}

	public static Range find(Level level, BlockPos displayPos, KrPsdDisplayData.Scope scope,
			Set<Platform> platforms, DataCache cache) {
		if (!member(level, displayPos, scope, platforms, cache)) return null;
		final Direction side = scope.facing().getClockWise();
		BlockPos first = displayPos;
		BlockPos last = displayPos;
		for (int i = 1; i <= MAX_SCAN; i++) {
			final BlockPos candidate = displayPos.relative(side, i);
			if (!member(level, candidate, scope, platforms, cache)) break;
			last = candidate;
		}
		for (int i = 1; i <= MAX_SCAN; i++) {
			final BlockPos candidate = displayPos.relative(side.getOpposite(), i);
			if (!member(level, candidate, scope, platforms, cache)) break;
			first = candidate;
		}
		return new Range(first, last);
	}

	private static boolean member(Level level, BlockPos pos, KrPsdDisplayData.Scope scope,
			Set<Platform> platforms, DataCache cache) {
		if (!level.hasChunkAt(pos)) return false;
		final BlockState state = level.getBlockState(pos);
		if (scope.style() == KrPsdDisplayStyle.MAIN_APG) {
			if (!matches(scope.style(), state.getBlock()) || !state.hasProperty(BlockPSDTop.FACING)
					|| state.getValue(BlockPSDTop.FACING).getOpposite() != scope.facing()) return false;
		} else if (!(state.getBlock() instanceof BlockPSDTop) || !state.hasProperty(BlockPSDTop.FACING)
				|| state.getValue(BlockPSDTop.FACING).getOpposite() != scope.facing()
				|| !matches(scope.style(), level.getBlockState(pos.below()).getBlock())) return false;
		return RailwayData.getClosePlatformId(platforms, cache, pos) == scope.platformId();
	}

	private static boolean matches(KrPsdDisplayStyle style, Block block) {
		return switch (style) {
			case MAIN_PSD -> block == KivotosRailwayFacilities.PSD_DOOR_BLOCK
					|| block == KivotosRailwayFacilities.PSD_GLASS_BLOCK
					|| block == KivotosRailwayFacilities.PSD_GLASS_END_BLOCK
					|| block == KivotosRailwayFacilities.PSD_GLASS_COLOR_STRIP_BLOCK;
			case MAIN_APG -> block == KivotosRailwayFacilities.APG_DOOR_BLOCK
					|| block == KivotosRailwayFacilities.APG_GLASS_BLOCK
					|| block == KivotosRailwayFacilities.APG_GLASS_END_BLOCK;
			case LANZHOU -> block == KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK
					|| block == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_BLOCK
					|| block == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_END_BLOCK;
			case TOKYU -> block == KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK
					|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_BLOCK
					|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_END_BLOCK
					|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK;
		};
	}
}
