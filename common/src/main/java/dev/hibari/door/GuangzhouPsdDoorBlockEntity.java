package dev.hibari.door;

import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import dev.hibari.door.waist.GuangzhouDoorWaist;
import dev.hibari.common.LegacyIdentifiers;
import dev.hibari.door.waist.GuangzhouWaistLayouts;
import dev.hibari.station.LinePowerSupply;
import net.minecraft.world.level.block.state.BlockState;

/** Records manual redstone control without overriding YMTR train integration. */
public final class GuangzhouPsdDoorBlockEntity extends RedstoneDoorBlockEntity {
	private GuangzhouDoorWaist.Selection waistSelection = GuangzhouDoorWaist.DEFAULT_SELECTION;
	private long waistTick = Long.MIN_VALUE;

	public GuangzhouDoorWaist.Selection waistSelection() { return waistSelection; }

	public void setWaistSelection(GuangzhouDoorWaist.Selection value) {
		if (waistSelection.equals(value)) return;
		waistSelection = value; setChanged(); syncData();
	}

	/** Both YMTR ticker entry points share a once-per-tick guard. */
	public void tickWaist(ServerLevel serverLevel) {
		if (waistTick == serverLevel.getGameTime()) return;
		waistTick = serverLevel.getGameTime();
		var state = getBlockState();
		if (state.getValue(BlockPSDAPGDoorBase.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
				&& state.getValue(BlockPSDAPGDoorBase.SIDE) == mtr.block.IBlock.EnumSide.LEFT) {
			GuangzhouWaistLayouts.get(serverLevel).tick(serverLevel, this);
		}
	}

	@Override public void redstoneTick() {
		super.redstoneTick();
		if (level instanceof ServerLevel serverLevel) tickWaist(serverLevel);
	}

	public GuangzhouPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE, pos, state);
	}

	@Override
	public void readCompoundTag(CompoundTag tag) {
		super.readCompoundTag(tag);
		String key = "hibarirail_waist";
		if (!tag.contains(key)) key = tag.getAllKeys().stream().filter(LegacyIdentifiers::waistKey).findFirst().orElse(key);
		CompoundTag waist = tag.getCompound(key);
		waistSelection = new GuangzhouDoorWaist.Selection(waist.getLong("platform"),
				LinePowerSupply.byId(waist.getString("supply")).orElse(LinePowerSupply.DEFAULT),
				Math.max(0, waist.getInt("index")), Math.max(0, waist.getLong("version")));
	}

	@Override
	public void writeCompoundTag(CompoundTag tag) {
		super.writeCompoundTag(tag);
		CompoundTag waist = new CompoundTag();
		waist.putLong("platform", waistSelection.platformId()); waist.putString("supply", waistSelection.supply().id());
		waist.putInt("index", waistSelection.index()); waist.putLong("version", waistSelection.layoutVersion());
		tag.put("hibarirail_waist", waist);
	}
}
