package dev.hibari.mtr4;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.mtr.core.data.Position;

public final class Platform {
	public final long id;
	public final String name;
	final org.mtr.core.data.Platform source;

	Platform(org.mtr.core.data.Platform platform) {
		source = platform;
		id = platform.getId();
		name = platform.getName();
	}

	private static BlockPos pos(Position value) {
		return new BlockPos((int)value.getX(), (int)value.getY(), (int)value.getZ());
	}

	public List<BlockPos> getOrderedPositions(BlockPos anchor, boolean reverse) {
		Position first = source.getRandomPosition();
		BlockPos a = pos(first), b = pos(source.getOtherPosition(first));
		return (anchor.distSqr(a) <= anchor.distSqr(b)) != reverse ? List.of(a,b) : List.of(b,a);
	}
}
