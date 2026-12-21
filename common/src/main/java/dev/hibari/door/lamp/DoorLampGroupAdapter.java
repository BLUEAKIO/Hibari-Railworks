package dev.hibari.door.lamp;

import mtr.data.RailwayData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Read-only door structure/control ownership. Null means this is not an accepted door anchor. */
public interface DoorLampGroupAdapter {
	Group read(ServerLevel level, RailwayData railway, BlockPos anchor);
	record Group(BlockPos anchor, long platformId, DoorLampRules.Eligibility eligibility) { }
}
