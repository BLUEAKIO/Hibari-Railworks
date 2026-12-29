package dev.hibari.testing;

import com.google.gson.GsonBuilder;
import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.render.GuangzhouDoorWaistRenderer;
import dev.hibari.client.render.GuangzhouGlassWaistRenderer;
import dev.hibari.door.waist.DoorWaistGeometry;
import dev.hibari.door.GuangzhouPsdDoorBlockEntity;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.number.DoorNumbers;
import dev.hibari.door.waist.GuangzhouDoorWaist;
import dev.hibari.door.waist.GuangzhouWaistLayouts;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.StationCodes;
import mtr.block.BlockPSDAPGBase;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.block.IBlock.EnumSide;
import mtr.data.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
//? if <1.19 {
//? } else {
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
//? }

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/** Opt-in actual server/client QA. Never loads an existing user world or overrides the style resolver. */
public final class GuangzhouWaistPowerRuntimeChecks {
	private static final long O = 98001, T = 98002, P = 98101;
	private record Row(BlockPos first, Direction facing, long platform) {
		BlockPos anchor(int i) { return first.relative(facing.getClockWise(), i * 5); }
	}
	private static final List<Row> ROWS = List.of(new Row(new BlockPos(0, 80, 0), Direction.NORTH, P),
			new Row(new BlockPos(26, 80, 1), Direction.SOUTH, P),
			new Row(new BlockPos(50, 80, 0), Direction.EAST, P + 2),
			new Row(new BlockPos(70, 80, 26), Direction.WEST, P + 3),
			new Row(new BlockPos(0, 80, 20), Direction.NORTH, P + 1));
	private final Path output;
	private final Map<String, Object> checks = Collections.synchronizedMap(new LinkedHashMap<>());
	private final List<String> captures = new ArrayList<>();
	private final AtomicInteger written = new AtomicInteger();
	private final long started = System.currentTimeMillis();
	private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null), reload;
	private volatile long actionTick;
	private String world;
	private int stage, ticks, totalTicks, settled;
	private long originalVersion;
	private boolean finished, inAction;

	public GuangzhouWaistPowerRuntimeChecks(Path output) { this.output = output; }
	public void tick() {
		if (finished || inAction) return; inAction = true; Minecraft client = Minecraft.getInstance();
		try {
			if (++totalTicks > 24000 || stage > 1 && ++ticks > 1600) throw new AssertionError("Waist power timeout at " + stage);
			//? if <1.19 {
			/*
			MtrTestWorld.confirm(client, world);
			switch (stage) {
			*/
			//? } else if 1.19.4 {
			/*
			MtrTestWorld.confirm(client, world); switch (stage) {
			*/
			//? } else {
			switch (stage) {
			//? }
				case 0 -> {
					//? if <1.19 {
					//? } else {
					if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen screen) { screen.onClose(); return; }
					//? }
					if (!(client.screen instanceof TitleScreen) || client.getOverlay() != null) return;
					check(client.gameDirectory.getCanonicalFile().toPath().equals(Path.of(System.getProperty("hibari.expectedGameDirectory")).toRealPath()), "isolated_game_directory");
					checks.put("started_at_epoch_ms", started); checks.put("game_directory", client.gameDirectory.toString()); checks.put("user_saves_opened", false);
					client.options.pauseOnLostFocus = false; client.options.hideGui = true;
					//? if <1.18 {
					/*
					client.options.renderDistance = 6;  client.options.fov = 60;
					*/
					//? } else if 1.18.2 {
					/*
					client.options.renderDistance = 6; client.options.simulationDistance = 6; client.options.fov = 60;
					*/
					//? } else {
					client.options.renderDistance().set(6); client.options.simulationDistance().set(6); client.options.fov().set(60);
					//? }
					world = "qa-waist-power-" + started; checks.put("world", world);
					//? if <1.19 {
					/*
					MtrTestWorld.create(client, world); advance();
					*/
					//? } else {
					client.createWorldOpenFlows().createFreshLevel(world,
							new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
							new WorldOptions(12345, false, false), registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
									.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions()); advance();
					//? }
				}
				case 1 -> { if (inWorld()) { server(this::prepare); advance(); } }
				case 2 -> {
					if (!ready(70) || !StationCodeClient.isReady() || !matches(false, false)) return;
					verify(false, false, "default_overhead"); capture("default-overhead.png");
					originalVersion = door(ROWS.get(0).first()).waistSelection().layoutVersion();
					StationCodeClient.updatePowerSupply(T, LinePowerSupply.THIRD_RAIL); advance();
				}
				case 3 -> {
					if (ticks < 40 || !matches(true, false)) return;
					verify(true, false, "hidden_third_rail_wins_mixed_platform"); capture("mixed-third-rail-front.png");
					server(() -> camera(ROWS.get(0).anchor(1), false)); advance();
				}
				case 4 -> {
					if (!ready(30)) return; capture("alternating-warnings-closeup.png");
					StationCodeClient.updatePowerSupply(O, LinePowerSupply.THIRD_RAIL);
					StationCodeClient.updatePowerSupply(T, LinePowerSupply.OVERHEAD); advance();
				}
				case 5 -> {
					if (ticks < 40 || !matches(true, true)) return; verify(true, true, "other_third_rail_keeps_warning");
					StationCodeClient.updatePowerSupply(O, LinePowerSupply.OVERHEAD); advance();
				}
				case 6 -> {
					if (ticks < 40 || !matches(false, false)) return; verify(false, false, "last_third_rail_removed"); capture("back-to-overhead.png");
					StationCodeClient.updatePowerSupply(T, LinePowerSupply.THIRD_RAIL);
					server(() -> setDoor(ROWS.get(0), 0, false)); advance();
				}
				case 7 -> {
					if (!ready(70)) return;
					Row row = ROWS.get(0);
					if (door(row.anchor(1)).waistSelection().index() != 1) return;
					for (int i = 1; i < 6; i++) check(door(row.anchor(i)).waistSelection().index() == i, "removal_reindexes_" + i);
					check(door(row.anchor(1)).waistSelection().layoutVersion() > originalVersion, "removal_updates_layout_version");
					//? if <1.20 {
					/*
					server(() -> { setDoor(row, 0, true); player().getLevel().setBlockAndUpdate(row.anchor(1).below(), Blocks.REDSTONE_BLOCK.defaultBlockState()); }); advance();
					*/
					//? } else {
					server(() -> { setDoor(row, 0, true); player().serverLevel().setBlockAndUpdate(row.anchor(1).below(), Blocks.REDSTONE_BLOCK.defaultBlockState()); }); advance();
					//? }
				}
				case 8 -> {
					if (!ready(70) || !matches(true, false)) return; verify(true, false, "insertion_restores_order");
					check(door(ROWS.get(0).anchor(1)).getDoorOpenValue() == BlockPSDAPGDoorBase.MAX_OPEN_VALUE, "open_door_keeps_warning");
					capture("open-warning-and-fixed-stickers.png");
					//? if <1.20 {
					/*
					server(() -> { player().getLevel().setBlockAndUpdate(ROWS.get(0).anchor(1).below(), Blocks.STONE.defaultBlockState()); camera(ROWS.get(0).anchor(1), true); }); advance();
					*/
					//? } else {
					server(() -> { player().serverLevel().setBlockAndUpdate(ROWS.get(0).anchor(1).below(), Blocks.STONE.defaultBlockState()); camera(ROWS.get(0).anchor(1), true); }); advance();
					//? }
				}
				case 9 -> {
					if (!ready(50)) return; verify(true, false, "back_side_same_warning"); capture("closed-back.png");
					reload = client.reloadResourcePacks(); advance();
				}
				case 10 -> {
					if (!reload.isDone()) return; reload.join();
					if (client.getOverlay() != null) { settled = 0; return; }
					if (++settled < 30) return; verify(true, false, "resource_reload_keeps_selection"); capture("after-resource-reload.png");
					//? if <1.20 {
					/*
					server(() -> player().teleportTo(player().getLevel(), 1500, 80, 1500, 0, 0)); advance();
					*/
					//? } else {
					server(() -> player().teleportTo(player().serverLevel(), 1500, 80, 1500, 0, 0)); advance();
					//? }
				}
				case 11 -> {
					if (!ready(400)) return;
					server(() -> {
						//? if <1.20 {
						/*
						var level = player().getLevel(); Row row = ROWS.get(0);
						*/
						//? } else {
						var level = player().serverLevel(); Row row = ROWS.get(0);
						//? }
						check(!level.hasChunkAt(row.first()), "actual_server_chunk_unloaded");
						var layout = GuangzhouWaistLayouts.get(level).layout(GuangzhouWaistLayouts.Row.of(P, row.first(), row.facing()));
						check(layout.anchors().size() == 6 && layout.index(row.anchor(1)) == 2, "unloaded_row_retains_saved_indices");
						camera(row.anchor(1), false);
					}); advance();
				}
				case 12 -> {
					if (!ready(100) || !matches(true, false)) return; verify(true, false, "chunk_reload_keeps_order"); capture("after-chunk-reload.png");
					//? if <1.20 {
					/*
					server(() -> { RailwayData.getInstance(player().getLevel()).setDirty(); player().getLevel().getDataStorage().save(); }); advance();
					*/
					//? } else {
					server(() -> { RailwayData.getInstance(player().serverLevel()).setDirty(); player().serverLevel().getDataStorage().save(); }); advance();
					//? }
				}
				case 13 -> {
					if (!ready(20) || written.get() != captures.size()) return;
					//? if <1.19 {
					/*
					client.level.disconnect(); client.clearLevel(new GenericDirtMessageScreen(new net.minecraft.network.chat.TranslatableComponent("menu.savingLevel"))); client.setScreen(new TitleScreen()); advance();
					*/
					//? } else {
					client.level.disconnect(); client.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel"))); client.setScreen(new TitleScreen()); advance();
					//? }
				}
				case 14 -> {
					if (!(client.screen instanceof TitleScreen) || client.getSingleplayerServer() != null) return;
					check(world.startsWith("qa-waist-power-") && Files.isRegularFile(client.gameDirectory.toPath().resolve("saves").resolve(world).resolve("level.dat")), "only_owned_world_reopened");
					//? if <1.19 {
					/*
					client.loadLevel(world); advance();
					*/
					//? } else {
					client.createWorldOpenFlows().loadLevel(new TitleScreen(), world); advance();
					//? }
				}
				case 15 -> {
					if (!inWorld() || ticks < 100 || !matches(true, false)) return; verify(true, false, "actual_world_reopen_keeps_power_and_order"); capture("after-world-reopen.png"); advance();
				}
				case 16 -> {
                //? if <1.20 {
                /*
                    MtrDoorChecks.creative(); check(true, "creative_facilities");
                    server(() -> MtrDoorChecks.place(player())); advance();
                }
                case 17 -> {
                    if (!ready(50)) return;
                    MtrDoorChecks.verify(client.level, true); check(true, "six_styles_placed_and_powered"); capture("six-open.png");
                    server(() -> {
                        var level = player().getLevel();
                        MtrDoorChecks.control(level, 0); MtrDoorChecks.verify(level, true);
                        check(true, "redstone_overrides_mtr_close"); MtrDoorChecks.lock(level, true);
                    }); advance();
                }
                case 18 -> {
                    if (!ready(40)) return;
                    MtrDoorChecks.verify(client.level, false); check(true, "lock_closes_both_leaves"); capture("six-closed.png");
                    server(() -> {
                        var level = player().getLevel(); MtrDoorChecks.lock(level, false);
                        MtrDoorChecks.control(level, BlockPSDAPGDoorBase.MAX_OPEN_VALUE);
                    }); advance();
                }
                case 19 -> {
                    if (!ready(40)) return;
                    MtrDoorChecks.verify(client.level, true); check(true, "mtr_open_synced");
                    server(() -> MtrDoorChecks.control(player().getLevel(), 0)); advance();
                }
                case 20 -> {
                    if (!ready(40)) return;
                    MtrDoorChecks.verify(client.level, false); check(true, "mtr_close_synced");
                */
                //? }
					if (written.get() != captures.size()) return;
					for (String name : captures) { Path file = output.resolve("screenshots").resolve(name); check(Files.isRegularFile(file) && Files.getLastModifiedTime(file).toMillis() >= started, "fresh_" + name); }
					checks.put("screenshots", List.copyOf(captures)); finish(null);
				}
			}
		} catch (Throwable failure) { finish(failure); } finally { inAction = false; }
	}

	private void prepare() {
		//? if <1.20 {
		/*
		var level = player().getLevel();
		*/
		//? } else {
		var level = player().serverLevel();
		//? }
		level.setDefaultSpawnPos(new BlockPos(2000, 80, 2000), 0);
		level.setDayTime(6000); level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
		for (int x = -7; x < 80; x++) for (int z = -8; z < 38; z++) level.setBlock(new BlockPos(x, 79, z), Blocks.STONE.defaultBlockState(), 2);
		var railway = RailwayData.getInstance(level); check(railway.routes.isEmpty(), "fresh_world_has_no_existing_routes");
		addPlatform(railway, P, new BlockPos(-4, 79, 3), new BlockPos(34, 79, 3), RailAngle.E);
		addPlatform(railway, P + 1, new BlockPos(-4, 79, 23), new BlockPos(34, 79, 23), RailAngle.E);
		addPlatform(railway, P + 2, new BlockPos(53, 79, -4), new BlockPos(53, 79, 34), RailAngle.S);
		addPlatform(railway, P + 3, new BlockPos(73, 79, -4), new BlockPos(73, 79, 34), RailAngle.S);
		Route overhead = new Route(O, TransportMode.TRAIN); overhead.name = "接触网|Overhead"; overhead.color = 0x006633;
		Route third = new Route(T, TransportMode.TRAIN); third.name = "第三轨|Third rail"; third.color = overhead.color; third.isHidden = true;
		for (long id : List.of(P, P + 1, P + 2, P + 3)) overhead.platformIds.add(new Route.RoutePlatform(id));
		for (long id : List.of(P, P + 2, P + 3)) third.platformIds.add(new Route.RoutePlatform(id));
		railway.routes.add(overhead); railway.routes.add(third); railway.dataCache.sync(); railway.onPlayerJoin(player());
		for (Row row : ROWS) {
			for (int i = 0; i < 6; i++) setDoor(row, i, true);
			DoorNumbers.get(level).setBatch(List.of(row.anchor(0), row.anchor(1)), List.of("东A", "特99"));
		}
		// Actual strip-only glass between the first two doors; fixed glass must not consume a door index.
		for (int x = 2; x < 5; x++) {
			for (int h = 0; h < 2; h++) level.setBlock(new BlockPos(x, 80 + h, 0), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK.defaultBlockState()
					.setValue(BlockPSDAPGBase.FACING, Direction.NORTH).setValue(IBlock.SIDE_EXTENDED, x == 2 ? EnumSide.LEFT : x == 4 ? EnumSide.RIGHT : EnumSide.MIDDLE)
					.setValue(BlockPSDAPGBase.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), 2);
			level.setBlock(new BlockPos(x, 82, 0), HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK.defaultBlockState().setValue(BlockPSDTop.FACING, Direction.NORTH), 2);
		}
		for (int panels : List.of(1, 2)) for (int i = 0; i < panels; i++) {
			BlockPos lower = new BlockPos(panels == 1 ? 33 : 36 + i, 80, 0);
			EnumSide side = panels == 1 ? EnumSide.SINGLE : i == 0 ? EnumSide.LEFT : EnumSide.RIGHT;
			for (int h = 0; h < 2; h++) level.setBlock(lower.above(h), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK.defaultBlockState()
					.setValue(BlockPSDAPGBase.FACING, Direction.NORTH).setValue(IBlock.SIDE_EXTENDED, side)
					.setValue(BlockPSDAPGBase.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), 2);
			level.setBlock(lower.above(2), HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK.defaultBlockState().setValue(BlockPSDTop.FACING, Direction.NORTH), 2);
		}
		camera(ROWS.get(0).anchor(2), false);
	}
	private static void addPlatform(RailwayData railway, long id, BlockPos start, BlockPos end, RailAngle angle) {
		//? if <1.20 {
		/*
		RailwayData.addRail(MtrTestWorld.rails(railway), railway.platforms, railway.sidings, TransportMode.TRAIN, start, end,
		*/
		//? } else {
		RailwayData.addRail(railway.getRailsMap(), railway.platforms, railway.sidings, TransportMode.TRAIN, start, end,
		//? }
				new Rail(start, angle, end, angle.getOpposite(), RailType.PLATFORM, TransportMode.TRAIN), id);
		//? if <1.20 {
		/*
		RailwayData.addRail(MtrTestWorld.rails(railway), railway.platforms, railway.sidings, TransportMode.TRAIN, end, start,
		*/
		//? } else {
		RailwayData.addRail(railway.getRailsMap(), railway.platforms, railway.sidings, TransportMode.TRAIN, end, start,
		//? }
				new Rail(end, angle.getOpposite(), start, angle, RailType.PLATFORM, TransportMode.TRAIN), 0);
	}
	private static void setDoor(Row row, int i, boolean exists) {
		//? if <1.20 {
		/*
		var level = player().getLevel();
		*/
		//? } else {
		var level = player().serverLevel();
		//? }
		for (int leaf = 0; leaf < 2; leaf++) {
			BlockPos lower = row.anchor(i).relative(row.facing().getClockWise(), leaf);
			for (int h = 0; h < 3; h++) {
				var state = !exists ? Blocks.AIR.defaultBlockState() : h == 2
						? HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK.defaultBlockState().setValue(BlockPSDTop.FACING, row.facing())
						: HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK.defaultBlockState().setValue(BlockPSDAPGDoorBase.FACING, row.facing())
						.setValue(BlockPSDAPGDoorBase.SIDE, leaf == 0 ? EnumSide.LEFT : EnumSide.RIGHT).setValue(BlockPSDAPGDoorBase.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
						.setValue(BlockPSDAPGDoorBase.UNLOCKED, true);
				level.setBlock(lower.above(h), state, 2);
			}
		}
	}
	private boolean matches(boolean third, boolean secondThird) {
		for (Row row : ROWS) for (int i = 0; i < 6; i++) {
			var door = door(row.anchor(i)); if (door == null) return false;
			boolean electrical = row.platform() == P + 1 ? secondThird : third;
			var selection = door.waistSelection();
			if (selection.index() != i + 1 || selection.supply() != (electrical ? LinePowerSupply.THIRD_RAIL : LinePowerSupply.OVERHEAD)) return false;
		} return true;
	}
	private void verify(boolean third, boolean secondThird, String name) {
		check(matches(third, secondThird), name);
		verifyGlass(name);
		for (Row row : ROWS) for (int i = 0; i < 6; i++) {
			boolean electrical = row.platform() == P + 1 ? secondThird : third;
			var artwork = !electrical ? GuangzhouDoorWaist.Artwork.GAP : i % 2 == 0 ? GuangzhouDoorWaist.Artwork.EQUIPMENT_LIVE : GuangzhouDoorWaist.Artwork.RAIL_LIVE;
			for (int leaf = 0; leaf < 2; leaf++) for (int h = 0; h < 2; h++) {
				var door = door(row.anchor(i).relative(row.facing().getClockWise(), leaf).above(h));
				check(door.waistSelection().index() == i + 1 && GuangzhouDoorWaistRenderer.styleFor(door).artwork() == artwork, name + "_pair_" + row.first().toShortString() + "_" + i + "_" + leaf + "_" + h);
			}
		}
	}
	private void verifyGlass(String name) {
		try {
			var geometry = GuangzhouGlassWaistRenderer.class.getDeclaredMethod("geometry", Level.class, BlockPos.class, Direction.class, net.minecraft.world.level.block.state.BlockState.class);
			geometry.setAccessible(true);
			for (int panels : List.of(1, 2, 3)) for (int i = 0; i < panels; i++) {
				BlockPos pos = new BlockPos((panels == 1 ? 33 : panels == 2 ? 36 : 2) + i, 80, 0);
				var level = Minecraft.getInstance().level;
				DoorWaistGeometry actual = (DoorWaistGeometry) geometry.invoke(null, level, pos, Direction.NORTH, level.getBlockState(pos));
				check(!actual.quads().isEmpty(), name + "_glass_visible_" + panels + "_" + i);
				boolean fullArtwork = actual.quads().stream().anyMatch(q -> q.vertices().stream().map(DoorWaistGeometry.Vertex::u).distinct().count() > 1);
				check(fullArtwork == (panels >= 3), name + "_glass_correct_short_long_uv_" + panels + "_" + i);
			}
		} catch (ReflectiveOperationException failure) { throw new AssertionError("Glass renderer check failed", failure); }
	}
	private static GuangzhouPsdDoorBlockEntity door(BlockPos pos) {
		return Minecraft.getInstance().level.getBlockEntity(pos) instanceof GuangzhouPsdDoorBlockEntity door ? door : null;
	}
	private static void camera(BlockPos pos, boolean back) {
		//? if <1.20 {
		/*
		player().teleportTo(player().getLevel(), pos.getX() + 1, 80, back ? 6 : -5, back ? 180 : 0, 7);
		*/
		//? } else {
		player().teleportTo(player().serverLevel(), pos.getX() + 1, 80, back ? 6 : -5, back ? 180 : 0, 7);
		//? }
	}
	private static ServerPlayer player() { Minecraft client = Minecraft.getInstance(); return client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID()); }
	private boolean inWorld() { var client = Minecraft.getInstance(); return client.player != null && client.level != null && client.screen == null; }
	//? if <1.20 {
	/*
	private void server(Runnable action) { pending = CompletableFuture.runAsync(() -> { action.run(); actionTick = player().getLevel().getGameTime(); }, Minecraft.getInstance().getSingleplayerServer()); }
	private boolean ready(int delay) { if (!pending.isDone()) return false; pending.join(); return ticks >= delay && player().getLevel().getGameTime() - actionTick >= delay; }
	*/
	//? } else {
	private void server(Runnable action) { pending = CompletableFuture.runAsync(() -> { action.run(); actionTick = player().serverLevel().getGameTime(); }, Minecraft.getInstance().getSingleplayerServer()); }
	private boolean ready(int delay) { if (!pending.isDone()) return false; pending.join(); return ticks >= delay && player().serverLevel().getGameTime() - actionTick >= delay; }
	//? }
	private void capture(String name) throws Exception { Files.createDirectories(output); captures.add(name); Screenshot.grab(output.toFile(), name, Minecraft.getInstance().getMainRenderTarget(), ignored -> written.incrementAndGet()); }
	private void check(boolean valid, String name) { if (!valid) throw new AssertionError(name); checks.put(name, true); }
	private void advance() throws Exception { stage++; ticks = 0; checks.put("success", false); checks.put("stage", stage); write(); }
	private void write() throws Exception {
		String json; synchronized (checks) { json = new GsonBuilder().setPrettyPrinting().create().toJson(checks); }
		Files.createDirectories(output); Files.writeString(output.resolve("report.json"), json);
	}
	private void finish(Throwable failure) {
		finished = true; checks.put("success", failure == null); checks.put("stage", stage);
		if (failure != null) { checks.put("error", failure.toString()); failure.printStackTrace(); }
		try { write(); } catch (Exception error) { error.printStackTrace(); }
		System.out.println("GUANGZHOU_WAIST_POWER_CHECKS " + (failure == null ? "PASSED" : "FAILED")); Minecraft.getInstance().stop();
	}
}
