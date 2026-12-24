package dev.hibari.door;

import dev.hibari.door.PlatformDesign.Part;
import dev.hibari.door.number.DoorNumberToolItem;
import dev.hibari.door.settings.DoorSettings;
import dev.hibari.door.waist.GuangzhouDoorWaist;
import dev.hibari.door.waist.GuangzhouWaistLayouts;
import dev.hibari.item.UtilityKeyItem;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mapping.mapper.BlockEntityExtension;
import org.mtr.mod.block.BlockAPGDoor;
import org.mtr.mod.block.BlockAPGGlass;
import org.mtr.mod.block.BlockAPGGlassEnd;
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.block.BlockPSDDoor;
import org.mtr.mod.block.BlockPSDGlass;
import org.mtr.mod.block.BlockPSDGlassEnd;
import org.mtr.mod.block.BlockPSDTop;

import java.util.EnumMap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

public final class HibariRailworksFacilities {
	private static final Map<ResourceLocation, Block> BLOCKS = new LinkedHashMap<>();
	private static final Map<ResourceLocation, Item> ITEMS = new LinkedHashMap<>();
	private static final Map<ResourceLocation, Block> ALIAS_BLOCKS = new LinkedHashMap<>();
	private static final Map<ResourceLocation, Item> ALIAS_ITEMS = new LinkedHashMap<>();
	private static final Map<ResourceLocation, BlockEntityType<?>> ALIAS_TYPES = new LinkedHashMap<>();
	private static final Map<Block, PlatformItem> BY_BLOCK = new IdentityHashMap<>();
	private static final Map<Block, Part> PARTS = new IdentityHashMap<>();
	private static final Map<Block, PlatformDesign> EMERGENCY = new IdentityHashMap<>();
	private static final Map<ResourceLocation, BlockEntityType<?>> TYPES = new LinkedHashMap<>();
	private static final Map<PlatformDesign, BlockEntityType<DoorEntity>> DOORS = new EnumMap<>(PlatformDesign.class);
	private static final Map<Block, BlockEntityType<CoverEntity>> COVERS = new IdentityHashMap<>();
	private static final Map<Block, Block> LEGACY_BLOCKS = new IdentityHashMap<>();
	private static final Map<Block, Block> RENAMED_BLOCKS = new IdentityHashMap<>();
	private static final Map<Item, Item> PRIMARY_ITEMS = new IdentityHashMap<>();
	private static final Map<Block, BlockEntityType<?>> TYPE_FOR_BLOCK = new IdentityHashMap<>();
	private static final Map<BlockEntityType<DoorEntity>, PlatformDesign> DOOR_TYPE_OWNER = new IdentityHashMap<>();
	private static final Map<BlockEntityType<CoverEntity>, Block> COVER_TYPE_OWNER = new IdentityHashMap<>();
	private static final Map<BlockEntityType<GlassEntity>, Block> GLASS_TYPE_OWNER = new IdentityHashMap<>();
	private static final Map<BlockEntityType<ApgEmergencyDoorBlock.Anchor>, Block> EMERGENCY_TYPE_OWNER = new IdentityHashMap<>();
	public static final Item MAIN_PSD_DOOR;
	public static final Item UTILITY_KEY = new UtilityKeyItem();
	public static final BlockEntityType<ApgEmergencyDoorBlock.Anchor> MAIN_APG_EMERGENCY_TYPE;
	public static final BlockEntityType<GlassEntity> GLASS_TYPE;

	static {
		ITEMS.put(id("door_number_tool"), new DoorNumberToolItem());
		ITEMS.put(id("utility_key"), UTILITY_KEY);
		for (PlatformDesign design : PlatformDesign.values()) {
			for (Part part : design.parts()) {
				ResourceLocation id = id(design.path(part));
				Block block = create(design, part);
				String coverPath = design.cover(part);
				PlatformCover cover = coverPath == null ? null : cover(id(coverPath), design);
				PlatformItem item = new PlatformItem(block, design, cover);
				BLOCKS.put(id, block);
				ITEMS.put(id, item);
				BY_BLOCK.put(block, item);
				PARTS.put(block, part);
				if (part == Part.DOOR) {
					BlockEntityType<DoorEntity> type = BlockEntityType.Builder.of(DoorEntity::new, block).build(null);
					DOORS.put(design, type);
					TYPES.put(id, type);
					TYPE_FOR_BLOCK.put(block, type);
					DOOR_TYPE_OWNER.put(type, design);
				}
			}
			if (design.emergency("") != null) registerEmergency(design);
		}
		if (!ITEMS.keySet().stream().map(ResourceLocation::getPath).toList().equals(PlatformDesign.itemOrder())) {
			throw new IllegalStateException("Unexpected platform item registration order: " + ITEMS.keySet());
		}
		ResourceLocation halfDoor = id(PlatformDesign.DEFAULT_APG.emergency(""));
		MAIN_APG_EMERGENCY_TYPE = BlockEntityType.Builder.of(ApgEmergencyDoorBlock.Anchor::new, BLOCKS.get(halfDoor)).build(null);
		TYPES.put(halfDoor, MAIN_APG_EMERGENCY_TYPE);
		TYPE_FOR_BLOCK.put(BLOCKS.get(halfDoor), MAIN_APG_EMERGENCY_TYPE);
		EMERGENCY_TYPE_OWNER.put(MAIN_APG_EMERGENCY_TYPE, BLOCKS.get(halfDoor));
		MAIN_PSD_DOOR = ITEMS.get(id(PlatformDesign.DEFAULT.path(Part.DOOR)));
		ResourceLocation glassId = id(PlatformDesign.DEFAULT_APG.path(Part.GLASS));
		GLASS_TYPE = BlockEntityType.Builder.of(GlassEntity::new, BLOCKS.get(glassId)).build(null);
		TYPES.put(glassId, GLASS_TYPE);
		TYPE_FOR_BLOCK.put(BLOCKS.get(glassId), GLASS_TYPE);
		GLASS_TYPE_OWNER.put(GLASS_TYPE, BLOCKS.get(glassId));
		createAliases();
	}

	private HibariRailworksFacilities() { }

	private static void registerEmergency(PlatformDesign design) {
		Part support = design == PlatformDesign.DEFAULT ? Part.GLASS_COLOR_STRIP : Part.GLASS;
		PlatformCover top = coverFor(BLOCKS.get(id(design.path(support))));
		EmergencyDoorShapes shapes = switch (design) {
			case HOSHINO, TOKYU, GUANGZHOU -> EmergencyDoorShapes.INSET_4;
			default -> EmergencyDoorShapes.INSET_3;
		};
		EmergencyDoorSet doors = new EmergencyDoorSet(top, shapes);
		ResourceLocation body = id(design.emergency(""));
		BLOCKS.put(body, doors.body);
		BLOCKS.put(id(design.emergency("_swing")), doors.swing);
		EMERGENCY.put(doors.body, design);
		ITEMS.put(body, doors.item(EmergencyDoorPart.LEFT));
		ITEMS.put(id(design.emergency("_wide")), doors.item(EmergencyDoorPart.WIDE_LEFT));
		ITEMS.put(id(design.emergency("_end")), doors.item(EmergencyDoorPart.END_LEFT));
	}

	public static PlatformDesign emergencyDesign(Block block) { return EMERGENCY.get(block); }

	static boolean matches(Item actual, Item primary) {
		return actual == primary || PRIMARY_ITEMS.get(actual) == primary;
	}
	static Item publicItemForLegacy(Item item) { return PRIMARY_ITEMS.getOrDefault(item, item); }
	@SuppressWarnings("unchecked")
	static <Entity extends BlockEntityExtension> BlockEntityType<Entity> typeFor(Block block, BlockEntityType<Entity> primary) {
		final BlockEntityType<?> found = TYPE_FOR_BLOCK.get(block);
		return found == null ? primary : (BlockEntityType<Entity>) found;
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation("hibarirail", path);
	}

	private static PlatformCover cover(ResourceLocation id, PlatformDesign design) {
		return (PlatformCover) BLOCKS.computeIfAbsent(id, key -> {
			PlatformCover block = design == PlatformDesign.TOKYU ? new PlatformCover.Tokyu() : new PlatformCover();
			BlockEntityType<CoverEntity> type = BlockEntityType.Builder.of(CoverEntity::new, block).build(null);
			COVERS.put(block, type);
			TYPES.put(key, type);
			TYPE_FOR_BLOCK.put(block, type);
			COVER_TYPE_OWNER.put(type, block);
			return block;
		});
	}

	private static Block create(PlatformDesign design, Part part) {
		if (design == PlatformDesign.HOSHINO_APG) {
			return switch (part) {
				case DOOR -> new HoshinoGate();
				case GLASS -> new HoshinoCabinet();
				case GLASS_END -> new HoshinoCabinet.End();
				default -> throw new IllegalArgumentException(part.name());
			};
		}
		if (design == PlatformDesign.DEFAULT_APG) {
			return switch (part) {
				case DOOR -> new HalfDoor();
				case GLASS -> new BlockAPGGlass() {
					@Override public org.mtr.mapping.holder.Item asItem2() { return itemFor(this); }
					@Override public BlockEntityExtension createBlockEntity(org.mtr.mapping.holder.BlockPos pos, org.mtr.mapping.holder.BlockState state) {
						return new GlassEntity(pos.data, state.data);
					}
				};
				case GLASS_END -> new BlockAPGGlassEnd() {
					@Override public org.mtr.mapping.holder.Item asItem2() { return itemFor(this); }
				};
				default -> throw new IllegalArgumentException(part.name());
			};
		}
		return switch (part) {
			case DOOR -> new BlockPSDDoor(0) {
				@Override public org.mtr.mapping.holder.Item asItem2() { return itemFor(this); }
				@Override public BlockEntityExtension createBlockEntity(org.mtr.mapping.holder.BlockPos pos, org.mtr.mapping.holder.BlockState state) {
					return new DoorEntity(pos.data, state.data);
				}
			};
			case GLASS, GLASS_COLOR_STRIP -> new BlockPSDGlass(0) {
				@Override public org.mtr.mapping.holder.Item asItem2() { return itemFor(this); }
			};
			case GLASS_END -> new BlockPSDGlassEnd(0) {
				@Override public org.mtr.mapping.holder.Item asItem2() { return itemFor(this); }
			};
		};
	}

	static class HalfDoor extends BlockAPGDoor {
		@Override public org.mtr.mapping.holder.Item asItem2() { return itemFor(this); }
		@Override public BlockEntityExtension createBlockEntity(org.mtr.mapping.holder.BlockPos pos, org.mtr.mapping.holder.BlockState state) {
			return new DoorEntity(pos.data, state.data);
		}
	}

	static org.mtr.mapping.holder.Item itemFor(Block block) {
		return new org.mtr.mapping.holder.Item(BY_BLOCK.get(block));
	}

	static PlatformCover coverFor(Block block) {
		PlatformItem item = BY_BLOCK.get(block);
		return item == null ? null : item.cover;
	}

	public static PlatformDesign design(Block block) {
		PlatformItem item = BY_BLOCK.get(block);
		return item == null ? null : item.design;
	}

	public static Part part(Block block) { return PARTS.get(block); }

	public static boolean isCover(Block support, Block cover) {
		PlatformCover found = coverFor(support);
		return found != null && found == cover;
	}

	public static void blocks(BiConsumer<ResourceLocation, Block> register) {
		BLOCKS.forEach(register);
		ALIAS_BLOCKS.forEach(register);
	}
	public static void items(BiConsumer<ResourceLocation, Item> register) {
		ITEMS.forEach(register);
		ALIAS_ITEMS.forEach(register);
	}
	public static void types(BiConsumer<ResourceLocation, BlockEntityType<?>> register) {
		TYPES.forEach(register);
		ALIAS_TYPES.forEach(register);
	}
	public static void doors(BiConsumer<PlatformDesign, BlockEntityType<DoorEntity>> register) {
		DOOR_TYPE_OWNER.forEach((type, design) -> register.accept(design, type));
	}
	public static void covers(BiConsumer<Block, BlockEntityType<CoverEntity>> register) {
		COVER_TYPE_OWNER.forEach((type, block) -> register.accept(block, type));
	}
	public static void glassTypes(Consumer<BlockEntityType<GlassEntity>> register) {
		GLASS_TYPE_OWNER.keySet().forEach(register);
	}
	public static void emergencyTypes(Consumer<BlockEntityType<ApgEmergencyDoorBlock.Anchor>> register) {
		EMERGENCY_TYPE_OWNER.keySet().forEach(register);
	}
	public static void appendItems(CreativeModeTab.Output output) { ITEMS.forEach((id, item) -> { if (!id.getPath().startsWith("lanzhou_")) output.accept(item); }); }

	private static void createAliases() {
		for (final var entry : BLOCKS.entrySet()) {
			final String path = entry.getKey().getPath();
			if (!path.startsWith("mtr_psd_") && !path.startsWith("mtr_apg_")) continue;
			final Block primary = entry.getValue();
			final Block legacy = cloneBlock(primary);
			LEGACY_BLOCKS.put(primary, legacy);
			addAliasBlock(new ResourceLocation("hibarirail", "legacy_main_" + path.substring(4)), primary, legacy);
		}
		for (final var entry : ITEMS.entrySet()) {
			final String path = entry.getKey().getPath();
			if (!path.startsWith("mtr_psd_") && !path.startsWith("mtr_apg_")) continue;
			final Item primary = entry.getValue();
			final Item legacy = cloneItem(primary, LEGACY_BLOCKS::get);
			addAliasItem(new ResourceLocation("hibarirail", "legacy_main_" + path.substring(4)), primary, legacy);
		}
	}

	private static Block cloneBlock(Block primary) {
		try {
			try {
				final var constructor = primary.getClass().getDeclaredConstructor();
				constructor.setAccessible(true);
				return constructor.newInstance();
			} catch (NoSuchMethodException noEmptyConstructor) {
				final var constructor = primary.getClass().getDeclaredConstructor(int.class);
				constructor.setAccessible(true);
				return constructor.newInstance(0);
			}
		} catch (ReflectiveOperationException exception) {
			throw new IllegalStateException("Cannot clone block for legacy ID: " + primary, exception);
		}
	}

	private static Item cloneItem(Item primary, UnaryOperator<Block> legacy) {
		if (primary instanceof PlatformItem item) {
			return new PlatformItem(legacy.apply(item.block), item.design,
					item.cover == null ? null : (PlatformCover) legacy.apply(item.cover));
		}
		if (primary instanceof DoorNumberToolItem) return new DoorNumberToolItem();
		if (primary instanceof UtilityKeyItem) return new UtilityKeyItem();
		throw new IllegalStateException("Unsupported legacy item alias: " + primary);
	}

	private static void addAliasBlock(ResourceLocation aliasId, Block primary, Block alias) {
		ALIAS_BLOCKS.put(aliasId, alias);
		PARTS.put(alias, PARTS.get(primary));
		final PlatformDesign emergency = EMERGENCY.get(primary);
		if (emergency != null) EMERGENCY.put(alias, emergency);
		final BlockEntityType<?> primaryType = TYPE_FOR_BLOCK.get(primary);
		if (primaryType == null) return;
		final BlockEntityType<?> aliasType = createAliasType(primaryType, alias);
		if (aliasType == null) return;
		TYPE_FOR_BLOCK.put(alias, aliasType);
		ALIAS_TYPES.put(aliasId, aliasType);
		if (DOOR_TYPE_OWNER.get(primaryType) != null) {
			DOOR_TYPE_OWNER.put((BlockEntityType<DoorEntity>) aliasType, DOOR_TYPE_OWNER.get(primaryType));
		} else if (COVER_TYPE_OWNER.get(primaryType) != null) {
			COVER_TYPE_OWNER.put((BlockEntityType<CoverEntity>) aliasType, alias);
		} else if (GLASS_TYPE_OWNER.get(primaryType) != null) {
			GLASS_TYPE_OWNER.put((BlockEntityType<GlassEntity>) aliasType, alias);
		} else if (EMERGENCY_TYPE_OWNER.get(primaryType) != null) {
			EMERGENCY_TYPE_OWNER.put((BlockEntityType<ApgEmergencyDoorBlock.Anchor>) aliasType, alias);
		}
	}

	@SuppressWarnings("unchecked")
	private static BlockEntityType<?> createAliasType(BlockEntityType<?> primaryType, Block alias) {
		if (DOOR_TYPE_OWNER.containsKey(primaryType)) return BlockEntityType.Builder.of(DoorEntity::new, alias).build(null);
		if (COVER_TYPE_OWNER.containsKey(primaryType)) return BlockEntityType.Builder.of(CoverEntity::new, alias).build(null);
		if (GLASS_TYPE_OWNER.containsKey(primaryType)) return BlockEntityType.Builder.of(GlassEntity::new, alias).build(null);
		if (EMERGENCY_TYPE_OWNER.containsKey(primaryType)) {
			return BlockEntityType.Builder.of(ApgEmergencyDoorBlock.Anchor::new, alias).build(null);
		}
		return null;
	}

	private static void addAliasItem(ResourceLocation aliasId, Item primary, Item alias) {
		ALIAS_ITEMS.put(aliasId, alias);
		PRIMARY_ITEMS.put(alias, primary);
		if (primary instanceof PlatformItem primaryItem && alias instanceof PlatformItem aliasItem) {
			BY_BLOCK.put(aliasItem.block, aliasItem);
		}
	}

	public static final class DoorEntity extends BlockPSDAPGDoorBase.BlockEntityBase implements DoorSettings.Target {
		private DoorSettings settings = DoorSettings.DEFAULT;
		private boolean sendReset;
		private GuangzhouDoorWaist.Selection waistSelection = GuangzhouDoorWaist.DEFAULT_SELECTION;

		@Override public DoorSettings settings() { return settings; }
		@Override public boolean warningByDefault() { return design(getBlockState().getBlock()).warningByDefault(); }
		@Override public void setSettings(DoorSettings value) {
			if (settings.equals(value)) return;
			settings = value;
			sendReset = value.equals(DoorSettings.DEFAULT);
			setChanged();
			if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
		}

		public GuangzhouDoorWaist.Selection waistSelection() { return waistSelection; }

		public void setWaistSelection(GuangzhouDoorWaist.Selection value) {
			if (waistSelection.equals(value)) return;
			waistSelection = value;
			setChanged();
			if (level != null && !level.isClientSide) {
				level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
			}
		}

		@Override public void blockEntityTick() {
			if (level instanceof net.minecraft.server.level.ServerLevel server
					&& design(getBlockState().getBlock()) == PlatformDesign.GUANGZHOU) {
				GuangzhouWaistLayouts.get(server).tick(server, this);
			}
		}

		@Override public void readCompoundTag(org.mtr.mapping.holder.CompoundTag tag) {
			super.readCompoundTag(tag);
			settings = DoorSettings.load(tag.data);
			if (tag.data.contains("waist_selection", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
				final var waist = tag.data.getCompound("waist_selection");
				final var supply = dev.hibari.station.LinePowerSupply.byId(waist.getString("supply"))
						.orElse(dev.hibari.station.LinePowerSupply.DEFAULT);
				waistSelection = new GuangzhouDoorWaist.Selection(waist.getLong("platform"), supply,
						waist.getInt("index"), waist.getLong("version"));
			}
			sendReset = false;
		}

		@Override public void writeCompoundTag(org.mtr.mapping.holder.CompoundTag tag) {
			super.writeCompoundTag(tag);
			settings.save(tag.data, sendReset);
			final var waist = new net.minecraft.nbt.CompoundTag();
			waist.putLong("platform", waistSelection.platformId());
			waist.putString("supply", waistSelection.supply().id());
			waist.putInt("index", waistSelection.index());
			waist.putLong("version", waistSelection.layoutVersion());
			tag.data.put("waist_selection", waist);
		}

		DoorEntity(BlockPos pos, BlockState state) {
			super(new org.mtr.mapping.holder.BlockEntityType<>(typeFor(state.getBlock(), DOORS.get(design(state.getBlock())))),
					new org.mtr.mapping.holder.BlockPos(pos), new org.mtr.mapping.holder.BlockState(state));
		}
	}

	public static final class CoverEntity extends EmergencyDoorTopBlockEntity {
		CoverEntity(BlockPos pos, BlockState state) {
			super(typeFor(state.getBlock(), COVERS.get(state.getBlock())), pos, state);
		}
	}

	public static final class GlassEntity extends BlockPSDTop.BlockEntityBase {
		GlassEntity(BlockPos pos, BlockState state) {
			super(new org.mtr.mapping.holder.BlockEntityType<>(typeFor(state.getBlock(), GLASS_TYPE)),
					new org.mtr.mapping.holder.BlockPos(pos), new org.mtr.mapping.holder.BlockState(state));
		}
	}
}
