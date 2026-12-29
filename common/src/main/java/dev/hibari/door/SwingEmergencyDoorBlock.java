package dev.hibari.door;

//? if mtr4 {
/*
import org.mtr.mod.block.BlockPSDTop;
*/
//? } else {
import mtr.block.BlockPSDTop;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if <1.19 {
/*
import java.util.Random;
*/
//? } else {
import net.minecraft.util.RandomSource;
//? }
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
//? if >=1.20.4 {
/*
import net.minecraft.world.level.LevelReader;
*/
//? }
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
import static dev.hibari.door.EmergencyDoorShapes.STEPS;
import static dev.hibari.door.EmergencyDoorShapes.collisionStep;

/** The lower left cell drives both leaves. Only the part actually swinging into air occupies an extra cell. */
public class SwingEmergencyDoorBlock extends EmergencyDoorBlock {
	//? if >=1.20.4 {
	/*
	@Override protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.HorizontalDirectionalBlock> codec() { return com.mojang.serialization.MapCodec.unit(this); }
	*/
	//? }
	public static final EnumProperty<EmergencyDoorPart> PART = EnumProperty.create("part", EmergencyDoorPart.class);
	public static final IntegerProperty STEP = IntegerProperty.create("step", 0, STEPS);
	//? if <1.20 {
	/*
	@Override
	public PushReaction getPistonPushReaction(BlockState state) { return PushReaction.BLOCK; }

	*/
	//? }
	private static final int SYNC = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS;
	private static final DoubleBlockHalf LOWER = DoubleBlockHalf.LOWER;
	private static final DoubleBlockHalf UPPER = DoubleBlockHalf.UPPER;
	final EmergencyDoorSet doors;
	private final boolean extension;

	SwingEmergencyDoorBlock(EmergencyDoorSet doors, boolean extension) {
		//? if <1.20 {
		/*
		super(Properties.of(net.minecraft.world.level.material.Material.METAL).strength(2).noOcclusion().dynamicShape(), doors.shapes.inset);
		*/
		//? } else {
		super(Properties.of().strength(2).noOcclusion().dynamicShape().pushReaction(PushReaction.BLOCK), doors.shapes.inset);
		//? }
		this.doors = doors;
		this.extension = extension;
		registerDefaultState(defaultBlockState().setValue(PART, EmergencyDoorPart.LEFT)
				.setValue(DOUBLE_BLOCK_HALF, LOWER).setValue(STEP, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(PART, DOUBLE_BLOCK_HALF, STEP);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shapeAt(state, state.getValue(STEP));
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shapeAt(state, collisionStep(state.getValue(STEP)));
	}

	private VoxelShape shapeAt(BlockState state, int step) {
		return doors.shapes.slice(state.getValue(PART), state.getValue(FACING), step, extension,
				doors.cover == null && state.getValue(DOUBLE_BLOCK_HALF) == UPPER);
	}

	@Override
	//? if >=1.20.4 {
	/*
	public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
	*/
	//? } else {
	public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
	//? }
		return new ItemStack(doors.item(state.getValue(PART)));
	}


	public int inset() { return doors.shapes.inset; }

	public static boolean supports(BlockState state, BlockState cover) {
		return state.getBlock() instanceof SwingEmergencyDoorBlock door && !door.extension
				&& state.getValue(DOUBLE_BLOCK_HALF) == UPPER && door.isCover(cover, state.getValue(FACING));
	}

	@Override
	protected BlockPos closedPosition(BlockPos pos, BlockState state) {
		return extension ? pos.relative(state.getValue(FACING)) : pos;
	}

	private boolean matches(BlockState state, Direction facing, EmergencyDoorPart part, DoubleBlockHalf half) {
		return state.is(doors.body) && state.getValue(FACING) == facing
				&& state.getValue(PART) == part && state.getValue(DOUBLE_BLOCK_HALF) == half;
	}

	private boolean isCover(BlockState state, Direction facing) {
		//? if mtr4 {
		/*
		return doors.cover != null && state.is(doors.cover) && state.getValue(BlockPSDTop.FACING.data) == facing;
		*/
		//? } else {
		return doors.cover != null && state.is(doors.cover) && state.getValue(BlockPSDTop.FACING) == facing;
		//? }
	}

	private boolean belongs(BlockState extra, BlockState body) {
		return extra.is(doors.swing)
				&& matches(body, extra.getValue(FACING), extra.getValue(PART), extra.getValue(DOUBLE_BLOCK_HALF));
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
			BlockPos pos, BlockPos neighborPos) {
		Direction facing = state.getValue(FACING);
		if (extension) {
			return direction == facing && !belongs(state, neighbor) ? Blocks.AIR.defaultBlockState() : state;
		}
		EmergencyDoorPart part = state.getValue(PART);
		DoubleBlockHalf half = state.getValue(DOUBLE_BLOCK_HALF);
		boolean valid = true;
		if (direction == Direction.UP && half == UPPER) {
			valid = doors.cover == null || isCover(neighbor, facing);
		} else if (direction == Direction.UP || direction == Direction.DOWN && half == UPPER) {
			valid = matches(neighbor, facing, part, half == LOWER ? UPPER : LOWER);
		} else if (direction.getAxis() == facing.getClockWise().getAxis()) {
			int adjacent = part.column + (direction == facing.getClockWise() ? 1 : -1);
			if (adjacent >= 0 && adjacent < part.width) valid = matches(neighbor, facing, part.at(adjacent), half);
		}
		return valid ? state : Blocks.AIR.defaultBlockState();
	}

	@Override
	//? if >=1.20.4 {
	/*
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
	*/
	//? } else {
	public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
	//? }
		if (extension && level instanceof ServerLevel server) {
			BlockPos body = closedPosition(pos, state);
			if (server.mayInteract(player, body) && belongs(state, level.getBlockState(body))) level.removeBlock(body, false);
		}
		//? if >=1.20.4 {
		/*
		return super.playerWillDestroy(level, pos, state, player);
		*/
		//? } else {
		super.playerWillDestroy(level, pos, state, player);
		//? }
	}

	@Override
	protected void setOpenTarget(ServerLevel level, ServerPlayer user, BlockPos pos, BlockState state, boolean open) {
		Direction facing = state.getValue(FACING);
		EmergencyDoorPart part = state.getValue(PART);
		BlockPos body = closedPosition(pos, state);
		if (extension && !belongs(state, level.getBlockState(body))) return;
		BlockPos anchor = part.anchor(state.getValue(DOUBLE_BLOCK_HALF) == UPPER ? body.below() : body, facing);
		Group group = new Group(anchor, facing, part.at(0));
		if (!group.loaded(level) || !group.complete(level, user) || !group.clear(level, user, open)) {
			//? if <1.19 {
			/*
			user.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent("message.hibarirail.emergency_door_blocked"), true);
			*/
			//? } else {
			user.displayClientMessage(Component.translatable("message.hibarirail.emergency_door_blocked"), true);
			//? }
			return;
		}
		group.apply(level, level.getBlockState(anchor).getValue(STEP), open);
		//? if <1.18 {
		/*
		level.getBlockTicks().scheduleTick(anchor, doors.body, 1);
		*/
		//? } else {
		level.scheduleTick(anchor, doors.body, 1);
		//? }
	}

	@Override
	//? if <1.19 {
	/*
	public void tick(BlockState state, ServerLevel level, BlockPos pos, Random random) {
	*/
	//? } else {
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
	//? }
		EmergencyDoorPart part = state.getValue(PART);
		if (extension || part.column != 0 || state.getValue(DOUBLE_BLOCK_HALF) != LOWER) return;
		Group group = new Group(pos, state.getValue(FACING), part);
		int step = state.getValue(STEP);
		boolean open = state.getValue(OPEN);
		int next = step + (open ? 1 : -1);
		if (next < 0 || next > STEPS) return;
		if (!group.loaded(level)) {
			//? if <1.18 {
			/*
			level.getBlockTicks().scheduleTick(pos, this, 20);
			*/
			//? } else {
			level.scheduleTick(pos, this, 20);
			//? }
			return;
		}
		if (!group.complete(level, null)) return;
		if (!group.hasSwingSpace(level, next)) {
			// A solid block may have been placed after the initial clearance check.
			//? if <1.18 {
			/*
			level.getBlockTicks().scheduleTick(pos, this, 5);
			*/
			//? } else {
			level.scheduleTick(pos, this, 5);
			//? }
			return;
		}
		group.apply(level, next, open);
		//? if <1.18 {
		/*
		if (next != (open ? STEPS : 0)) level.getBlockTicks().scheduleTick(pos, this, 1);
		*/
		//? } else {
		if (next != (open ? STEPS : 0)) level.scheduleTick(pos, this, 1);
		//? }
	}

	private final class Group {
		private final BlockPos anchor;
		private final Direction facing;
		private final EmergencyDoorPart first;

		Group(BlockPos anchor, Direction facing, EmergencyDoorPart first) {
			this.anchor = anchor;
			this.facing = facing;
			this.first = first;
		}

		BlockPos column(int i) { return anchor.relative(facing.getClockWise(), i); }

		boolean loaded(ServerLevel level) {
			for (int i = 0; i < first.width; i++) {
				BlockPos lower = column(i);
				if (!level.hasChunkAt(lower) || !level.hasChunkAt(lower.relative(facing.getOpposite()))) return false;
			}
			return true;
		}

		boolean complete(ServerLevel level, ServerPlayer user) {
			for (int i = 0; i < first.width; i++) {
				BlockPos lower = column(i);
				if (!matches(level.getBlockState(lower), facing, first.at(i), LOWER)
						|| !matches(level.getBlockState(lower.above()), facing, first.at(i), UPPER)
						|| (doors.cover != null && !isCover(level.getBlockState(lower.above(2)), facing))) return false;
				if (user != null && (!level.mayInteract(user, lower) || !level.mayInteract(user, lower.above()))) return false;
			}
			return true;
		}

		boolean clear(ServerLevel level, ServerPlayer user, boolean open) {
			int step = level.getBlockState(anchor).getValue(STEP);
			int target = open ? STEPS : 0;
			for (int i = 0; i < first.width; i++) {
				BlockPos front = column(i).relative(facing.getOpposite());
				for (int y = 0; y < 2; y++) {
					BlockPos cell = front.above(y);
					if (!level.getWorldBorder().isWithinBounds(cell) || !level.mayInteract(user, cell)) return false;
					if (free(level, cell)) continue;
					for (int s = Math.min(step, target); s <= Math.max(step, target); s++) {
						if (projects(first.at(i), s)) return false;
					}
				}
			}
			return true;
		}

		boolean free(ServerLevel level, BlockPos front) {
			BlockState existing = level.getBlockState(front);
			return existing.isAir() || belongs(existing, level.getBlockState(front.relative(facing)));
		}

		// A tip can be selectable before it is solid, or solid before the model reaches it.
		boolean projects(EmergencyDoorPart part, int step) {
			return !doors.shapes.slice(part, facing, step, true).isEmpty()
					|| !doors.shapes.slice(part, facing, collisionStep(step), true).isEmpty();
		}

		boolean hasSwingSpace(ServerLevel level, int next) {
			for (int i = 0; i < first.width; i++) {
				if (!projects(first.at(i), next)) continue;
				BlockPos front = column(i).relative(facing.getOpposite());
				if (!free(level, front) || !free(level, front.above())) return false;
			}
			return true;
		}

		void apply(ServerLevel level, int step, boolean open) {
			for (int i = 0; i < first.width; i++) {
				boolean projects = projects(first.at(i), step);
				for (int y = 0; y < 2; y++) {
					BlockPos body = column(i).above(y);
					BlockState state = level.getBlockState(body).setValue(STEP, step).setValue(OPEN, open);
					level.setBlock(body, state, SYNC);
					BlockPos front = body.relative(facing.getOpposite());
					BlockState old = level.getBlockState(front);
					if (projects && (old.isAir() || belongs(old, state))) {
						level.setBlock(front, doors.swing.withPropertiesOf(state), SYNC);
					} else if (!projects && belongs(old, state)) {
						level.setBlock(front, Blocks.AIR.defaultBlockState(), SYNC);
					}
				}
			}
		}
	}
}
