package dev.hibari.door;

//? if mtr4 {
/*
import org.mtr.mod.block.BlockPSDTop;
*/
//? } else {
import mtr.block.BlockPSDTop;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Keep the complete display in Forge's broad phase, even when the cover itself is off screen. */
//? if mtr4 {
/*
abstract class PsdDisplayBlockEntity extends BlockPSDTop.BlockEntityBase {
*/
//? } else {
abstract class PsdDisplayBlockEntity extends BlockPSDTop.TileEntityRouteBase {
//? }
	private final AABB displayBounds;

	//? if mtr4 {
	/*
	PsdDisplayBlockEntity(BlockEntityType<? extends org.mtr.mapping.mapper.BlockEntityExtension> type, BlockPos pos, BlockState state, int below) {
		super(new org.mtr.mapping.holder.BlockEntityType<>(type), new org.mtr.mapping.holder.BlockPos(pos), new org.mtr.mapping.holder.BlockState(state));
	*/
	//? } else {
	PsdDisplayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int below) {
		super(type, pos, state);
	//? }
		// A left cover draws the right half too. Guangzhou glass can also submit the waist and floor.
		displayBounds = new AABB(pos).inflate(1.125, 0.125, 1.125).expandTowards(0, -below, 0);
	}

	// IForgeBlockEntity hook, absent on Fabric.
	public final AABB getRenderBoundingBox() {
		return displayBounds;
	}
}
