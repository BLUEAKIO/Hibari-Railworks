package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Stationary render anchor: the cover for a PSD, the upper row for an APG. */
public abstract class EmergencyDoorTopBlockEntity extends PsdDisplayBlockEntity {
	//? if mtr4 {
	/*
	EmergencyDoorTopBlockEntity(BlockEntityType<? extends org.mtr.mapping.mapper.BlockEntityExtension> type, BlockPos pos, BlockState state) {
	*/
	//? } else {
	EmergencyDoorTopBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
	//? }
		this(type, pos, state, 2);
	}

	//? if mtr4 {
	/*
	EmergencyDoorTopBlockEntity(BlockEntityType<? extends org.mtr.mapping.mapper.BlockEntityExtension> type, BlockPos pos, BlockState state, int below) {
	*/
	//? } else {
	EmergencyDoorTopBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int below) {
	//? }
		super(type, pos, state, below);
	}

	private long changedAt;
	private int previousStep, lastStep = -1;

	/** Interpolate only adjacent server steps. Loading an already open gate must not replay it. */
	public float emergencyStep(int step, long time, float partial) {
		if (lastStep != step) {
			previousStep = lastStep >= 0 && Math.abs(lastStep - step) == 1 ? lastStep : step;
			lastStep = step;
			changedAt = time;
		}
		return time == changedAt ? previousStep + (lastStep - previousStep) * partial : lastStep;
	}
}
