package com.kivotosrailway;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class KivotosRailwayFacilities {
	public static final KrDoorNumberToolItem DOOR_NUMBER_TOOL = new KrDoorNumberToolItem();
	public static final KrPsdDoorBlock PSD_DOOR_BLOCK = new KrPsdDoorBlock();
	public static final KrPsdGlassBlock PSD_GLASS_BLOCK = new KrPsdGlassBlock();
	public static final KrPsdGlassEndBlock PSD_GLASS_END_BLOCK = new KrPsdGlassEndBlock();
	public static final KrPsdGlassEndTopBlock PSD_GLASS_END_TOP_BLOCK = new KrPsdGlassEndTopBlock();
	public static final BlockEntityType<KrPsdDoorBlockEntity> MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrPsdDoorBlockEntity::new, PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<KrPsdGlassEndTopBlockEntity> MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrPsdGlassEndTopBlockEntity::new, PSD_GLASS_END_TOP_BLOCK).build(null);
	public static final KrPsdItem MAIN_PSD_DOOR = new KrPsdItem(PSD_DOOR_BLOCK, true, true);
	public static final KrPsdItem MAIN_PSD_GLASS = new KrPsdItem(PSD_GLASS_BLOCK, false, true);
	public static final KrPsdItem MAIN_PSD_GLASS_END = new KrPsdItem(PSD_GLASS_END_BLOCK, false, true, PSD_GLASS_END_TOP_BLOCK);
	public static final KrPsdGlassColorStripBlock PSD_GLASS_COLOR_STRIP_BLOCK = new KrPsdGlassColorStripBlock();
	public static final KrPsdGlassColorStripTopBlock PSD_GLASS_COLOR_STRIP_TOP_BLOCK = new KrPsdGlassColorStripTopBlock();
	public static final BlockEntityType<KrPsdGlassColorStripTopBlockEntity> MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrPsdGlassColorStripTopBlockEntity::new, PSD_GLASS_COLOR_STRIP_TOP_BLOCK).build(null);
	public static final KrPsdItem MAIN_PSD_GLASS_COLOR_STRIP = new KrPsdItem(PSD_GLASS_COLOR_STRIP_BLOCK, false, true, PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
	public static final KrLanzhouPsdDoorBlock LANZHOU_PSD_DOOR_BLOCK = new KrLanzhouPsdDoorBlock();
	public static final KrLanzhouPsdGlassBlock LANZHOU_PSD_GLASS_BLOCK = new KrLanzhouPsdGlassBlock();
	public static final KrLanzhouPsdGlassEndBlock LANZHOU_PSD_GLASS_END_BLOCK = new KrLanzhouPsdGlassEndBlock();
	public static final KrLanzhouPsdTopBlock LANZHOU_PSD_TOP_BLOCK = new KrLanzhouPsdTopBlock();
	public static final KrLanzhouPsdEndTopBlock LANZHOU_PSD_END_TOP_BLOCK = new KrLanzhouPsdEndTopBlock();
	public static final BlockEntityType<KrLanzhouPsdDoorBlockEntity> LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrLanzhouPsdDoorBlockEntity::new, LANZHOU_PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<KrLanzhouPsdTopBlockEntity> LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrLanzhouPsdTopBlockEntity::new, LANZHOU_PSD_TOP_BLOCK).build(null);
	public static final BlockEntityType<KrLanzhouPsdEndTopBlockEntity> LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrLanzhouPsdEndTopBlockEntity::new, LANZHOU_PSD_END_TOP_BLOCK).build(null);
	public static final KrPsdItem LANZHOU_PSD_DOOR = new KrPsdItem(LANZHOU_PSD_DOOR_BLOCK, true, true, LANZHOU_PSD_TOP_BLOCK);
	public static final KrPsdItem LANZHOU_PSD_GLASS = new KrPsdItem(LANZHOU_PSD_GLASS_BLOCK, false, true, LANZHOU_PSD_TOP_BLOCK);
	public static final KrPsdItem LANZHOU_PSD_GLASS_END = new KrPsdItem(LANZHOU_PSD_GLASS_END_BLOCK, false, true, LANZHOU_PSD_END_TOP_BLOCK);

	public static final KrTokyuPsdDoorBlock TOKYU_PSD_DOOR_BLOCK = new KrTokyuPsdDoorBlock();
	public static final KrTokyuPsdGlassBlock TOKYU_PSD_GLASS_BLOCK = new KrTokyuPsdGlassBlock();
	public static final KrTokyuPsdGlassEndBlock TOKYU_PSD_GLASS_END_BLOCK = new KrTokyuPsdGlassEndBlock();
	public static final KrTokyuPsdGlassColorStripBlock TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK = new KrTokyuPsdGlassColorStripBlock();
	public static final KrTokyuPsdTopBlock TOKYU_PSD_TOP_BLOCK = new KrTokyuPsdTopBlock();
	public static final BlockEntityType<KrTokyuPsdDoorBlockEntity> TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrTokyuPsdDoorBlockEntity::new, TOKYU_PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<KrTokyuPsdTopBlockEntity> TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrTokyuPsdTopBlockEntity::new, TOKYU_PSD_TOP_BLOCK).build(null);
	public static final KrPsdItem TOKYU_PSD_DOOR = new KrPsdItem(TOKYU_PSD_DOOR_BLOCK, true, true, TOKYU_PSD_TOP_BLOCK);
	public static final KrPsdItem TOKYU_PSD_GLASS = new KrPsdItem(TOKYU_PSD_GLASS_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
	public static final KrPsdItem TOKYU_PSD_GLASS_END = new KrPsdItem(TOKYU_PSD_GLASS_END_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
	public static final KrPsdItem TOKYU_PSD_GLASS_COLOR_STRIP = new KrPsdItem(TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK, false, true, TOKYU_PSD_TOP_BLOCK);
	public static final KrGuangzhouPsdDoorBlock GUANGZHOU_PSD_DOOR_BLOCK = new KrGuangzhouPsdDoorBlock();
	public static final KrGuangzhouPsdGlassBlock GUANGZHOU_PSD_GLASS_BLOCK = new KrGuangzhouPsdGlassBlock();
	public static final KrGuangzhouPsdGlassEndBlock GUANGZHOU_PSD_GLASS_END_BLOCK = new KrGuangzhouPsdGlassEndBlock();
	public static final KrGuangzhouPsdGlassColorStripBlock GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK = new KrGuangzhouPsdGlassColorStripBlock();
	public static final KrGuangzhouPsdTopBlock GUANGZHOU_PSD_TOP_BLOCK = new KrGuangzhouPsdTopBlock();
	public static final BlockEntityType<KrGuangzhouPsdDoorBlockEntity> GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrGuangzhouPsdDoorBlockEntity::new, GUANGZHOU_PSD_DOOR_BLOCK).build(null);
	public static final BlockEntityType<KrGuangzhouPsdTopBlockEntity> GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrGuangzhouPsdTopBlockEntity::new, GUANGZHOU_PSD_TOP_BLOCK).build(null);
	public static final KrPsdItem GUANGZHOU_PSD_DOOR = new KrPsdItem(GUANGZHOU_PSD_DOOR_BLOCK, true, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final KrPsdItem GUANGZHOU_PSD_GLASS = new KrPsdItem(GUANGZHOU_PSD_GLASS_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final KrPsdItem GUANGZHOU_PSD_GLASS_END = new KrPsdItem(GUANGZHOU_PSD_GLASS_END_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);
	public static final KrPsdItem GUANGZHOU_PSD_GLASS_COLOR_STRIP = new KrPsdItem(GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK, false, true, GUANGZHOU_PSD_TOP_BLOCK);

	public static final KrMainApgDoorBlock APG_DOOR_BLOCK = new KrMainApgDoorBlock();
	public static final KrMainApgGlassBlock APG_GLASS_BLOCK = new KrMainApgGlassBlock();
	public static final KrMainApgGlassEndBlock APG_GLASS_END_BLOCK = new KrMainApgGlassEndBlock();
	public static final BlockEntityType<KrMainApgDoorBlockEntity> MAIN_APG_DOOR_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrMainApgDoorBlockEntity::new, APG_DOOR_BLOCK).build(null);
	public static final BlockEntityType<KrMainApgGlassBlockEntity> MAIN_APG_GLASS_BLOCK_ENTITY_TYPE =
			BlockEntityType.Builder.of(KrMainApgGlassBlockEntity::new, APG_GLASS_BLOCK).build(null);
	public static final KrPsdItem MAIN_APG_DOOR = new KrPsdItem(APG_DOOR_BLOCK, true, false);
	public static final KrPsdItem MAIN_APG_GLASS = new KrPsdItem(APG_GLASS_BLOCK, false, false);
	public static final KrPsdItem MAIN_APG_GLASS_END = new KrPsdItem(APG_GLASS_END_BLOCK, false, false);

	private KivotosRailwayFacilities() {
	}

	public static void registerAll() {
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "door_number_tool"), DOOR_NUMBER_TOOL);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_door"), PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass"), PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_end"), PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_end_top"), PSD_GLASS_END_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_door"), MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_end_top"), MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_door"), MAIN_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass"), MAIN_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_end"), MAIN_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_color_strip"), PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_color_strip_top"), PSD_GLASS_COLOR_STRIP_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_color_strip_top"), MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_psd_glass_color_strip"), MAIN_PSD_GLASS_COLOR_STRIP);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_glass"), LANZHOU_PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_top"), LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_glass_end_top"), LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_door"), LANZHOU_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_glass"), LANZHOU_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "lanzhou_psd_glass_end"), LANZHOU_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_glass"), TOKYU_PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_top"), TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_door"), TOKYU_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_glass"), TOKYU_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_glass_end"), TOKYU_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "tokyu_psd_glass_color_strip"), TOKYU_PSD_GLASS_COLOR_STRIP);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_top_2017"), GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_door_2017"), GUANGZHOU_PSD_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_glass_2017"), GUANGZHOU_PSD_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_glass_end_2017"), GUANGZHOU_PSD_GLASS_END);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "guangzhou_psd_glass_color_strip_2017"), GUANGZHOU_PSD_GLASS_COLOR_STRIP);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_door"), APG_DOOR_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_glass"), APG_GLASS_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_glass_end"), APG_GLASS_END_BLOCK);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_door"), MAIN_APG_DOOR_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_glass"), MAIN_APG_GLASS_BLOCK_ENTITY_TYPE);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_door"), MAIN_APG_DOOR);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_glass"), MAIN_APG_GLASS);
		Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(KivotosRailwayMod.MOD_ID, "kr_main_apg_glass_end"), MAIN_APG_GLASS_END);
	}

	static void appendItems(net.minecraft.world.item.CreativeModeTab.Output output) {
		output.accept(DOOR_NUMBER_TOOL);
		output.accept(MAIN_PSD_DOOR);
		output.accept(MAIN_PSD_GLASS);
		output.accept(MAIN_PSD_GLASS_END);
		output.accept(MAIN_PSD_GLASS_COLOR_STRIP);
		output.accept(LANZHOU_PSD_DOOR);
		output.accept(LANZHOU_PSD_GLASS);
		output.accept(LANZHOU_PSD_GLASS_END);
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
