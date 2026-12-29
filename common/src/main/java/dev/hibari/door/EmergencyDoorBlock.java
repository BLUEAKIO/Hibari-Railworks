package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

/** Manual glass and end doors share this entry point, independent of YMTR sliding-door controls. */
public abstract class EmergencyDoorBlock extends HorizontalDirectionalBlock {
	private final EmergencyDoorAccess access;

	protected EmergencyDoorBlock(Properties properties, double rearInset) {
		super(properties);
		access = new EmergencyDoorAccess(rearInset);
		registerDefaultState(defaultBlockState().setValue(BlockStateProperties.OPEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, BlockStateProperties.OPEN);
	}

	@Override
	public final InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (player.isSpectator() || !player.isAlive()) return InteractionResult.FAIL;
		// Let vanilla dispatch to the off hand instead of consuming an empty main-hand click.
		if (hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty() && isKey(player.getOffhandItem())) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer user)
				//? if <1.20 {
				/*
				|| user.getLevel() != server || !server.mayInteract(user, pos)) return InteractionResult.FAIL;
				*/
				//? } else {
				|| user.serverLevel() != server || !server.mayInteract(user, pos)) return InteractionResult.FAIL;
				//? }

		var action = access.decide(closedPosition(pos, state), state.getValue(FACING), state.getValue(BlockStateProperties.OPEN),
				user.position(), isKey(user.getItemInHand(hand)));
		if (action == EmergencyDoorAccess.Action.KEY_REQUIRED) {
			//? if <1.19 {
			/*
			user.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent("message.hibarirail.emergency_door_key_required"), true);
			*/
			//? } else {
			user.displayClientMessage(Component.translatable("message.hibarirail.emergency_door_key_required"), true);
			//? }
		} else {
			setOpenTarget(server, user, pos, state, action == EmergencyDoorAccess.Action.OPEN);
		}
		return InteractionResult.CONSUME;
	}

	private static boolean isKey(ItemStack stack) {
		return !stack.isEmpty() && stack.is(HibariRailworksFacilities.UTILITY_KEY);
	}

	protected abstract BlockPos closedPosition(BlockPos pos, BlockState state);

	/** Apply OPEN to the whole leaf without rotating its closed FACING. */
	protected abstract void setOpenTarget(ServerLevel level, ServerPlayer user, BlockPos pos, BlockState state, boolean open);
}
