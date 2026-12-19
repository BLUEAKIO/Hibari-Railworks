package dev.hibari.mtr4;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.mod.block.IBlock;

public final class Shapes {
	private Shapes() {}
	public static VoxelShape directional(double x, double y, double z, double u, double v, double w, Direction facing) {
		return IBlock.getVoxelShapeByDirection(x,y,z,u,v,w,org.mtr.mapping.holder.Direction.convert(facing)).data;
	}
}
