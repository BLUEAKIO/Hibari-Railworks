package dev.hibari;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class HibariRailworksFacilities {
	public static final DoorNumberToolItem DOOR_NUMBER_TOOL = new DoorNumberToolItem();
	public static final PsdDoorBlock PSD_DOOR_BLOCK = new PsdDoorBlock();
	public static final PsdGlassBlock PSD_GLASS_BLOCK = new PsdGlassBlock();
	public static final PsdGlassEndBlock PSD_GLASS_END_BLOCK = new PsdGlassEndBlock();
	public static final PsdGlassEndTopBlock PSD_GLASS_END_TOP_BLOCK = new PsdGlassEndTopBlock();
	public static final BlockEntityType<PsdDoorBlockEntity> MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(PsdDoorBlockEntity::new, PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<PsdGlassEndTopBlockEntity> MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(PsdGlassEndTopBlockEntity::new, PSD_GLASS_END_TOP_BLOCK).build(null);
	public static final PsdItem MAIN_PSD_DOOR = new PsdItem(PSD_DOOR_BLOCK, true, true);
	public static final PsdItem MAIN_PSD_GLASS = new PsdItem(PSD_GLASS_BLOCK, false, true);
	public static final PsdItem MAIN_PSD_GLASS_END = new PsdItem(PSD_GLASS_END_BLOCK, false, true, PSD_GLASS_END_TOP_BLOCK);
	public static final PsdGlassColorStripBlock PSD_GLASS_COLOR_STRIP_BLOCK = new PsdGlassColorStripBlock();
	public static final PsdGlassColorStripTopBlock PSD_GLASS_COLOR_STRIP_TOP_BLOCK = new PsdGlassColorStripTopBlock();
	public static final BlockEntityType<PsdGlassColorStripTopBlockEntity> MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(PsdGlassColorStripTopBlockEntity::new, PSD_GLASS_COLOR_STRIP_TOP_BLOCK).build(null);
	public static final PsdItem MAIN_PSD_GLASS_COLOR_STRIP = new PsdItem(PSD_GLASS_COLOR_STRIP_BLOCK, false, true, PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
	public static final LanzhouPsdDoorBlock LANZHOU_PSD_DOOR_BLOCK = new LanzhouPsdDoorBlock();
	public static final LanzhouPsdGlassBlock LANZHOU_PSD_GLASS_BLOCK = new LanzhouPsdGlassBlock();
	public static final LanzhouPsdGlassEndBlock LANZHOU_PSD_GLASS_END_BLOCK = new LanzhouPsdGlassEndBlock();
	public static final LanzhouPsdTopBlock LANZHOU_PSD_TOP_BLOCK = new LanzhouPsdTopBlock();
	public static final LanzhouPsdEndTopBlock LANZHOU_PSD_END_TOP_BLOCK = new LanzhouPsdEndTopBlock();
	public static final BlockEntityType<LanzhouPsdDoorBlockEntity> LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(LanzhouPsdDoorBlockEntity::new, LANZHOU_PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<LanzhouPsdTopBlockEntity> LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(LanzhouPsdTopBlockEntity::new, LANZHOU_PSD_TOP_BLOCK).build(null);
	public static final BlockEntityType<LanzhouPsdEndTopBlockEntity> LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(LanzhouPsdEndTopBlockEntity::new, LANZHOU_PSD_END_TOP_BLOCK).build(null);
	public static final PsdItem LANZHOU_PSD_DOOR = new PsdItem(LANZHOU_PSD_DOOR_BLOCK, true, true, LANZHOU_PSD_TOP_BLOCK);
	public static final PsdItem LANZHOU_PSD_GLASS = new PsdItem(LANZHOU_PSD_GLASS_BLOCK, false, true, LANZHOU_PSD_TOP_BLOCK);
	public static final PsdItem LANZHOU_PSD_GLASS_END = new PsdItem(LANZHOU_PSD_GLASS_END_BLOCK, false, true, LANZHOU_PSD_END_TOP_BLOCK);

	public static final TokyuPsdDoorBlock TOKYU_PSD_DOOR_BLOCK = new TokyuPsdDoorBlock();
	public static final TokyuPsdGlassBlock TOKYU_PSD_GLASS_BLOCK = new TokyuPsdGlassBlock();
	public static final TokyuPsdGlassEndBlock TOKYU_PSD_GLASS_END_BLOCK = new TokyuPsdGlassEndBlock();
	public static final TokyuPsdGlassColorStripBlock TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK = new TokyuPsdGlassColorStripBlock();
	public static final TokyuPsdTopBlock TOKYU_PSD_TOP_BLOCK = new TokyuPsdTopBlock();
	public static final BlockEntityType<TokyuPsdDoorBlockEntity> TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(TokyuPsdDoorBlockEntity::new, TOKYU_PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<TokyuPsdTopBlockEntity> TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(TokyuPsdTopBlockEntity::new, TOKYU_PSD_TOP_BLOCK).build(null);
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
			BlockEntityType.Builder.of(GuangzhouPsdDoorBlockEntity::new, GUANGZHOU_PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<GuangzhouPsdTopBlockEntity> GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(GuangzhouPsdTopBlockEntity::new, GUANGZHOU_PSD_TOP_BLOCK).build(null);
	public static final PsdItem GUANGZHOU_PSD_DOOR = new PsdItem(GUANGZHOU_PSD_DOOR_BLOCK, true, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final PsdItem GUANGZHOU_PSD_GLASS = new PsdItem(GUANGZHOU_PSD_GLASS_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final PsdItem GUANGZHOU_PSD_GLASS_END = new PsdItem(GUANGZHOU_PSD_GLASS_END_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final PsdItem GUANGZHOU_PSD_GLASS_COLOR_STRIP = new PsdItem(GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);

	public static final MainApgDoorBlock APG_DOOR_BLOCK = new MainApgDoorBlock();
	public static final MainApgGlassBlock APG_GLASS_BLOCK = new MainApgGlassBlock();
	public static final MainApgGlassEndBlock APG_GLASS_END_BLOCK = new MainApgGlassEndBlock();
	public static final BlockEntityType<MainApgDoorBlockEntity> MAIN_APG_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(MainApgDoorBlockEntity::new, APG_DOOR_BLOCK).build(null);
	public static final BlockEntityType<MainApgGlassBlockEntity> MAIN_APG_GLASS_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(MainApgGlassBlockEntity::new, APG_GLASS_BLOCK).build(null);
	public static final PsdItem MAIN_APG_DOOR = new PsdItem(APG_DOOR_BLOCK, true, false);
	public static final PsdItem MAIN_APG_GLASS = new PsdItem(APG_GLASS_BLOCK, false, false);
	public static final PsdItem MAIN_APG_GLASS_END = new PsdItem(APG_GLASS_END_BLOCK, false, false);

	private HibariRailworksFacilities() {
	}

	public static void registerAll() {
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "door_number_tool"), DOOR_NUMBER_TOOL);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_door"), PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass"), PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_end"), PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_end_top"), PSD_GLASS_END_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_door"), MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_end_top"), MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_door"), MAIN_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass"), MAIN_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_end"), MAIN_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_color_strip"), PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_color_strip_top"), PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_color_strip_top"), MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_psd_glass_color_strip"), MAIN_PSD_GLASS_COLOR_STRIP);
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
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_door"), APG_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_glass"), APG_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_glass_end"), APG_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_door"), MAIN_APG_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_glass"), MAIN_APG_GLASS_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_door"), MAIN_APG_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_glass"), MAIN_APG_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(HibariRailworksMod.MOD_ID, "kr_main_apg_glass_end"), MAIN_APG_GLASS_END);
	}

	static void appendItems(net.minecraft.world.item.CreativeModeTab.Output output) {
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
