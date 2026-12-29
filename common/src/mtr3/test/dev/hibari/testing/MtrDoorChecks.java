package dev.hibari.testing;

import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static dev.hibari.door.HibariRailworksFacilities.*;

/** Exercise the real items and original MTR entity API after the platform world is reopened. */
final class MtrDoorChecks {
	private static BlockPos position(int i) { return new BlockPos(i * 4, 80, 35); }

	static void creative() {
		//? if 1.19.4 {
		/*
		var client = net.minecraft.client.Minecraft.getInstance();
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(client.level.enabledFeatures(), true, client.level.registryAccess());
        for (var tab : net.minecraft.world.item.CreativeModeTabs.allTabs()) {
		*/
		//? } else {
		for (var tab : CreativeModeTab.TABS) {
		//? }
			if (tab == null || tab.getIconItem().getItem() != MAIN_PSD_DOOR) continue;
			//? if 1.19.4 {
			/*
			var items = new java.util.ArrayList<>(tab.getDisplayItems());

			*/
			//? } else {
			var items = NonNullList.<ItemStack>create();
			tab.fillItemList(items);
			//? }
			if (items.isEmpty() || !items.get(0).is(DOOR_NUMBER_TOOL) || items.stream().anyMatch(s -> s.is(LANZHOU_PSD_DOOR)))
				throw new AssertionError("Unexpected public facilities");
			for (var item : List.of(DOOR_NUMBER_TOOL, MAIN_PSD_DOOR, HOSHINO_PSD_DOOR, TOKYU_PSD_DOOR, GUANGZHOU_PSD_DOOR, MAIN_APG_DOOR)) {
				if (items.stream().filter(s -> s.is(item)).count() != 1) throw new AssertionError("Facilities tab: " + item);
			}
			return;
		}
		throw new AssertionError("Missing railway facilities tab");
	}

	static void place(ServerPlayer player) {
		var level = player.getLevel();
		player.teleportTo(level, 11, 80, 24, 180, 0);
		var doors = List.of(MAIN_PSD_DOOR, HOSHINO_PSD_DOOR, LANZHOU_PSD_DOOR, TOKYU_PSD_DOOR, GUANGZHOU_PSD_DOOR, MAIN_APG_DOOR);
		for (int i = 0; i < doors.size(); i++) {
			var pos = position(i);
			var item = doors.get(i);
			var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()), Direction.UP, pos.below(), false);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
			if (!item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction()) throw new AssertionError("Placement: " + item);
			for (var lower : List.of(pos, pos.east())) {
				if (level.getBlockState(lower).getBlock().asItem() != item || level.isEmptyBlock(lower.above(2)) != (item == MAIN_APG_DOOR))
					throw new AssertionError("Structure: " + lower);
			}
			level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
		}
		player.teleportTo(level, 11, 80, 23, 0, 2);
	}

	static void verify(Level level, boolean open) {
		for (int i = 0; i < 6; i++) {
			var pos = position(i);
			for (var part : List.of(pos, pos.east(), pos.above(), pos.east().above())) {
				if (!(level.getBlockEntity(part) instanceof TileEntityPSDAPGDoorBase door) || door.isOpen() != open)
					throw new AssertionError("Expected open=" + open + " at " + part + " on " + (level.isClientSide ? "client" : "server"));
			}
		}
	}

	static void control(Level level, int value) {
		for (int i = 0; i < 6; i++) {
			var pos = position(i);
			for (var part : List.of(pos, pos.east(), pos.above(), pos.east().above())) {
				((TileEntityPSDAPGDoorBase) level.getBlockEntity(part)).setOpen(value);
			}
		}
	}

	static void lock(Level level, boolean locked) {
		for (int i = 0; i < 6; i++) {
			var pos = position(i).above();
			level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(BlockPSDAPGDoorBase.UNLOCKED, !locked));
			if (!locked) level.setBlockAndUpdate(position(i).below(), Blocks.STONE.defaultBlockState());
		}
	}
}
