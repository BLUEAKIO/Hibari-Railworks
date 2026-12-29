package dev.hibari.testing;

//? if 1.19.4 {
//? } else {
import com.google.gson.GsonBuilder;
import dev.hibari.client.screen.DoorNumberPreviewScreen;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.number.DoorNumbers;
import dev.hibari.forge.network.ForgeDisplayNetwork;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
//? }
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
//? if 1.19.4 {
/*
import net.minecraftforge.fml.ModList;
*/
//? }
import net.minecraftforge.fml.common.Mod;

//? if 1.19.4 {
//? } else {
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Optional development-only client checks. This test mod is never included in a distributable jar. */
//? }
@Mod("hibari_runtime_checks")
public final class ForgeRuntimeChecks {
	//? if 1.19.4 {
	//? } else {
	private static final String OLD_ITEM = "hibarirail:legacy_main_apg_door";
	private static final String PUBLIC_ITEM = "hibarirail:mtr_apg_door";
	private static final String OLD_DOOR = "hibarirail:legacy_main_apg_door";
	private static final BlockPos FIRST = new BlockPos(0, 80, 0);
	private static final BlockPos LAST = new BlockPos(4, 80, 0);
	private static final BlockPos PICK = new BlockPos(8, 80, 0);
	private final Map<String, Object> checks = java.util.Collections.synchronizedMap(new LinkedHashMap<>());
	private final Path output = Path.of(System.getProperty("hibari.runtimeChecksOutput", "../build/runtime-checks"));
	private CompletableFuture<Void> pending;
	private int stage;
	private int ticks;
	private int totalTicks;
	private boolean finished;

	//? }
	public ForgeRuntimeChecks() {
		//? if 1.19.4 {
		/*
		var tick = MtrTestWorld.checks(ModList.get().getModContainerById("mtr").orElseThrow().getModInfo().getVersion().toString(), MtrRecolorChecks::run);
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) tick.run();
		});
		*/
		//? } else {
		if (Boolean.getBoolean("hibari.waistPowerChecks")) {
			var waist = new GuangzhouWaistPowerRuntimeChecks(output);
			MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> { if (event.phase == TickEvent.Phase.END) waist.tick(); });
			return;
		}
		if (Boolean.getBoolean("hibari.lineSettingsChecks")) {
			var lines = new LinePowerSupplyRuntimeChecks(output, net.minecraftforge.fml.ModList.get()
					.getModContainerById("mtr").orElseThrow().getModInfo().getVersion().toString());
			MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> { if (event.phase == TickEvent.Phase.END) lines.tick(); });
			return;
		}
		if (Boolean.getBoolean("hibari.waistChecks")) {
			var waist = new GuangzhouWaistRuntimeChecks(output);
			MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> { if (event.phase == TickEvent.Phase.END) waist.tick(); });
			return;
		}
		if (Boolean.getBoolean("hibari.lampChecks")) {
			var lamps = new HoshinoLampRuntimeChecks(output);
			MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> { if (event.phase == TickEvent.Phase.END) lamps.tick(); });
			return;
		}
		if (Boolean.getBoolean("hibari.runtimeChecks")) MinecraftForge.EVENT_BUS.addListener(this::clientTick);
		//? }
	}
	//? if 1.19.4 {
	//? } else {

	private void clientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END || finished) return;
		Minecraft client = Minecraft.getInstance();
		try {
			if (++totalTicks > 12000) throw new AssertionError("Runtime checks timed out at stage " + stage);
			ticks++;
			if (stage >= 2 && ticks > 400) throw new AssertionError("No progress at runtime stage " + stage);
			switch (stage) {
				case 0 -> {
					if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding) {
						onboarding.onClose();
						return;
					}
					if (!(client.screen instanceof TitleScreen)) return;
					if (Boolean.getBoolean("hibari.ymtrChecks")) {
						String version = net.minecraftforge.fml.ModList.get().getModContainerById("mtr").orElseThrow().getModInfo().getVersion().toString();
						checks.put("ymtr_version", version);
						checks.put("game_directory", client.gameDirectory.getAbsolutePath());
						check(version.equals(System.getProperty("hibari.expectedYmtrVersion")), "expected_ymtr_version_loaded");
						for (String target : List.of("mtr.screen.EditStationScreen", "mtr.screen.EditRouteScreen", "mtr.render.RenderPSDAPGDoor", "mtr.render.RenderRouteBase")) {
							Class.forName(target); check(true, "loaded_target_" + target);
						}
					}
					client.options.pauseOnLostFocus = false;
					String world = "qa-fixes-" + System.currentTimeMillis();
					checks.put("world", world);
					client.createWorldOpenFlows().createFreshLevel(world,
							new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
									new GameRules(), WorldDataConfiguration.DEFAULT),
							new WorldOptions(12345L, false, false), registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
									.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
					advance(1);
				}
				case 1 -> {
					if (client.player == null || client.level == null || client.screen != null) return;
					server(this::prepare);
					advance(2);
				}
				case 2 -> {
					if (!ready() || ticks < 40) return;
					server(this::verifyMigration);
					advance(3);
				}
				case 3 -> {
					if (!ready() || ticks < 20) return;
					client.setScreen(null);
					client.hitResult = new BlockHitResult(Vec3.atCenterOf(PICK), Direction.UP, PICK, false);
					var pick = Minecraft.class.getDeclaredMethod("pickBlock");
					pick.setAccessible(true);
					pick.invoke(client);
					check(id(client.player.getMainHandItem()).equals(PUBLIC_ITEM), "middle_pick_immediate_public_id");
					advance(4);
				}
				case 4 -> {
					if (ticks < 20) return;
					server(() -> {
						ServerPlayer player = player();
						check(id(player.getMainHandItem()).equals(PUBLIC_ITEM), "middle_pick_server_hotbar_matches");
						player.getInventory().setItem(0, new ItemStack(HibariRailworksFacilities.DOOR_NUMBER_TOOL));
						player.getInventory().selected = 0;
						player.connection.send(new ClientboundSetCarriedItemPacket(0));
						player.inventoryMenu.broadcastChanges();
					});
					advance(5);
				}
				case 5 -> {
					if (!ready() || ticks < 20) return;
					click(FIRST); advance(6);
				}
				case 6 -> { if (ticks >= 15) { click(LAST); advance(7); } }
				case 7 -> {
					if (!(client.screen instanceof DoorNumberPreviewScreen screen)) return;
					check(((List<?>) field(screen, "entries")).size() == 2, "tool_opens_two_group_preview");
					((EditBox) field(screen, "firstNumber")).setValue("A01");
					((Button) field(screen, "outsideAutoButton")).onPress();
					Object auto = client.screen;
					((EditBox) field(auto, "carField")).setValue("2");
					((EditBox) field(auto, "doorField")).setValue("3");
					((Button) field(auto, "applyButton")).onPress();
					check(client.screen == screen, "outside_auto_returns_to_preview");
					((Button) field(screen, "saveButton")).onPress();
					advance(8);
				}
				case 8 -> {
					if (!(client.screen instanceof DoorNumberPreviewScreen screen) || !(Boolean) field(screen, "saved")) return;
					server(() -> verifySaved("A01", "A02"));
					advance(9);
				}
				case 9 -> {
					if (!ready() || ticks < 20) return;
					Files.createDirectories(output);
					Screenshot.grab(output.toFile(), "numbering-saved.png", client.getMainRenderTarget(), ignored -> {});
					check("A01".equals(dev.hibari.client.network.DoorNumberClient.numberAt(client.level, FIRST)), "saved_number_syncs_to_client");
					check("2车3门".equals(dev.hibari.client.network.DoorNumberCache.outsideAt(client.level, FIRST)), "first_outside_syncs_to_client");
					check("2车4门".equals(dev.hibari.client.network.DoorNumberCache.outsideAt(client.level, LAST)), "second_outside_syncs_to_client");
					client.setScreen(null); click(FIRST); advance(10);
				}
				case 10 -> { if (ticks >= 15) { click(LAST); advance(11); } }
				case 11 -> {
					if (!(client.screen instanceof DoorNumberPreviewScreen)) return;
					server(() -> player().setGameMode(GameType.ADVENTURE));
					advance(12);
				}
				case 12 -> {
					if (!ready() || ticks < 20) return;
					DoorNumberPreviewScreen screen = (DoorNumberPreviewScreen) client.screen;
					((EditBox) field(screen, "firstNumber")).setValue("B01");
					((Button) field(screen, "saveButton")).onPress();
					advance(13);
				}
				case 13 -> {
					DoorNumberPreviewScreen screen = (DoorNumberPreviewScreen) client.screen;
					if ((Boolean) field(screen, "saving") || ticks < 10) return;
					check(!(Boolean) field(screen, "saved"), "permission_change_rejects_save");
					server(() -> { verifySaved("A01", "A02"); verifyPacketBounds(); });
					advance(14);
				}
				case 14 -> { if (ready() && ticks >= 20) finish(null); }
				default -> throw new AssertionError("Unknown stage");
			}
		} catch (Throwable error) { finish(error); }
	}

	private void prepare() throws Exception {
		ServerPlayer player = player();
		var level = player.serverLevel();
		player.setGameMode(GameType.CREATIVE);
		for (int x = -2; x <= 10; x++) for (int z = -2; z <= 5; z++) level.setBlock(new BlockPos(x, 79, z), Blocks.STONE.defaultBlockState(), 2);
		player.teleportTo(level, 2.5, 80, 2.5, 180, 0);
		Block door = BuiltInRegistries.BLOCK.get(new ResourceLocation(OLD_DOOR));
		for (BlockPos anchor : List.of(FIRST, LAST)) {
			for (int dx = 0; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) {
				var state = door.defaultBlockState().setValue(BlockPSDAPGDoorBase.FACING, Direction.NORTH)
						.setValue(BlockPSDAPGDoorBase.SIDE, dx == 0 ? EnumSide.LEFT : EnumSide.RIGHT)
						.setValue(BlockPSDAPGDoorBase.HALF, dy == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
				level.setBlock(anchor.offset(dx, dy, 0), state, 2);
			}
		}
		Block oldBlock = BuiltInRegistries.BLOCK.get(new ResourceLocation(OLD_ITEM));
		level.setBlock(PICK, oldBlock.defaultBlockState(), 2);
		check(id(oldBlock.getCloneItemStack(level, PICK, oldBlock.defaultBlockState())).equals(PUBLIC_ITEM), "legacy_block_clone_returns_public_item");
		for (String shape : List.of("block", "stairs", "slab", "vertical_slab", "quarter_piece", "vertical_quarter_piece", "vertical_stairs", "fence", "fence_gate", "wall", "button", "pressure_plate")) {
			ResourceLocation old = new ResourceLocation("hibarirail", "rail_concrete_" + shape);
			if (!BuiltInRegistries.BLOCK.containsKey(old)) continue;
			Block block = BuiltInRegistries.BLOCK.get(old);
			check(id(block.getCloneItemStack(level, PICK, block.defaultBlockState())).equals("hibarirail:rail_concrete_" + shape), "legacy_pick_" + shape);
		}
		player.getInventory().clearContent();
		player.getInventory().setItem(0, new ItemStack(HibariRailworksFacilities.DOOR_NUMBER_TOOL));
		SimpleContainer chest = new SimpleContainer(27);
		player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> ChestMenu.threeRows(id, inventory, chest), Component.literal("QA legacy chest")));
		// Insert aliases after the open event to exercise subsequent transfer/tick handling.
		chest.setItem(0, legacy(5, "chest"));
		((ChestMenu) player.containerMenu).quickMoveStack(player, 0);
		player.getInventory().setItem(2, legacy(7, "hotbar"));
		player.getInventory().setItem(10, legacy(6, "inventory"));
		player.getInventory().setItem(40, legacy(3, "offhand"));
		player.containerMenu.setCarried(legacy(9, "cursor"));
		ItemEntity drop = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), legacy(2, "drop"));
		drop.setNoPickUpDelay();
		level.addFreshEntity(drop);
		check(id(drop.getItem()).equals(PUBLIC_ITEM), "loaded_drop_is_normalized");
		drop.playerTouch(player);
	}

	private void verifyMigration() {
		ServerPlayer player = player();
		for (var expectation : Map.of("chest", 5, "hotbar", 7, "inventory", 6, "offhand", 3, "drop", 2).entrySet()) {
			ItemStack found = ItemStack.EMPTY;
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				ItemStack stack = player.getInventory().getItem(i);
				if (stack.hasTag() && expectation.getKey().equals(stack.getTag().getString("qa_case"))) found = stack;
			}
			check(id(found).equals(PUBLIC_ITEM) && found.getCount() == expectation.getValue(), "migration_preserves_" + expectation.getKey());
		}
		ItemStack cursor = player.containerMenu.getCarried();
		check(id(cursor).equals(PUBLIC_ITEM) && cursor.getCount() == 9 && "cursor".equals(cursor.getTag().getString("qa_case")), "migration_preserves_cursor");
		player.closeContainer();
	}

	private void verifySaved(String first, String last) throws Exception {
		var level = player().serverLevel();
		DoorNumbers numbers = DoorNumbers.get(level);
		check(first.equals(numbers.get(FIRST)) && last.equals(numbers.get(LAST)), "inside_labels_saved");
		check("2\u8f663\u95e8".equals(numbers.getOutside(FIRST)) && "2\u8f664\u95e8".equals(numbers.getOutside(LAST)), "outside_labels_saved");
		var saved = level.getDataStorage().readTagFromDisk("hibarirail_door_numbers", net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion());
		var load = DoorNumbers.class.getDeclaredMethod("load", net.minecraft.nbt.CompoundTag.class);
		load.setAccessible(true);
		DoorNumbers disk = (DoorNumbers) load.invoke(null, saved.getCompound("data"));
		check(first.equals(disk.get(FIRST)) && "2\u8f664\u95e8".equals(disk.getOutside(LAST)), "labels_survive_disk_reload");
	}

	private void verifyPacketBounds() throws Exception {
		Class<?> query = Class.forName(ForgeDisplayNetwork.class.getName() + "$DoorNumberQuery");
		var decode = query.getDeclaredMethod("decode", FriendlyByteBuf.class);
		decode.setAccessible(true);
		for (int count : new int[]{-1, 0, 129, Integer.MAX_VALUE}) {
			FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
			try {
				buffer.writeVarInt(count);
				try { decode.invoke(null, buffer); throw new AssertionError("Invalid query count accepted"); }
				catch (InvocationTargetException failure) { if (!(failure.getCause() instanceof DecoderException)) throw failure; }
			} finally { buffer.release(); }
		}
		check(true, "invalid_query_counts_rejected");
	}

	private void click(BlockPos pos) {
		Minecraft client = Minecraft.getInstance();
		client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
	}

	private static ItemStack legacy(int count, String name) {
		ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(OLD_ITEM)), count);
		stack.getOrCreateTag().putString("qa_case", name);
		return stack;
	}

	private static String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
	private static Object field(Object object, String name) throws Exception {
		var field = object.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(object);
	}
	private static ServerPlayer player() { Minecraft client = Minecraft.getInstance(); return client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID()); }
	private void advance(int next) { stage = next; ticks = 0; }
	private void server(Checked work) {
		pending = CompletableFuture.runAsync(() -> { try { work.run(); } catch (Exception e) { throw new RuntimeException(e); } }, Minecraft.getInstance().getSingleplayerServer());
	}
	private boolean ready() { if (!pending.isDone()) return false; pending.join(); return true; }
	private void check(boolean value, String name) { if (!value) throw new AssertionError(name); checks.put(name, true); }
	private void finish(Throwable failure) {
		finished = true;
		checks.put("success", failure == null);
		checks.put("stage", stage);
		if (failure != null) {
			checks.put("error", failure.toString());
			failure.printStackTrace();
		}
		try {
			Files.createDirectories(output);
			Files.writeString(output.resolve("report.json"), new GsonBuilder().setPrettyPrinting().create().toJson(checks));
		} catch (Exception e) { e.printStackTrace(); }
		System.out.println("HIBARI_RUNTIME_CHECKS " + (failure == null ? "PASSED" : "FAILED"));
		Minecraft.getInstance().stop();
	}
	@FunctionalInterface private interface Checked { void run() throws Exception; }
	//? }
}
