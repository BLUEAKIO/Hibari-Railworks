package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Stores the YMTR opening state for a Hoshino door leaf. */
public final class HoshinoPsdDoorBlockEntity extends RedstoneDoorBlockEntity {
	private long renderFrame = Long.MIN_VALUE;
	private float renderOpen;

	public HoshinoPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), state.getBlock() instanceof HoshinoApgDoorBlock
				? HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE
				: HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE), pos, state);
	}

	/** YMTR getOpen advances animation. Both renderers must share this one sample per frame. */
	public float getOpenForRender(long frame, float elapsed) {
		if (renderFrame != frame) {
			renderFrame = frame;
			renderOpen = Math.max(0, Math.min(getOpen(elapsed), 1));
		}
		return renderOpen;
	}
}
