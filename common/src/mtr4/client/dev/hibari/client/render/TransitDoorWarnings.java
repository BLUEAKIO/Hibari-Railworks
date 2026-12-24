package dev.hibari.client.render;

import dev.hibari.client.mixin.VehicleProgressAccessor;
import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import dev.hibari.door.lamp.DoorLampRules;
import dev.hibari.door.lamp.TransitTrainAdapter;
import dev.hibari.door.number.DoorNumbering;
import dev.hibari.door.settings.DoorPair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.mtr.mod.InitClient;
import org.mtr.mod.block.BlockAPGDoor;
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.client.MinecraftClientData;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

public final class TransitDoorWarnings {
	private record Binding(long platformId, long expires) { }
	private static final Map<DoorEntity, Binding> BINDINGS = new WeakHashMap<>();
	private static final TransitTrainAdapter TRAINS = new TransitTrainAdapter();
	private static WeakReference<Level> world = new WeakReference<>(null);
	private static long nextDetection;
	private static long nextPlatforms;
	private static Map<Long, Integer> warnings = Map.of();

	private TransitDoorWarnings() { }

	static void clear() {
		world.clear();
		BINDINGS.clear();
		TRAINS.clear();
		warnings = Map.of();
		nextDetection = nextPlatforms = 0;
	}

	private static long platform(DoorEntity door, Level level) {
		if (world.get() != level) {
			clear();
			world = new WeakReference<>(level);
		}
		long tick = level.getGameTime();
		Binding binding = BINDINGS.get(door);
		if (binding != null && tick < binding.expires()) return binding.platformId();
		BINDINGS.put(door, new Binding(0, tick + 20));
		InitClient.findClosePlatform(new org.mtr.mapping.holder.BlockPos(door.getBlockPos().below()), 5, platform -> {
			for (var route : MinecraftClientData.getInstance().simplifiedRouteIdMap.values()) {
				if (route.getPlatformIndex(platform.getId()) >= 0) {
					BINDINGS.put(door, new Binding(platform.getId(), tick + 20));
					break;
				}
			}
		});
		return BINDINGS.get(door).platformId();
	}

	private static int warnings(long platformId, long tick) {
		if (tick >= nextDetection) {
			var data = MinecraftClientData.getInstance();
			if (tick >= nextPlatforms) {
				TRAINS.clearPlatforms();
				for (var platform : data.platforms) {
					var first = platform.getRandomPosition();
					TRAINS.platform(platform.getId(), first, platform.getOtherPosition(first));
				}
				nextPlatforms = tick + 20;
			}
			for (var vehicle : data.vehicles) {
				if (!vehicle.getIsOnRoute()) continue;
				var extra = vehicle.vehicleExtraData;
				double head = ((VehicleProgressAccessor) vehicle).hibarirail$getRailProgress();
				TRAINS.observe(vehicle.getId(), vehicle.getDepartureIndex(), head, extra.getTotalVehicleLength(),
						vehicle.getSpeed(), extra.getIsCurrentlyManual(), extra.immutablePath);
			}
			warnings = TRAINS.update(tick);
			nextDetection = tick + DoorLampRules.DETECTION_TICKS;
		}
		return warnings.getOrDefault(platformId, 0);
	}

	static boolean lit(Level level, BlockPos anchor) {
		if (!level.hasChunkAt(anchor) || !(level.getBlockEntity(anchor) instanceof DoorEntity first)) return false;
		long platformId = platform(first, level);
		if (platformId == 0) return false;
		float open = (float) first.getDoorValue();
		boolean ordinary = first.warningByDefault()
				? DoorLampRules.lit(DoorLampRules.meaning(DoorLampRules.Eligibility.UNKNOWN, 0, open, open), first.settings(), level.getGameTime())
				: PsdLampRenderer.lit(open);
		return override(first, level, platformId, ordinary);
	}

	public static boolean nativeLamp(DoorEntity entity, boolean ordinary) {
		Level level = entity.getLevel();
		if (level == null) return ordinary;
		BlockPos anchor = DoorNumbering.anchor(level, entity.getBlockPos());
		if (anchor == null || !(level.getBlockEntity(anchor) instanceof DoorEntity first)
				|| !first.settings().enabled(first.warningByDefault())) return ordinary;
		return override(first, level, platform(first, level), ordinary);
	}

	private static boolean override(DoorEntity first, Level level, long platformId, boolean ordinary) {
		if (platformId == 0 || !first.settings().enabled(first.warningByDefault()) || warnings(platformId, level.getGameTime()) == 0) return ordinary;
		BlockPos anchor = first.getBlockPos();
		boolean half = first.getBlockState().getBlock() instanceof BlockAPGDoor;
		if (DoorPair.clicked(level, anchor.above(half ? 1 : 2)) != first) return ordinary;
		BlockPos second = anchor.relative(first.getBlockState().getValue(BlockPSDAPGDoorBase.FACING.data).getClockWise());
		boolean ignoreRedstone = first.settings().ignoreRedstone();
		if (blocked(level, anchor, ignoreRedstone) || blocked(level, second, ignoreRedstone)) return ordinary;
		return DoorLampRules.lit(DoorLampRules.Meaning.TRAIN_WARNING, first.settings(), level.getGameTime());
	}

	private static boolean blocked(Level level, BlockPos lower, boolean ignoreRedstone) {
		return !level.getBlockState(lower).getValue(BlockPSDAPGDoorBase.UNLOCKED.data)
				|| !level.getBlockState(lower.above()).getValue(BlockPSDAPGDoorBase.UNLOCKED.data)
				|| !ignoreRedstone && (level.hasSignal(lower.below(2), Direction.UP) || level.hasSignal(lower.below(3), Direction.UP));
	}
}
