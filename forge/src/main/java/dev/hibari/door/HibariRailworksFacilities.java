package dev.hibari.door;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraft.core.registries.Registries;

import dev.hibari.door.number.DoorNumberToolItem;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
	public static DoorNumberToolItem DOOR_NUMBER_TOOL;
	public static PsdDoorBlock PSD_DOOR_BLOCK;
	public static PsdGlassBlock PSD_GLASS_BLOCK;
	public static PsdGlassEndBlock PSD_GLASS_END_BLOCK;
	public static PsdGlassEndTopBlock PSD_GLASS_END_TOP_BLOCK;
	public static BlockEntityType<PsdDoorBlockEntity> MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE;
	public static BlockEntityType<PsdGlassEndTopBlockEntity> MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE;
	public static PsdItem MAIN_PSD_DOOR;
	public static PsdItem MAIN_PSD_GLASS;
	public static PsdItem MAIN_PSD_GLASS_END;
	public static PsdGlassColorStripBlock PSD_GLASS_COLOR_STRIP_BLOCK;
	public static PsdGlassColorStripTopBlock PSD_GLASS_COLOR_STRIP_TOP_BLOCK;
	public static BlockEntityType<PsdGlassColorStripTopBlockEntity> MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE;
	public static PsdItem MAIN_PSD_GLASS_COLOR_STRIP;
	public static LanzhouPsdDoorBlock LANZHOU_PSD_DOOR_BLOCK;
	public static LanzhouPsdGlassBlock LANZHOU_PSD_GLASS_BLOCK;
	public static LanzhouPsdGlassEndBlock LANZHOU_PSD_GLASS_END_BLOCK;
	public static LanzhouPsdTopBlock LANZHOU_PSD_TOP_BLOCK;
	public static LanzhouPsdEndTopBlock LANZHOU_PSD_END_TOP_BLOCK;
	public static BlockEntityType<LanzhouPsdDoorBlockEntity> LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	public static BlockEntityType<LanzhouPsdTopBlockEntity> LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE;
	public static BlockEntityType<LanzhouPsdEndTopBlockEntity> LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE;
	public static PsdItem LANZHOU_PSD_DOOR;
	public static PsdItem LANZHOU_PSD_GLASS;
	public static PsdItem LANZHOU_PSD_GLASS_END;

	public static TokyuPsdDoorBlock TOKYU_PSD_DOOR_BLOCK;
	public static TokyuPsdGlassBlock TOKYU_PSD_GLASS_BLOCK;
	public static TokyuPsdGlassEndBlock TOKYU_PSD_GLASS_END_BLOCK;
	public static TokyuPsdGlassColorStripBlock TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK;
	public static TokyuPsdTopBlock TOKYU_PSD_TOP_BLOCK;
	public static BlockEntityType<TokyuPsdDoorBlockEntity> TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	public static BlockEntityType<TokyuPsdTopBlockEntity> TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE;
	public static PsdItem TOKYU_PSD_DOOR;
	public static PsdItem TOKYU_PSD_GLASS;
	public static PsdItem TOKYU_PSD_GLASS_END;
	public static PsdItem TOKYU_PSD_GLASS_COLOR_STRIP;
	public static GuangzhouPsdDoorBlock GUANGZHOU_PSD_DOOR_BLOCK;
	public static GuangzhouPsdGlassBlock GUANGZHOU_PSD_GLASS_BLOCK;
	public static GuangzhouPsdGlassEndBlock GUANGZHOU_PSD_GLASS_END_BLOCK;
	public static GuangzhouPsdGlassColorStripBlock GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK;
	public static GuangzhouPsdTopBlock GUANGZHOU_PSD_TOP_BLOCK;
	public static BlockEntityType<GuangzhouPsdDoorBlockEntity> GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	public static BlockEntityType<GuangzhouPsdTopBlockEntity> GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE;
	public static PsdItem GUANGZHOU_PSD_DOOR;
	public static PsdItem GUANGZHOU_PSD_GLASS;
	public static PsdItem GUANGZHOU_PSD_GLASS_END;
	public static PsdItem GUANGZHOU_PSD_GLASS_COLOR_STRIP;

	public static MainApgDoorBlock APG_DOOR_BLOCK;
	public static MainApgGlassBlock APG_GLASS_BLOCK;
	public static MainApgGlassEndBlock APG_GLASS_END_BLOCK;
	public static BlockEntityType<MainApgDoorBlockEntity> MAIN_APG_DOOR_BLOCK_ENTITY_TYPE;
	public static BlockEntityType<MainApgGlassBlockEntity> MAIN_APG_GLASS_BLOCK_ENTITY_TYPE;
	public static PsdItem MAIN_APG_DOOR;
	public static PsdItem MAIN_APG_GLASS;
	public static PsdItem MAIN_APG_GLASS_END;

	private static void initializeBlocks() {
		PSD_DOOR_BLOCK = new PsdDoorBlock();
		PSD_GLASS_BLOCK = new PsdGlassBlock();
		PSD_GLASS_END_BLOCK = new PsdGlassEndBlock();
		PSD_GLASS_END_TOP_BLOCK = new PsdGlassEndTopBlock();
		PSD_GLASS_COLOR_STRIP_BLOCK = new PsdGlassColorStripBlock();
		PSD_GLASS_COLOR_STRIP_TOP_BLOCK = new PsdGlassColorStripTopBlock();
		LANZHOU_PSD_DOOR_BLOCK = new LanzhouPsdDoorBlock();
		LANZHOU_PSD_GLASS_BLOCK = new LanzhouPsdGlassBlock();
		LANZHOU_PSD_GLASS_END_BLOCK = new LanzhouPsdGlassEndBlock();
		LANZHOU_PSD_TOP_BLOCK = new LanzhouPsdTopBlock();
		LANZHOU_PSD_END_TOP_BLOCK = new LanzhouPsdEndTopBlock();
		TOKYU_PSD_DOOR_BLOCK = new TokyuPsdDoorBlock();
		TOKYU_PSD_GLASS_BLOCK = new TokyuPsdGlassBlock();
		TOKYU_PSD_GLASS_END_BLOCK = new TokyuPsdGlassEndBlock();
		TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK = new TokyuPsdGlassColorStripBlock();
		TOKYU_PSD_TOP_BLOCK = new TokyuPsdTopBlock();
		GUANGZHOU_PSD_DOOR_BLOCK = new GuangzhouPsdDoorBlock();
		GUANGZHOU_PSD_GLASS_BLOCK = new GuangzhouPsdGlassBlock();
		GUANGZHOU_PSD_GLASS_END_BLOCK = new GuangzhouPsdGlassEndBlock();
		GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK = new GuangzhouPsdGlassColorStripBlock();
		GUANGZHOU_PSD_TOP_BLOCK = new GuangzhouPsdTopBlock();
		APG_DOOR_BLOCK = new MainApgDoorBlock();
		APG_GLASS_BLOCK = new MainApgGlassBlock();
		APG_GLASS_END_BLOCK = new MainApgGlassEndBlock();
	}

	private static void initializeTypes() {
		MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(PsdDoorBlockEntity::new, PSD_DOOR_BLOCK).build(null);
		MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(PsdGlassEndTopBlockEntity::new, PSD_GLASS_END_TOP_BLOCK).build(null);
		MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(PsdGlassColorStripTopBlockEntity::new, PSD_GLASS_COLOR_STRIP_TOP_BLOCK).build(null);
		LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(LanzhouPsdDoorBlockEntity::new, LANZHOU_PSD_DOOR_BLOCK).build(null);
		LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(LanzhouPsdTopBlockEntity::new, LANZHOU_PSD_TOP_BLOCK).build(null);
		LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(LanzhouPsdEndTopBlockEntity::new, LANZHOU_PSD_END_TOP_BLOCK).build(null);
		TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(TokyuPsdDoorBlockEntity::new, TOKYU_PSD_DOOR_BLOCK).build(null);
		TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(TokyuPsdTopBlockEntity::new, TOKYU_PSD_TOP_BLOCK).build(null);
		GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(GuangzhouPsdDoorBlockEntity::new, GUANGZHOU_PSD_DOOR_BLOCK).build(null);
		GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(GuangzhouPsdTopBlockEntity::new, GUANGZHOU_PSD_TOP_BLOCK).build(null);
		MAIN_APG_DOOR_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(MainApgDoorBlockEntity::new, APG_DOOR_BLOCK).build(null);
		MAIN_APG_GLASS_BLOCK_ENTITY_TYPE = BlockEntityType.Builder.of(MainApgGlassBlockEntity::new, APG_GLASS_BLOCK).build(null);
	}

	private static void initializeItems() {
		DOOR_NUMBER_TOOL = new DoorNumberToolItem();
		MAIN_PSD_DOOR = new PsdItem(PSD_DOOR_BLOCK, true, true);
		MAIN_PSD_GLASS = new PsdItem(PSD_GLASS_BLOCK, false, true);
		MAIN_PSD_GLASS_END = new PsdItem(PSD_GLASS_END_BLOCK, false, true, PSD_GLASS_END_TOP_BLOCK);
		MAIN_PSD_GLASS_COLOR_STRIP = new PsdItem(PSD_GLASS_COLOR_STRIP_BLOCK, false, true, PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
		LANZHOU_PSD_DOOR = new PsdItem(LANZHOU_PSD_DOOR_BLOCK, true, true, LANZHOU_PSD_TOP_BLOCK);
		LANZHOU_PSD_GLASS = new PsdItem(LANZHOU_PSD_GLASS_BLOCK, false, true, LANZHOU_PSD_TOP_BLOCK);
		LANZHOU_PSD_GLASS_END = new PsdItem(LANZHOU_PSD_GLASS_END_BLOCK, false, true, LANZHOU_PSD_END_TOP_BLOCK);
		TOKYU_PSD_DOOR = new PsdItem(TOKYU_PSD_DOOR_BLOCK, true, true, TOKYU_PSD_TOP_BLOCK);
		TOKYU_PSD_GLASS = new PsdItem(TOKYU_PSD_GLASS_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
		TOKYU_PSD_GLASS_END = new PsdItem(TOKYU_PSD_GLASS_END_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
		TOKYU_PSD_GLASS_COLOR_STRIP = new PsdItem(TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
		GUANGZHOU_PSD_DOOR = new PsdItem(GUANGZHOU_PSD_DOOR_BLOCK, true, true, GUANGZHOU_PSD_TOP_BLOCK);
		GUANGZHOU_PSD_GLASS = new PsdItem(GUANGZHOU_PSD_GLASS_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
		GUANGZHOU_PSD_GLASS_END = new PsdItem(GUANGZHOU_PSD_GLASS_END_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
		GUANGZHOU_PSD_GLASS_COLOR_STRIP = new PsdItem(GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
		MAIN_APG_DOOR = new PsdItem(APG_DOOR_BLOCK, true, false);
		MAIN_APG_GLASS = new PsdItem(APG_GLASS_BLOCK, false, false);
		MAIN_APG_GLASS_END = new PsdItem(APG_GLASS_END_BLOCK, false, false);
	}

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
		// Forge serialization also retains capability data, not just the vanilla item tag.
		final var saved = stack.serializeNBT();
		saved.putString("id", BuiltInRegistries.ITEM.getKey(replacementItem).toString());
		final ItemStack replacement = ItemStack.of(saved);
		replacement.setCount(stack.getCount());
		return replacement;
	}

	private static <E extends BlockEntity> BlockEntityType<E> oldTypeFor(BlockEntityType<E> primary) {
		final Block[] blocks = OLD_BLOCKS.entrySet().stream()
				.filter(entry -> primary.isValid(entry.getKey().defaultBlockState()))
				.map(Map.Entry::getValue).toArray(Block[]::new);
		if (blocks.length == 0) throw new IllegalStateException("No old blocks for " + primary);
		return BlockEntityType.Builder.of(primary::create, blocks).build(null);
	}

	private static <T> void registerRenamed(Registry<T> registry, String path, T value) {
		if (!currentEvent.getRegistryKey().equals(registry.key())) return;
		final String oldPath = "kr_main_" + path.substring(4);
		final ResourceLocation previous = new ResourceLocation("hibarirail", oldPath);
		if (registry == BuiltInRegistries.BLOCK) {
			final Block primary = (Block) value;
			final Block old;
			try {
				old = primary.getClass().getConstructor().newInstance();
			} catch (ReflectiveOperationException exception) {
				throw new IllegalStateException("Cannot preserve old door block " + oldPath, exception);
			}
			OLD_BLOCKS.put(primary, old);
			PRIMARY_BLOCKS.put(old, primary);
			defer(BuiltInRegistries.BLOCK, previous, old);
		} else if (registry == BuiltInRegistries.BLOCK_ENTITY_TYPE) {
			final BlockEntityType<?> primary = (BlockEntityType<?>) value;
			final BlockEntityType<?> old = oldTypeFor(primary);
			OLD_TYPES.put(primary, old);
			defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, previous, old);
		} else if (registry == BuiltInRegistries.ITEM) {
			final Item primary = (Item) value;
			if (!(primary instanceof PsdItem item)) throw new IllegalStateException("Unsupported old door item " + oldPath);
			final Item old = item.legacyCopy(OLD_BLOCKS::get);
			OLD_ITEMS.put(old, primary);
			defer(BuiltInRegistries.ITEM, previous, old);
		}
		defer(registry, new ResourceLocation("hibarirail", path), value);
	}


	private static RegisterEvent currentEvent;
	public static void register(IEventBus bus) { bus.addListener(HibariRailworksFacilities::onRegister); }
	private static void onRegister(RegisterEvent event) {
		if (event.getRegistryKey().equals(Registries.BLOCK)) initializeBlocks();
		else if (event.getRegistryKey().equals(Registries.BLOCK_ENTITY_TYPE)) initializeTypes();
		else if (event.getRegistryKey().equals(Registries.ITEM)) initializeItems();
		else return;
		currentEvent = event;
		try { registerAll(); } finally { currentEvent = null; }
	}
	private static <T> void defer(Registry<T> registry, ResourceLocation id, T value) {
		if (!currentEvent.getRegistryKey().equals(registry.key())) return;
		if (registry == BuiltInRegistries.BLOCK) currentEvent.register(Registries.BLOCK, id, () -> (Block) value);
		else if (registry == BuiltInRegistries.ITEM) currentEvent.register(Registries.ITEM, id, () -> (Item) value);
		else if (registry == BuiltInRegistries.BLOCK_ENTITY_TYPE) currentEvent.register(Registries.BLOCK_ENTITY_TYPE, id, () -> (BlockEntityType<?>) value);
		else throw new IllegalArgumentException("Unsupported Hibari registry: " + registry);
	}
	public static java.util.List<Block> aliasBlocks(Block primary) {
		Block old = oldBlock(primary);
		return old == null ? java.util.List.of() : java.util.List.of(old);
	}
	public static <E extends BlockEntity> java.util.List<BlockEntityType<E>> aliasTypes(BlockEntityType<E> primary) {
		BlockEntityType<E> old = oldType(primary);
		return old == null ? java.util.List.of() : java.util.List.of(old);
	}

	public static void registerAll() {
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "door_number_tool"), DOOR_NUMBER_TOOL);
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
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "lanzhou_psd_glass"), LANZHOU_PSD_GLASS_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK);
		defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation("hibarirail", "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation("hibarirail", "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation("hibarirail", "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "lanzhou_psd_door"), LANZHOU_PSD_DOOR);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "lanzhou_psd_glass"), LANZHOU_PSD_GLASS);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "tokyu_psd_glass"), TOKYU_PSD_GLASS_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK);
		defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation("hibarirail", "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation("hibarirail", "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "tokyu_psd_door"), TOKYU_PSD_DOOR);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "tokyu_psd_glass"), TOKYU_PSD_GLASS);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK);
		defer(BuiltInRegistries.BLOCK, new ResourceLocation("hibarirail", "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK);
		defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation("hibarirail", "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		defer(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation("hibarirail", "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END);
		defer(BuiltInRegistries.ITEM, new ResourceLocation("hibarirail", "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_apg_door", APG_DOOR_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_apg_glass", APG_GLASS_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK, "mtr_apg_glass_end", APG_GLASS_END_BLOCK);
		registerRenamed(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mtr_apg_door", MAIN_APG_DOOR_BLOCK_ENTITY_TYPE);
		registerRenamed(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mtr_apg_glass", MAIN_APG_GLASS_BLOCK_ENTITY_TYPE);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_apg_door", MAIN_APG_DOOR);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_apg_glass", MAIN_APG_GLASS);
		registerRenamed(BuiltInRegistries.ITEM, "mtr_apg_glass_end", MAIN_APG_GLASS_END);
	}

	public static void appendItems(net.minecraft.world.item.CreativeModeTab.Output output) {
		output.accept(DOOR_NUMBER_TOOL);
		output.accept(MAIN_PSD_DOOR);
		output.accept(MAIN_PSD_GLASS);
		output.accept(MAIN_PSD_GLASS_END);
		output.accept(MAIN_PSD_GLASS_COLOR_STRIP);
		output.accept(TOKYU_PSD_DOOR);
		output.accept(TOKYU_PSD_GLASS);
		output.accept(TOKYU_PSD_GLASS_END);
		output.accept(TOKYU_PSD_GLASS_COLOR_STRIP);
		output.accept(GUANGZHOU_PSD_DOOR);
		output.accept(GUANGZHOU_PSD_GLASS);
		output.accept(GUANGZHOU_PSD_GLASS_END);
		output.accept(GUANGZHOU_PSD_GLASS_COLOR_STRIP);
		output.accept(MAIN_APG_DOOR);
		output.accept(MAIN_APG_GLASS);
		output.accept(MAIN_APG_GLASS_END);
	}
}
