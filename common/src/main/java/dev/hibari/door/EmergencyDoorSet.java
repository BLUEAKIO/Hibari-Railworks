package dev.hibari.door;

//? if mtr4 {
/*
import org.mtr.mod.block.BlockPSDTop;
*/
//? } else {
import mtr.block.BlockPSDTop;
//? }
import net.minecraft.world.level.block.Block;

import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;

/** A body, its temporary swing space and its stationary cover always share one registration family. */
final class EmergencyDoorSet {
	@Nullable final Block cover;
	final EmergencyDoorShapes shapes;
	final SwingEmergencyDoorBlock body;
	final SwingEmergencyDoorBlock swing;
	private final EnumMap<EmergencyDoorPart, SwingEmergencyDoorItem> items = new EnumMap<>(EmergencyDoorPart.class);

	EmergencyDoorSet(@Nullable BlockPSDTop cover, EmergencyDoorShapes shapes) {
		this.cover = cover;
		this.shapes = shapes;
		body = cover == null ? new ApgEmergencyDoorBlock(this) : new SwingEmergencyDoorBlock(this, false);
		swing = new SwingEmergencyDoorBlock(this, true);
	}

	// Forge creates items in a later registry event than the blocks.
	SwingEmergencyDoorItem item(EmergencyDoorPart part) {
		EmergencyDoorPart first = part.width == 1 ? EmergencyDoorPart.END_LEFT : part.at(0);
		return items.computeIfAbsent(first, key -> new SwingEmergencyDoorItem(this, key));
	}
}
