package dev.hibari.door;

import dev.hibari.HibariRailworksMod;

import dev.hibari.door.number.DoorNumberToolItem;
import dev.hibari.item.UtilityKeyItem;

import net.minecraft.core.Registry;
//? if <1.19 {
/*
import net.minecraft.core.Registry;
*/
//? } else {
import net.minecraft.core.registries.BuiltInRegistries;
//? }
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.IdentityHashMap;
import java.util.Map;

public final class HibariRailworksFacilities {
	private static final Map<Block, Block> OLD_BLOCKS = new IdentityHashMap<>();
	private static final Map<Block, Block> PRIMARY_BLOCKS = new IdentityHashMap<>();
	private static final Map<BlockEntityType<?>, BlockEntityType<?>> OLD_TYPES = new IdentityHashMap<>();
	private static final Map<Item, Item> OLD_ITEMS = new IdentityHashMap<>();
	public static final PsdDoorBlock PSD_DOOR_BLOCK = new PsdDoorBlock();
	public static final PsdGlassBlock PSD_GLASS_BLOCK = new PsdGlassBlock();
	public static final PsdGlassEndBlock PSD_GLASS_END_BLOCK = new PsdGlassEndBlock();
	public static final PsdGlassEndTopBlock PSD_GLASS_END_TOP_BLOCK = new PsdGlassEndTopBlock();
	public static final BlockEntityType<PsdDoorBlockEntity> MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(PsdDoorBlockEntity::new, PSD_DOOR_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(PsdDoorBlockEntity::new, PSD_DOOR_BLOCK).build(null);
			//? }
	public static final BlockEntityType<PsdGlassEndTopBlockEntity> MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(PsdGlassEndTopBlockEntity::new, PSD_GLASS_END_TOP_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(PsdGlassEndTopBlockEntity::new, PSD_GLASS_END_TOP_BLOCK).build(null);
			//? }
	public static final PsdItem MAIN_PSD_DOOR = new PsdItem(PSD_DOOR_BLOCK, true, true);
	public static final PsdItem MAIN_PSD_GLASS = new PsdItem(PSD_GLASS_BLOCK, false, true);
	public static final PsdItem MAIN_PSD_GLASS_END = new PsdItem(PSD_GLASS_END_BLOCK, false, true, PSD_GLASS_END_TOP_BLOCK);
	public static final PsdGlassColorStripBlock PSD_GLASS_COLOR_STRIP_BLOCK = new PsdGlassColorStripBlock();
	public static final PsdGlassColorStripTopBlock PSD_GLASS_COLOR_STRIP_TOP_BLOCK = new PsdGlassColorStripTopBlock();
	public static final BlockEntityType<PsdGlassColorStripTopBlockEntity> MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(PsdGlassColorStripTopBlockEntity::new, PSD_GLASS_COLOR_STRIP_TOP_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(PsdGlassColorStripTopBlockEntity::new, PSD_GLASS_COLOR_STRIP_TOP_BLOCK).build(null);
			//? }
	public static final PsdItem MAIN_PSD_GLASS_COLOR_STRIP = new PsdItem(PSD_GLASS_COLOR_STRIP_BLOCK, false, true, PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
	public static final HoshinoApgDoorBlock HOSHINO_APG_DOOR_BLOCK = new HoshinoApgDoorBlock();
	public static final HoshinoApgGlassBlock HOSHINO_APG_GLASS_BLOCK = new HoshinoApgGlassBlock();
	public static final HoshinoApgGlassEndBlock HOSHINO_APG_GLASS_END_BLOCK = new HoshinoApgGlassEndBlock();
	public static final BlockEntityType<HoshinoPsdDoorBlockEntity> HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(HoshinoPsdDoorBlockEntity::new, HOSHINO_APG_DOOR_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(HoshinoPsdDoorBlockEntity::new, HOSHINO_APG_DOOR_BLOCK).build(null);
			//? }
	public static final PsdItem HOSHINO_APG_DOOR = PsdItem.halfHeight(HOSHINO_APG_DOOR_BLOCK);
	public static final PsdItem HOSHINO_APG_GLASS = PsdItem.halfHeight(HOSHINO_APG_GLASS_BLOCK);
	public static final PsdItem HOSHINO_APG_GLASS_END = PsdItem.halfHeight(HOSHINO_APG_GLASS_END_BLOCK);

	public static final HoshinoPsdDoorBlock HOSHINO_PSD_DOOR_BLOCK = new HoshinoPsdDoorBlock();
	public static final HoshinoPsdGlassBlock HOSHINO_PSD_GLASS_BLOCK = new HoshinoPsdGlassBlock();
	public static final HoshinoPsdGlassEndBlock HOSHINO_PSD_GLASS_END_BLOCK = new HoshinoPsdGlassEndBlock();
	public static final HoshinoPsdTopBlock HOSHINO_PSD_TOP_BLOCK = new HoshinoPsdTopBlock();
	public static final BlockEntityType<HoshinoPsdDoorBlockEntity> HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(HoshinoPsdDoorBlockEntity::new, HOSHINO_PSD_DOOR_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(HoshinoPsdDoorBlockEntity::new, HOSHINO_PSD_DOOR_BLOCK).build(null);
			//? }
	public static final BlockEntityType<HoshinoPsdTopBlockEntity> HOSHINO_PSD_TOP_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(HoshinoPsdTopBlockEntity::new, HOSHINO_PSD_TOP_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(HoshinoPsdTopBlockEntity::new, HOSHINO_PSD_TOP_BLOCK).build(null);
			//? }
	public static final PsdItem HOSHINO_PSD_DOOR = new PsdItem(HOSHINO_PSD_DOOR_BLOCK, true, true, HOSHINO_PSD_TOP_BLOCK);
	public static final PsdItem HOSHINO_PSD_GLASS = new PsdItem(HOSHINO_PSD_GLASS_BLOCK, false, true, HOSHINO_PSD_TOP_BLOCK);
	public static final PsdItem HOSHINO_PSD_GLASS_END = new PsdItem(HOSHINO_PSD_GLASS_END_BLOCK, false, true, HOSHINO_PSD_TOP_BLOCK);
	public static final LanzhouPsdDoorBlock LANZHOU_PSD_DOOR_BLOCK = new LanzhouPsdDoorBlock();
	public static final LanzhouPsdGlassBlock LANZHOU_PSD_GLASS_BLOCK = new LanzhouPsdGlassBlock();
	public static final LanzhouPsdGlassEndBlock LANZHOU_PSD_GLASS_END_BLOCK = new LanzhouPsdGlassEndBlock();
	public static final LanzhouPsdTopBlock LANZHOU_PSD_TOP_BLOCK = new LanzhouPsdTopBlock();
	public static final LanzhouPsdEndTopBlock LANZHOU_PSD_END_TOP_BLOCK = new LanzhouPsdEndTopBlock();
	public static final BlockEntityType<LanzhouPsdDoorBlockEntity> LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(LanzhouPsdDoorBlockEntity::new, LANZHOU_PSD_DOOR_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(LanzhouPsdDoorBlockEntity::new, LANZHOU_PSD_DOOR_BLOCK).build(null);
			//? }
	public static final BlockEntityType<LanzhouPsdTopBlockEntity> LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(LanzhouPsdTopBlockEntity::new, LANZHOU_PSD_TOP_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(LanzhouPsdTopBlockEntity::new, LANZHOU_PSD_TOP_BLOCK).build(null);
			//? }
	public static final BlockEntityType<LanzhouPsdEndTopBlockEntity> LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(LanzhouPsdEndTopBlockEntity::new, LANZHOU_PSD_END_TOP_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(LanzhouPsdEndTopBlockEntity::new, LANZHOU_PSD_END_TOP_BLOCK).build(null);
			//? }
	public static final PsdItem LANZHOU_PSD_DOOR = new PsdItem(LANZHOU_PSD_DOOR_BLOCK, true, true, LANZHOU_PSD_TOP_BLOCK);
	public static final PsdItem LANZHOU_PSD_GLASS = new PsdItem(LANZHOU_PSD_GLASS_BLOCK, false, true, LANZHOU_PSD_TOP_BLOCK);
	public static final PsdItem LANZHOU_PSD_GLASS_END = new PsdItem(LANZHOU_PSD_GLASS_END_BLOCK, false, true, LANZHOU_PSD_END_TOP_BLOCK);

	public static final TokyuPsdDoorBlock TOKYU_PSD_DOOR_BLOCK = new TokyuPsdDoorBlock();
	public static final TokyuPsdGlassBlock TOKYU_PSD_GLASS_BLOCK = new TokyuPsdGlassBlock();
	public static final TokyuPsdGlassEndBlock TOKYU_PSD_GLASS_END_BLOCK = new TokyuPsdGlassEndBlock();
	public static final TokyuPsdGlassColorStripBlock TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK = new TokyuPsdGlassColorStripBlock();
	public static final TokyuPsdTopBlock TOKYU_PSD_TOP_BLOCK = new TokyuPsdTopBlock();
	public static final BlockEntityType<TokyuPsdDoorBlockEntity> TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(TokyuPsdDoorBlockEntity::new, TOKYU_PSD_DOOR_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(TokyuPsdDoorBlockEntity::new, TOKYU_PSD_DOOR_BLOCK).build(null);
			//? }
	public static final BlockEntityType<TokyuPsdTopBlockEntity> TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(TokyuPsdTopBlockEntity::new, TOKYU_PSD_TOP_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(TokyuPsdTopBlockEntity::new, TOKYU_PSD_TOP_BLOCK).build(null);
			//? }
	public static final PsdItem TOKYU_PSD_DOOR = new PsdItem(TOKYU_PSD_DOOR_BLOCK, true, true, TOKYU_PSD_TOP_BLOCK);
	public static final PsdItem TOKYU_PSD_GLASS = new PsdItem(TOKYU_PSD_GLASS_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
	public static final PsdItem TOKYU_PSD_GLASS_END = new PsdItem(TOKYU_PSD_GLASS_END_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
	public static final PsdItem TOKYU_PSD_GLASS_COLOR_STRIP = new PsdItem(TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
	public static final GuangzhouPsdDoorBlock GUANGZHOU_PSD_DOOR_BLOCK = new GuangzhouPsdDoorBlock();
	public static final GuangzhouPsdGlassBlock GUANGZHOU_PSD_GLASS_BLOCK = new GuangzhouPsdGlassBlock();
	public static final GuangzhouPsdGlassEndBlock GUANGZHOU_PSD_GLASS_END_BLOCK = new GuangzhouPsdGlassEndBlock();
	public static final GuangzhouPsdGlassColorStripBlock GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK = new GuangzhouPsdGlassColorStripBlock();
	public static final GuangzhouPsdTopBlock GUANGZHOU_PSD_TOP_BLOCK = new GuangzhouPsdTopBlock();
	public static final BlockEntityType<GuangzhouPsdDoorBlockEntity> GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(GuangzhouPsdDoorBlockEntity::new, GUANGZHOU_PSD_DOOR_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(GuangzhouPsdDoorBlockEntity::new, GUANGZHOU_PSD_DOOR_BLOCK).build(null);
			//? }
	public static final BlockEntityType<GuangzhouPsdTopBlockEntity> GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(GuangzhouPsdTopBlockEntity::new, GUANGZHOU_PSD_TOP_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(GuangzhouPsdTopBlockEntity::new, GUANGZHOU_PSD_TOP_BLOCK).build(null);
			//? }
	public static final PsdItem GUANGZHOU_PSD_DOOR = new PsdItem(GUANGZHOU_PSD_DOOR_BLOCK, true, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final PsdItem GUANGZHOU_PSD_GLASS = new PsdItem(GUANGZHOU_PSD_GLASS_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final PsdItem GUANGZHOU_PSD_GLASS_END = new PsdItem(GUANGZHOU_PSD_GLASS_END_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final PsdItem GUANGZHOU_PSD_GLASS_COLOR_STRIP = new PsdItem(GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);

	public static final MainApgDoorBlock APG_DOOR_BLOCK = new MainApgDoorBlock();
	public static final MainApgGlassBlock APG_GLASS_BLOCK = new MainApgGlassBlock();
	public static final MainApgGlassEndBlock APG_GLASS_END_BLOCK = new MainApgGlassEndBlock();
	public static final BlockEntityType<MainApgDoorBlockEntity> MAIN_APG_DOOR_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(MainApgDoorBlockEntity::new, APG_DOOR_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(MainApgDoorBlockEntity::new, APG_DOOR_BLOCK).build(null);
			//? }
	public static final BlockEntityType<MainApgGlassBlockEntity> MAIN_APG_GLASS_BLOCK_ENTITY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(MainApgGlassBlockEntity::new, APG_GLASS_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(MainApgGlassBlockEntity::new, APG_GLASS_BLOCK).build(null);
			//? }
	public static final PsdItem MAIN_APG_DOOR = new PsdItem(APG_DOOR_BLOCK, true, false);
	public static final PsdItem MAIN_APG_GLASS = new PsdItem(APG_GLASS_BLOCK, false, false);
	public static final PsdItem MAIN_APG_GLASS_END = new PsdItem(APG_GLASS_END_BLOCK, false, false);
	public static final DoorNumberToolItem DOOR_NUMBER_TOOL = new DoorNumberToolItem();
	public static final UtilityKeyItem UTILITY_KEY = new UtilityKeyItem();
	public static final SwingEmergencyDoorBlock HOSHINO_EMERGENCY_BLOCK = new EmergencyDoorSet(HOSHINO_PSD_TOP_BLOCK, EmergencyDoorShapes.INSET_4).body;
	public static final SwingEmergencyDoorBlock HOSHINO_EMERGENCY_SWING_BLOCK = HOSHINO_EMERGENCY_BLOCK.doors.swing;
	public static final SwingEmergencyDoorItem HOSHINO_EMERGENCY = HOSHINO_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.LEFT);
	public static final SwingEmergencyDoorItem HOSHINO_EMERGENCY_WIDE = HOSHINO_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.WIDE_LEFT);
	public static final SwingEmergencyDoorItem HOSHINO_EMERGENCY_END = HOSHINO_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.END_LEFT);
	public static final SwingEmergencyDoorBlock TOKYU_EMERGENCY_BLOCK = new EmergencyDoorSet(TOKYU_PSD_TOP_BLOCK, EmergencyDoorShapes.INSET_4).body;
	public static final SwingEmergencyDoorBlock TOKYU_EMERGENCY_SWING_BLOCK = TOKYU_EMERGENCY_BLOCK.doors.swing;
	public static final SwingEmergencyDoorItem TOKYU_EMERGENCY = TOKYU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.LEFT);
	public static final SwingEmergencyDoorItem TOKYU_EMERGENCY_WIDE = TOKYU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.WIDE_LEFT);
	public static final SwingEmergencyDoorItem TOKYU_EMERGENCY_END = TOKYU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.END_LEFT);
	public static final SwingEmergencyDoorBlock MAIN_APG_EMERGENCY_BLOCK = new EmergencyDoorSet(null, EmergencyDoorShapes.INSET_3).body;
	public static final BlockEntityType<ApgEmergencyDoorBlock.Anchor> MAIN_APG_EMERGENCY_TYPE =
			//? if <1.19 {
			/*
			net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(ApgEmergencyDoorBlock.Anchor::new, MAIN_APG_EMERGENCY_BLOCK).build(null);
			*/
			//? } else {
			BlockEntityType.Builder.of(ApgEmergencyDoorBlock.Anchor::new, MAIN_APG_EMERGENCY_BLOCK).build(null);
			//? }
	public static final SwingEmergencyDoorItem MAIN_APG_EMERGENCY = MAIN_APG_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.LEFT);
	public static final SwingEmergencyDoorItem MAIN_APG_EMERGENCY_WIDE = MAIN_APG_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.WIDE_LEFT);
	public static final SwingEmergencyDoorItem MAIN_APG_EMERGENCY_END = MAIN_APG_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.END_LEFT);
	public static final SwingEmergencyDoorBlock GUANGZHOU_EMERGENCY_BLOCK = new EmergencyDoorSet(GUANGZHOU_PSD_TOP_BLOCK, EmergencyDoorShapes.INSET_4).body;
	public static final SwingEmergencyDoorItem GUANGZHOU_EMERGENCY = GUANGZHOU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.LEFT);
	public static final SwingEmergencyDoorItem GUANGZHOU_EMERGENCY_WIDE = GUANGZHOU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.WIDE_LEFT);
	public static final SwingEmergencyDoorItem GUANGZHOU_EMERGENCY_END = GUANGZHOU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.END_LEFT);
	public static final SwingEmergencyDoorBlock LANZHOU_EMERGENCY_BLOCK = new EmergencyDoorSet(LANZHOU_PSD_TOP_BLOCK, EmergencyDoorShapes.INSET_3).body;
	public static final SwingEmergencyDoorItem LANZHOU_EMERGENCY = LANZHOU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.LEFT);
	public static final SwingEmergencyDoorItem LANZHOU_EMERGENCY_WIDE = LANZHOU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.WIDE_LEFT);
	public static final SwingEmergencyDoorItem LANZHOU_EMERGENCY_END = LANZHOU_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.END_LEFT);
	public static final SwingEmergencyDoorBlock MAIN_PSD_EMERGENCY_BLOCK = new EmergencyDoorSet(PSD_GLASS_COLOR_STRIP_TOP_BLOCK, EmergencyDoorShapes.INSET_3).body;
	public static final SwingEmergencyDoorItem MAIN_PSD_EMERGENCY = MAIN_PSD_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.LEFT);
	public static final SwingEmergencyDoorItem MAIN_PSD_EMERGENCY_WIDE = MAIN_PSD_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.WIDE_LEFT);
	public static final SwingEmergencyDoorItem MAIN_PSD_EMERGENCY_END = MAIN_PSD_EMERGENCY_BLOCK.doors.item(EmergencyDoorPart.END_LEFT);

	private HibariRailworksFacilities() {
	}

	public static boolean matches(Block actual, Block primary) {
		return actual == primary || PRIMARY_BLOCKS.get(actual) == primary;
	}

	public static Block oldBlock(Block primary) {
		return OLD_BLOCKS.get(primary);
	}

	@SuppressWarnings("unchecked")
	public static <E extends BlockEntity> BlockEntityType<E> oldType(BlockEntityType<E> primary) {
		return (BlockEntityType<E>) OLD_TYPES.get(primary);
	}

	@SuppressWarnings("unchecked")
	public static <E extends BlockEntity> BlockEntityType<E> typeFor(Block block, BlockEntityType<E> primary) {
		return PRIMARY_BLOCKS.containsKey(block) ? (BlockEntityType<E>) OLD_TYPES.get(primary) : primary;
	}

	public static ItemStack publicStackForOld(ItemStack stack) {
		if (stack.isEmpty()) return stack;
		final Item replacementItem = OLD_ITEMS.get(stack.getItem());
		if (replacementItem == null) return stack;
		final ItemStack replacement = new ItemStack(replacementItem, stack.getCount());
		if (stack.hasTag()) replacement.setTag(stack.getTag().copy());
		return replacement;
	}

	private static <E extends BlockEntity> BlockEntityType<E> oldTypeFor(BlockEntityType<E> primary) {
		final Block[] blocks = OLD_BLOCKS.entrySet().stream()
				.filter(entry -> primary.isValid(entry.getKey().defaultBlockState()))
				.map(Map.Entry::getValue).toArray(Block[]::new);
		if (blocks.length == 0) throw new IllegalStateException("No old blocks for " + primary);
		//? if <1.19 {
		/*
		return net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(primary::create, blocks).build(null);
		*/
		//? } else {
		return BlockEntityType.Builder.of(primary::create, blocks).build(null);
		//? }
	}

	private static <T> void registerRenamed(Registry<T> registry, String path, T value) {
		final String oldPath = "legacy_main_" + path.substring(4);
		final ResourceLocation previous = new ResourceLocation(HibariRailworksMod.MOD_ID, oldPath);
		//? if <1.19 {
		/*
		if (registry == Registry.BLOCK) {
		*/
		//? } else {
		if (registry == BuiltInRegistries.BLOCK) {
		//? }
			final Block primary = (Block) value;
			final Block old;
			try {
				old = primary.getClass().getConstructor().newInstance();
			} catch (ReflectiveOperationException exception) {
				throw new IllegalStateException("Cannot preserve old door block " + oldPath, exception);
			}
			OLD_BLOCKS.put(primary, old);
			PRIMARY_BLOCKS.put(old, primary);
		//? if <1.19 {
		/*
			Registry.register(Registry.BLOCK, previous, old);
		} else if (registry == Registry.BLOCK_ENTITY_TYPE) {
		*/
		//? } else {
			Registry.register(BuiltInRegistries.BLOCK, previous, old);
		} else if (registry == BuiltInRegistries.BLOCK_ENTITY_TYPE) {
		//? }
			final BlockEntityType<?> primary = (BlockEntityType<?>) value;
			final BlockEntityType<?> old = oldTypeFor(primary);
			OLD_TYPES.put(primary, old);
		//? if <1.19 {
		/*
			Registry.register(Registry.BLOCK_ENTITY_TYPE, previous, old);
		} else if (registry == Registry.ITEM) {
		*/
		//? } else {
			Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, previous, old);
		} else if (registry == BuiltInRegistries.ITEM) {
		//? }
			final Item primary = (Item) value;
			if (!(primary instanceof PsdItem item)) throw new IllegalStateException("Unsupported old door item " + oldPath);
			final Item old = item.legacyCopy(OLD_BLOCKS::get);
			OLD_ITEMS.put(old, primary);
			//? if <1.19 {
			/*
			Registry.register(Registry.ITEM, previous, old);
			*/
			//? } else {
			Registry.register(BuiltInRegistries.ITEM, previous, old);
			//? }
		}
		Registry.register(registry, new ResourceLocation(HibariRailworksMod.MOD_ID, path), value);
	}

	public static void registerAll() {
		//? if <1.19 {
		/*
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "door_number_tool"), DOOR_NUMBER_TOOL);
		registerRenamed(Registry.BLOCK, "mtr_psd_door", PSD_DOOR_BLOCK);
		registerRenamed(Registry.BLOCK, "mtr_psd_glass", PSD_GLASS_BLOCK);
		registerRenamed(Registry.BLOCK, "mtr_psd_glass_end", PSD_GLASS_END_BLOCK);
		registerRenamed(Registry.BLOCK, "mtr_psd_glass_end_top", PSD_GLASS_END_TOP_BLOCK);
		registerRenamed(Registry.BLOCK_ENTITY_TYPE, "mtr_psd_door", MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE);
		registerRenamed(Registry.BLOCK_ENTITY_TYPE, "mtr_psd_glass_end_top", MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE);
		registerRenamed(Registry.ITEM, "mtr_psd_door", MAIN_PSD_DOOR);
		registerRenamed(Registry.ITEM, "mtr_psd_glass", MAIN_PSD_GLASS);
		registerRenamed(Registry.ITEM, "mtr_psd_glass_end", MAIN_PSD_GLASS_END);
		registerRenamed(Registry.BLOCK, "mtr_psd_glass_color_strip", PSD_GLASS_COLOR_STRIP_BLOCK);
		registerRenamed(Registry.BLOCK, "mtr_psd_glass_color_strip_top", PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
		registerRenamed(Registry.BLOCK_ENTITY_TYPE, "mtr_psd_glass_color_strip_top", MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE);
		registerRenamed(Registry.ITEM, "mtr_psd_glass_color_strip", MAIN_PSD_GLASS_COLOR_STRIP);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass"), LANZHOU_PSD_GLASS_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass"), LANZHOU_PSD_GLASS);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass"), TOKYU_PSD_GLASS_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass"), TOKYU_PSD_GLASS);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP);
		registerRenamed(Registry.BLOCK, "mtr_apg_door", APG_DOOR_BLOCK);
		registerRenamed(Registry.BLOCK, "mtr_apg_glass", APG_GLASS_BLOCK);
		registerRenamed(Registry.BLOCK, "mtr_apg_glass_end", APG_GLASS_END_BLOCK);
		registerRenamed(Registry.BLOCK_ENTITY_TYPE, "mtr_apg_door", MAIN_APG_DOOR_BLOCK_ENTITY_TYPE);
		registerRenamed(Registry.BLOCK_ENTITY_TYPE, "mtr_apg_glass", MAIN_APG_GLASS_BLOCK_ENTITY_TYPE);
		registerRenamed(Registry.ITEM, "mtr_apg_door", MAIN_APG_DOOR);
		registerRenamed(Registry.ITEM, "mtr_apg_glass", MAIN_APG_GLASS);
		registerRenamed(Registry.ITEM, "mtr_apg_glass_end", MAIN_APG_GLASS_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full"), MAIN_PSD_EMERGENCY_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full_swing"), MAIN_PSD_EMERGENCY_BLOCK.doors.swing);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full"), MAIN_PSD_EMERGENCY);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full_wide"), MAIN_PSD_EMERGENCY_WIDE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full_end"), MAIN_PSD_EMERGENCY_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_door"), HOSHINO_PSD_DOOR_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass"), HOSHINO_PSD_GLASS_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass_end"), HOSHINO_PSD_GLASS_END_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_top"), HOSHINO_PSD_TOP_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency"), HOSHINO_EMERGENCY_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency_swing"), HOSHINO_EMERGENCY_SWING_BLOCK);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_door"), HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_top"), HOSHINO_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_door"), HOSHINO_PSD_DOOR);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass"), HOSHINO_PSD_GLASS);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass_end"), HOSHINO_PSD_GLASS_END);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency"), HOSHINO_EMERGENCY);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency_wide"), HOSHINO_EMERGENCY_WIDE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency_end"), HOSHINO_EMERGENCY_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency"), LANZHOU_EMERGENCY_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency_swing"), LANZHOU_EMERGENCY_BLOCK.doors.swing);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency"), LANZHOU_EMERGENCY);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency_wide"), LANZHOU_EMERGENCY_WIDE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency_end"), LANZHOU_EMERGENCY_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency"), TOKYU_EMERGENCY_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency_swing"), TOKYU_EMERGENCY_SWING_BLOCK);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency"), TOKYU_EMERGENCY);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency_wide"), TOKYU_EMERGENCY_WIDE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency_end"), TOKYU_EMERGENCY_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_2017"), GUANGZHOU_EMERGENCY_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_swing_2017"), GUANGZHOU_EMERGENCY_BLOCK.doors.swing);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_2017"), GUANGZHOU_EMERGENCY);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_wide_2017"), GUANGZHOU_EMERGENCY_WIDE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_end_2017"), GUANGZHOU_EMERGENCY_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half"), MAIN_APG_EMERGENCY_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half_swing"), MAIN_APG_EMERGENCY_BLOCK.doors.swing);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half"), MAIN_APG_EMERGENCY_TYPE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half"), MAIN_APG_EMERGENCY);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half_wide"), MAIN_APG_EMERGENCY_WIDE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half_end"), MAIN_APG_EMERGENCY_END);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_door"), HOSHINO_APG_DOOR_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass"), HOSHINO_APG_GLASS_BLOCK);
		Registry.register(Registry.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass_end"), HOSHINO_APG_GLASS_END_BLOCK);
		Registry.register(Registry.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_door"), HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_door"), HOSHINO_APG_DOOR);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass"), HOSHINO_APG_GLASS);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass_end"), HOSHINO_APG_GLASS_END);
		Registry.register(Registry.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "utility_key"), UTILITY_KEY);
		*/
		//? } else {
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "door_number_tool"), DOOR_NUMBER_TOOL);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_psd_door", PSD_DOOR_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_psd_glass", PSD_GLASS_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_psd_glass_end", PSD_GLASS_END_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_psd_glass_end_top", PSD_GLASS_END_TOP_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mtr_psd_door", MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE);
		registerRenamed(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mtr_psd_glass_end_top", MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_psd_door", MAIN_PSD_DOOR);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_psd_glass", MAIN_PSD_GLASS);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_psd_glass_end", MAIN_PSD_GLASS_END);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_psd_glass_color_strip", PSD_GLASS_COLOR_STRIP_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_psd_glass_color_strip_top", PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mtr_psd_glass_color_strip_top", MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_psd_glass_color_strip", MAIN_PSD_GLASS_COLOR_STRIP);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass"), LANZHOU_PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass"), LANZHOU_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass"), TOKYU_PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass"), TOKYU_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_apg_door", APG_DOOR_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_apg_glass", APG_GLASS_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_apg_glass_end", APG_GLASS_END_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mtr_apg_door", MAIN_APG_DOOR_BLOCK_ENTITY_TYPE);
		registerRenamed(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mtr_apg_glass", MAIN_APG_GLASS_BLOCK_ENTITY_TYPE);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_apg_door", MAIN_APG_DOOR);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_apg_glass", MAIN_APG_GLASS);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_apg_glass_end", MAIN_APG_GLASS_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full"), MAIN_PSD_EMERGENCY_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full_swing"), MAIN_PSD_EMERGENCY_BLOCK.doors.swing);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full"), MAIN_PSD_EMERGENCY);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full_wide"), MAIN_PSD_EMERGENCY_WIDE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_full_end"), MAIN_PSD_EMERGENCY_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_door"), HOSHINO_PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass"), HOSHINO_PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass_end"), HOSHINO_PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_top"), HOSHINO_PSD_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency"), HOSHINO_EMERGENCY_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency_swing"), HOSHINO_EMERGENCY_SWING_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_door"), HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_top"), HOSHINO_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_door"), HOSHINO_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass"), HOSHINO_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_psd_glass_end"), HOSHINO_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency"), HOSHINO_EMERGENCY);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency_wide"), HOSHINO_EMERGENCY_WIDE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_emergency_end"), HOSHINO_EMERGENCY_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency"), LANZHOU_EMERGENCY_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency_swing"), LANZHOU_EMERGENCY_BLOCK.doors.swing);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency"), LANZHOU_EMERGENCY);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency_wide"), LANZHOU_EMERGENCY_WIDE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "lanzhou_emergency_end"), LANZHOU_EMERGENCY_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency"), TOKYU_EMERGENCY_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency_swing"), TOKYU_EMERGENCY_SWING_BLOCK);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency"), TOKYU_EMERGENCY);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency_wide"), TOKYU_EMERGENCY_WIDE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "tokyu_emergency_end"), TOKYU_EMERGENCY_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_2017"), GUANGZHOU_EMERGENCY_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_swing_2017"), GUANGZHOU_EMERGENCY_BLOCK.doors.swing);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_2017"), GUANGZHOU_EMERGENCY);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_wide_2017"), GUANGZHOU_EMERGENCY_WIDE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "guangzhou_emergency_end_2017"), GUANGZHOU_EMERGENCY_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half"), MAIN_APG_EMERGENCY_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half_swing"), MAIN_APG_EMERGENCY_BLOCK.doors.swing);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half"), MAIN_APG_EMERGENCY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half"), MAIN_APG_EMERGENCY);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half_wide"), MAIN_APG_EMERGENCY_WIDE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "mtr_emergency_half_end"), MAIN_APG_EMERGENCY_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_door"), HOSHINO_APG_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass"), HOSHINO_APG_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass_end"), HOSHINO_APG_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_door"), HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_door"), HOSHINO_APG_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass"), HOSHINO_APG_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "hoshino_apg_glass_end"), HOSHINO_APG_GLASS_END);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "utility_key"), UTILITY_KEY);
		//? }
	}

	//? if <1.19 {
	/*
	public static void appendItems(java.util.function.Consumer<net.minecraft.world.level.ItemLike> output) {
	*/
	//? } else {
	public static void appendItems(net.minecraft.world.item.CreativeModeTab.Output output) {
	//? }
		output.accept(DOOR_NUMBER_TOOL);
		output.accept(UTILITY_KEY);
		output.accept(MAIN_PSD_DOOR);
		output.accept(MAIN_PSD_GLASS);
		output.accept(MAIN_PSD_GLASS_END);
		output.accept(MAIN_PSD_GLASS_COLOR_STRIP);
		output.accept(MAIN_PSD_EMERGENCY);
		output.accept(MAIN_PSD_EMERGENCY_WIDE);
		output.accept(MAIN_PSD_EMERGENCY_END);
		output.accept(HOSHINO_PSD_DOOR);
		output.accept(HOSHINO_PSD_GLASS);
		output.accept(HOSHINO_PSD_GLASS_END);
		output.accept(HOSHINO_EMERGENCY);
		output.accept(HOSHINO_EMERGENCY_WIDE);
		output.accept(HOSHINO_EMERGENCY_END);
		output.accept(TOKYU_PSD_DOOR);
		output.accept(TOKYU_PSD_GLASS);
		output.accept(TOKYU_PSD_GLASS_END);
		output.accept(TOKYU_PSD_GLASS_COLOR_STRIP);
		output.accept(TOKYU_EMERGENCY);
		output.accept(TOKYU_EMERGENCY_WIDE);
		output.accept(TOKYU_EMERGENCY_END);
		output.accept(GUANGZHOU_PSD_DOOR);
		output.accept(GUANGZHOU_PSD_GLASS);
		output.accept(GUANGZHOU_PSD_GLASS_END);
		output.accept(GUANGZHOU_PSD_GLASS_COLOR_STRIP);
		output.accept(GUANGZHOU_EMERGENCY);
		output.accept(GUANGZHOU_EMERGENCY_WIDE);
		output.accept(GUANGZHOU_EMERGENCY_END);
		output.accept(MAIN_APG_DOOR);
		output.accept(MAIN_APG_GLASS);
		output.accept(MAIN_APG_GLASS_END);
		output.accept(MAIN_APG_EMERGENCY);
		output.accept(MAIN_APG_EMERGENCY_WIDE);
		output.accept(MAIN_APG_EMERGENCY_END);
		output.accept(HOSHINO_APG_DOOR);
		output.accept(HOSHINO_APG_GLASS);
		output.accept(HOSHINO_APG_GLASS_END);
	}
}
