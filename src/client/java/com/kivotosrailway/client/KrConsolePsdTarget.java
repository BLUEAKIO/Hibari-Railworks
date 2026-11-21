package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayFacilities;
import com.kivotosrailway.KrPsdDisplayStyle;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.data.Platform;
import mtr.data.RailwayData;
import mtr.data.Station;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Resolves a clicked KR door, pane or cover to its display family and platform. */
final class KrConsolePsdTarget {
	private KrConsolePsdTarget() {
	}

	static boolean isSupported(Level level, BlockPos pos) {
		return styleAt(level, pos) != null;
	}

	static Target find(Level level, BlockPos hitPos) {
		final KrPsdDisplayStyle style = styleAt(level, hitPos);
		if (style == null) return null;
		if (style == KrPsdDisplayStyle.MAIN_APG) {
			final BlockState state = level.getBlockState(hitPos);
			final BlockPos displayPos = state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
					&& state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
					? hitPos.above() : hitPos;
			return resolve(style, hitPos, state.getValue(BlockPSDTop.FACING).getOpposite(), displayPos);
		}
		for (int offset = 0; offset <= 2; offset++) {
			final BlockPos topPos = hitPos.above(offset);
			final BlockState topState = level.getBlockState(topPos);
			if (!(topState.getBlock() instanceof BlockPSDTop)
					|| styleFromPart(level.getBlockState(topPos.below()).getBlock()) != style
					|| !(level.getBlockEntity(topPos) instanceof BlockPSDTop.TileEntityRouteBase entity)) continue;
			final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
			return resolve(style, platformId, topState.getValue(BlockPSDTop.FACING).getOpposite(), topPos);
		}
		return null;
	}

	private static Target resolve(KrPsdDisplayStyle style, BlockPos platformSearchPos,
			Direction front, BlockPos displayPos) {
		final long platformId = RailwayData.getClosePlatformId(ClientData.PLATFORMS,
				ClientData.DATA_CACHE, platformSearchPos);
		return resolve(style, platformId, front, displayPos);
	}

	private static Target resolve(KrPsdDisplayStyle style, long platformId,
			Direction front, BlockPos displayPos) {
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		return platform == null || station == null ? null :
				new Target(style, station, platform, front, displayPos);
	}

	private static KrPsdDisplayStyle styleAt(Level level, BlockPos pos) {
		final Block block = level.getBlockState(pos).getBlock();
		final KrPsdDisplayStyle direct = styleFromPart(block);
		return direct != null ? direct : block instanceof BlockPSDTop
				? styleFromPart(level.getBlockState(pos.below()).getBlock()) : null;
	}

	private static KrPsdDisplayStyle styleFromPart(Block block) {
		if (block == KivotosRailwayFacilities.PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.PSD_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.PSD_GLASS_END_BLOCK
				|| block == KivotosRailwayFacilities.PSD_GLASS_COLOR_STRIP_BLOCK) return KrPsdDisplayStyle.MAIN_PSD;
		if (block == KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_END_BLOCK) return KrPsdDisplayStyle.LANZHOU;
		if (block == KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_END_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK) return KrPsdDisplayStyle.TOKYU;
		if (block == KivotosRailwayFacilities.APG_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.APG_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.APG_GLASS_END_BLOCK) return KrPsdDisplayStyle.MAIN_APG;
		return null;
	}

	record Target(KrPsdDisplayStyle style, Station station, Platform platform, Direction front, BlockPos displayPos) {
	}
}
