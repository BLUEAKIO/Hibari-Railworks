package dev.hibari.testing;

import com.google.gson.GsonBuilder;
import dev.hibari.client.network.DoorLampClient;
import dev.hibari.client.render.PsdRouteVisibility;
import dev.hibari.door.HoshinoApgDoorBlock;
import dev.hibari.door.HoshinoApgGlassBlock;
import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.RedstoneDoorBlockEntity;
import dev.hibari.door.lamp.DoorLampRules;
import dev.hibari.door.lamp.HoshinoLampGroupAdapter;
import dev.hibari.door.lamp.YmtrPlatformTrainAdapter;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import mtr.client.ClientData;
import mtr.data.Platform;
import mtr.data.Depot;
import mtr.data.Rail;
import mtr.data.RailAngle;
import mtr.data.RailType;
import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.Siding;
import mtr.data.Station;
import mtr.data.TrainServer;
import mtr.data.TrainType;
import mtr.data.TransportMode;
import mtr.path.PathData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Optional in-game fixture: real block entities, YMTR train objects and production network/renderer.
 * Train telemetry is controlled for repeatable boundaries; this is not an automatic-driving acceptance test. */
public final class HoshinoLampRuntimeChecks {
	private static final long PLATFORM = 9001;
	private static final BlockPos A = new BlockPos(0, 80, 0), B = new BlockPos(4, 80, 0), C = new BlockPos(8, 80, 0);
	// Mirror A and B on two different tracks of one shared cabinet. Only the renderer subscribes these pairs.
	private static final BlockPos APG_A = A.west(4), APG_B = A.west(7);
	private static final BlockPos START = new BlockPos(-20, 79, 3), END = new BlockPos(100, 79, 3);
	private final Path output;
	private final Map<String, Object> checks = java.util.Collections.synchronizedMap(new LinkedHashMap<>());
	private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);
	private CompletableFuture<Void> reload;
	private ProgramTrain train;
	private Siding siding;
	private Set<TrainServer> fixtureTrains;
	private int stage, ticks, totalTicks, textureCount;
	private volatile long serverActionTick;
	private boolean finished;
	public HoshinoLampRuntimeChecks(Path output) { this.output = output; }

	public void tick() {
		if (finished) return;
		Minecraft client = Minecraft.getInstance();
		try {
			if (++totalTicks > 12000) throw new AssertionError("Lamp checks timed out at stage " + stage);
			ticks++;
			if (stage > 1 && ticks > 500) throw new AssertionError("Lamp checks stalled at stage " + stage);
			if (stage > 2 && client.level != null) for (BlockPos anchor : List.of(A, B, C)) DoorLampClient.meaning(client.level, anchor);
			switch (stage) {
				case 0 -> {
					if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen screen) { screen.onClose(); return; }
					if (!(client.screen instanceof TitleScreen)) return;
					client.options.pauseOnLostFocus = false; client.options.hideGui = true;
					String world = "qa-hoshino-lamps-" + System.currentTimeMillis();
					checks.put("world", world); checks.put("telemetry", "controlled YMTR TrainServer fixture");
					client.createWorldOpenFlows().createFreshLevel(world,
							new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
							new WorldOptions(12345L, false, false), registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
									.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
					advance();
				}
				case 1 -> { if (client.player != null && client.level != null && client.screen == null) { server(this::prepare); advance(); } }
				case 2 -> {
					if (!ready(65)) return;
					capture("hoshino-lamps-no-route.png");
					clientDisplay();
					server(() -> {
						ServerLevel level = player().serverLevel();
						DoorLampRules.Eligibility actual = HoshinoLampGroupAdapter.control(level, B);
						check(actual == DoorLampRules.Eligibility.REDSTONE, "real_redstone_ticker_owns_pair_actual_" + actual);
						for (BlockPos lower : List.of(B, B.west())) for (int height = 0; height < 2; height++) {
							HoshinoPsdDoorBlockEntity entity = (HoshinoPsdDoorBlockEntity) level.getBlockEntity(lower.above(height));
							check(entity.isOpenedByRedstone(), "redstone_owns_leaf_" + lower.getX() + "_height_" + height);
						}
					}); advance();
				}
				case 3 -> {
					if (!ready(70) || client.level.getGameTime() % 20 < 3 || client.level.getGameTime() % 20 > 7) return;
					expect(APG_A, DoorLampRules.Meaning.TRAIN_WARNING, "closed_apg_subscribed_by_renderer");
					expect(APG_B, DoorLampRules.Meaning.OPEN, "apg_shared_cabinet_redstone");
					expect(A, DoorLampRules.Meaning.TRAIN_WARNING, "stopping_approach");
					check(DoorLampClient.lit(client.level, APG_A) && DoorLampClient.lit(client.level, A), "apg_psd_warning_same_on_phase");
					check(HoshinoLampGroupAdapter.control(client.level, B) == DoorLampRules.Eligibility.REDSTONE, "redstone_ownership_synced_to_client");
					expect(B, DoorLampRules.Meaning.OPEN, "redstone_pair_open_not_train_warning");
					expect(C, DoorLampRules.Meaning.OFF, "single_upper_lock_excludes_pair");
					HoshinoPsdDoorBlockEntity door = (HoshinoPsdDoorBlockEntity) client.level.getBlockEntity(B);
					check(DoorLampClient.open(door) == DoorLampClient.open(door), "animation_sample_shared_in_frame");
					textureCount = textureCount(); check(textureCount > 0, "sign_is_actually_rendered");
					capture("hoshino-lamps-on.png"); advance();
				}
				case 4 -> {
					if (ticks < 5 || client.level.getGameTime() % 20 < 13 || client.level.getGameTime() % 20 > 17) return;
					check(!DoorLampClient.lit(client.level, A) && DoorLampClient.lit(client.level, B), "station_off_phase_redstone_steady");
					check(!DoorLampClient.lit(client.level, APG_A) && DoorLampClient.lit(client.level, APG_B), "apg_shared_cabinet_off_and_steady");
					check(textureCount() == textureCount, "blink_does_not_rebuild_sign_texture"); capture("hoshino-lamps-off.png");
					server(() -> ignoreRedstone(B, true)); move(40);
				}
				case 40 -> {
					if (!ready(60)) return;
					expect(B, DoorLampRules.Meaning.TRAIN_WARNING, "ignored_power_allows_train_warning");
					expect(APG_B, DoorLampRules.Meaning.OPEN, "neighbor_still_powered");
					server(() -> { ignoreRedstone(B, false); ignoreRedstone(APG_B, true); }); advance();
				}
				case 41 -> {
					if (!ready(60)) return;
					expect(B, DoorLampRules.Meaning.OPEN, "restored_while_powered");
					expect(APG_B, DoorLampRules.Meaning.TRAIN_WARNING, "apg_ignores_power");
					expect(APG_A, DoorLampRules.Meaning.TRAIN_WARNING, "shared_cabinet_independent");
					server(() -> { ignoreRedstone(APG_B, false); lock(B, true); power(C, true); }); move(5);
				}
				case 5 -> {
					if (!ready(70)) return;
					expect(A, DoorLampRules.Meaning.TRAIN_WARNING, "other_group_keeps_warning");
					expect(B, DoorLampRules.Meaning.OFF, "lock_overrides_existing_redstone");
					expect(APG_B, DoorLampRules.Meaning.OFF, "apg_lock_overrides_existing_redstone");
					expect(C, DoorLampRules.Meaning.OFF, "locked_powered_pair_ignores_warning");
					server(() -> lock(A, true)); move(50);
				}
				case 50 -> {
					if (!ready(60)) return; all(DoorLampRules.Meaning.OFF, "every_group_excluded");
					server(() -> train.position(220, 0, true)); move(51);
				}
				case 51 -> {
					if (!ready(20)) return; server(() -> lock(A, false)); move(52);
				}
				case 52 -> {
					if (!ready(20)) return; expect(A, DoorLampRules.Meaning.OFF, "station_updates_while_all_excluded_no_replay");
					server(() -> { train.usePath(true, false, false); train.position(80, 1, false); lock(B, false); power(C, false); });
					move(6);
				}
				case 6 -> {
					if (!ready(70)) return;
					expect(B, DoorLampRules.Meaning.OPEN, "unlock_with_power_still_excluded");
					expect(APG_B, DoorLampRules.Meaning.OPEN, "apg_unlock_with_power_still_excluded");
					expect(C, DoorLampRules.Meaning.OFF, "unpower_with_lock_still_excluded");
					server(() -> lock(C, false)); advance();
				}
				case 7 -> {
					if (!ready(20)) return;
					expect(C, DoorLampRules.Meaning.TRAIN_WARNING, "all_exclusions_removed_rejoins_current_warning");
					check(DoorLampClient.lit(client.level, A) == DoorLampClient.lit(client.level, C), "rejoin_preserves_station_phase");
					server(() -> { power(B, false); train.position(220, 0, true); }); advance();
				}
				case 8 -> {
					if (!ready(70)) return; all(DoorLampRules.Meaning.OFF, "stop_without_opening");
					server(() -> train.position(240, 0.5F, false)); advance();
				}
				case 9 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.OFF, "normal_departure_does_not_retrigger");
					server(() -> { train.usePath(false, false, false); train.position(90, 1, false); }); advance();
				}
				case 10 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.TRAIN_WARNING, "passing_id_zero_rail_match");
					server(() -> train.position(230, 0, false)); advance();
				}
				case 11 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.TRAIN_WARNING, "passing_emergency_stop_tail_still_inside");
					server(() -> train.position(220 + train.length() + 1, 1, false)); advance();
				}
				case 12 -> {
					if (!ready(15)) return; all(DoorLampRules.Meaning.TRAIN_WARNING, "tail_clearance_margin");
					server(() -> train.position(220 + train.length() + 4, 1, false)); advance();
				}
				case 13 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.OFF, "whole_train_cleared");
					server(() -> { train.usePath(false, true, false); train.position(90, 1, false); }); advance();
				}
				case 14 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.OFF, "independent_neighbour_track_ignored");
					server(() -> {
						train.usePath(false, false, false); train.position(160, 0, false);
						ProgramTrain second = new ProgramTrain(2); second.position(220, 0, true); fixtureTrains.add(second);
					}); advance();
				}
				case 15 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.TRAIN_WARNING, "stopped_train_cannot_clear_other_passing_train");
					server(() -> fixtureTrains.remove(train)); advance();
				}
				case 16 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.OFF, "deleted_passing_train_removed");
					server(() -> { fixtureTrains.clear(); train = new ProgramTrain(3); train.usePath(false, false, true); train.position(150, 1, false); fixtureTrains.add(train); }); advance();
				}
				case 17 -> {
					if (!ready(20)) return; all(DoorLampRules.Meaning.TRAIN_WARNING, "reverse_direction_platform_rail");
					reload = client.reloadResourcePacks(); advance();
				}
				case 18 -> {
					if (!reload.isDone() || ticks < 30) return; reload.join();
					all(DoorLampRules.Meaning.TRAIN_WARNING, "resource_reload_preserves_current_warning");
					server(() -> {
						ServerLevel level = player().serverLevel(); RailwayData railway = RailwayData.getInstance(level);
						var adapter = new HoshinoLampGroupAdapter();
						// Suppress neighbour shape updates to simulate an incomplete pair without dismantling both leaves.
						level.setBlock(APG_A.west().above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
						var partial = adapter.read(level, railway, APG_A);
						check(partial != null && partial.eligibility() == DoorLampRules.Eligibility.UNKNOWN, "missing_apg_upper_excludes_pair");
						level.removeBlock(APG_B.west().above(), false);
						check(adapter.read(level, railway, APG_B) == null, "removed_apg_pair_dropped");
						level.setBlock(C.above(2), Blocks.AIR.defaultBlockState(), 2);
						check(adapter.read(level, railway, C).eligibility() == DoorLampRules.Eligibility.UNKNOWN, "missing_cap_unknown_eligibility");
						level.setBlock(new BlockPos(16, 80, 0), HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK.defaultBlockState(), 2);
						check(adapter.read(level, railway, new BlockPos(16, 80, 0)) == null, "tokyu_not_registered_for_warnings");
						check(adapter.read(level, railway, new BlockPos(1000000, 80, 1000000)) == null, "unloaded_query_does_not_load_chunk");
						check(!level.hasChunkAt(new BlockPos(1000000, 80, 1000000)), "query_keeps_chunk_unloaded");
					}); advance();
				}
				case 19 -> { if (ready(20)) finish(null); }
				default -> throw new AssertionError("Unknown lamp check stage");
			}
		} catch (Throwable error) { finish(error); }
	}

	private void prepare() throws Exception {
		ServerPlayer player = player(); ServerLevel level = player.serverLevel();
		player.teleportTo(level, 0, 80, -9, 0, 2);
		for (int x = -11; x <= 18; x++) for (int z = -11; z <= 4; z++) level.setBlock(new BlockPos(x, 79, z), Blocks.STONE.defaultBlockState(), 2);
		for (BlockPos anchor : List.of(A, B, C, APG_A, APG_B)) for (int leaf = 0; leaf < 2; leaf++) {
			boolean apg = anchor.equals(APG_A) || anchor.equals(APG_B);
			var door = apg ? HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK.defaultBlockState()
					.setValue(HoshinoApgDoorBlock.REAR_TRACK, anchor.equals(APG_B))
					: HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK.defaultBlockState();
			BlockPos lower = anchor.west(leaf);
			for (int h = 0; h < 2; h++) level.setBlock(lower.above(h), door
					.setValue(BlockPSDAPGDoorBase.FACING, Direction.SOUTH).setValue(BlockPSDAPGDoorBase.SIDE, leaf == 0 ? EnumSide.LEFT : EnumSide.RIGHT)
					.setValue(BlockPSDAPGDoorBase.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER).setValue(BlockPSDAPGDoorBase.UNLOCKED, true), 2);
			if (!apg) level.setBlock(lower.above(2), HibariRailworksFacilities.HOSHINO_PSD_TOP_BLOCK.defaultBlockState().setValue(BlockPSDTop.FACING, Direction.SOUTH), 2);
		}
		cabinet(level, APG_A.east(), EnumSide.LEFT);
		cabinet(level, APG_A.west(2), EnumSide.MIDDLE);
		cabinet(level, APG_B.west(2), EnumSide.RIGHT);
		RailwayData railway = RailwayData.getInstance(level);
		Platform platform = platform(); railway.platforms.add(platform); railway.dataCache.platformIdMap.put(PLATFORM, platform);
		siding = new Siding(9100, TransportMode.TRAIN, new BlockPos(0, 79, 500), new BlockPos(120, 79, 500), 120) {
			@Override public void setSidingData(Level world, Depot depot, Map<BlockPos, Map<BlockPos, Rail>> rails) {
				// Keep the fixture's telemetry instead of YMTR removing trains from an unassigned siding.
				// Its private depot stays null, so the base simulation does not drive these controlled trains.
			}
		};
		fixtureTrains = trainFixture(siding);
		train = new ProgramTrain(1); train.position(80, 1, false); fixtureTrains.add(train); railway.sidings.add(siding);
		verifyTrainAdapter(railway);
		power(B, true); lock(C, true);
		check(HoshinoLampGroupAdapter.control(level, C) == DoorLampRules.Eligibility.LOCKED, "upper_part_lock_read_on_server");
	}
	private static void cabinet(ServerLevel level, BlockPos pos, EnumSide side) {
		for (int h = 0; h < 2; h++) level.setBlock(pos.above(h), HibariRailworksFacilities.HOSHINO_APG_GLASS_BLOCK.defaultBlockState()
				.setValue(HoshinoApgGlassBlock.FACING, Direction.SOUTH).setValue(HoshinoApgGlassBlock.SIDE_EXTENDED, side)
				.setValue(HoshinoApgGlassBlock.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), 2);
	}
	@SuppressWarnings("unchecked")
	private static Set<TrainServer> trainFixture(Siding siding) throws Exception {
		// Test-only injection into the native table: Forge exposes an unmodifiable view.
		// Production detection still reads the real getTrains() API and never mutates it.
		var field = Siding.class.getDeclaredField("trains"); field.setAccessible(true);
		return (Set<TrainServer>) field.get(siding);
	}
	private void verifyTrainAdapter(RailwayData railway) {
		YmtrPlatformTrainAdapter detector = new YmtrPlatformTrainAdapter();
		train.usePath(false, false, false); train.path.get(1).dwellTime = 1; train.manual(true); train.position(220, 0, true);
		var observations = detector.collect(railway, Set.of(PLATFORM), 0);
		check(!observations.isEmpty() && observations.stream().noneMatch(o -> o.plannedStop() || o.stoppedAtPlatform()),
				"reversal_dwell_without_platform_id_is_not_scheduled_stop");
		train.usePath(true, false, false); train.position(219.5, 0, true);
		check(detector.collect(railway, Set.of(PLATFORM), 2).stream().anyMatch(o -> o.plannedStop() && o.stoppedAtPlatform()),
				"manual_stop_within_one_block");
		train.position(218.9, 0, true);
		check(detector.collect(railway, Set.of(PLATFORM), 4).stream().noneMatch(o -> o.stoppedAtPlatform()), "manual_stop_outside_tolerance");
		train.manual(false); train.usePath(true, false, false); train.position(80, 1, false);
	}
	private void clientDisplay() {
		Platform platform = platform(); ClientData.PLATFORMS.add(platform);
		Platform end = new Platform(9004, TransportMode.TRAIN, END.east(300), END.east(400)); ClientData.PLATFORMS.add(end);
		Station station = new Station(9002); station.name = "门灯验收|Lamp checks";
		Station terminal = new Station(9003); terminal.name = "终点|Terminal";
		Route route = new Route(9005, TransportMode.TRAIN); route.name = "测试|Test"; route.color = 0x003E87;
		route.platformIds.add(new Route.RoutePlatform(PLATFORM)); route.platformIds.add(new Route.RoutePlatform(9004)); ClientData.ROUTES.add(route);
		ClientData.DATA_CACHE.sync();
		ClientData.DATA_CACHE.platformIdToStation.put(PLATFORM, station); ClientData.DATA_CACHE.platformIdToStation.put(9004L, terminal);
		PsdRouteVisibility.invalidate();
	}
	private static Platform platform() { Platform platform = new Platform(PLATFORM, TransportMode.TRAIN, START, END); platform.name = "01"; return platform; }
	private static List<BlockPos> counterparts(BlockPos anchor) {
		if (anchor.equals(A)) return List.of(A, APG_A);
		if (anchor.equals(B)) return List.of(B, APG_B);
		return List.of(anchor);
	}
	private void ignoreRedstone(BlockPos anchor, boolean ignore) {
		ServerLevel level = player().serverLevel();
		var first = (RedstoneDoorBlockEntity) level.getBlockEntity(anchor);
		first.setSettings(first.settings().withIgnoreRedstone(ignore));
		for (BlockPos lower : List.of(anchor, anchor.west())) for (int height = 0; height < 2; height++) {
			var part = (RedstoneDoorBlockEntity) level.getBlockEntity(lower.above(height));
			check(part.isOpenedByRedstone() != ignore, "redstone_switch_" + ignore + "_" + part.getBlockPos());
		}
	}
	private void power(BlockPos anchor, boolean on) {
		for (BlockPos pos : counterparts(anchor)) player().serverLevel().setBlockAndUpdate(pos.south(),
				(on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
	}
	private void lock(BlockPos anchor, boolean locked) {
		ServerLevel level = player().serverLevel();
		for (BlockPos pair : counterparts(anchor)) {
			BlockPos pos = pair.west().above();
			level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(BlockPSDAPGDoorBase.UNLOCKED, !locked));
		}
	}
	private void expect(BlockPos anchor, DoorLampRules.Meaning expected, String name) {
		DoorLampRules.Meaning actual = DoorLampClient.meaning(Minecraft.getInstance().level, anchor);
		check(actual == expected, name + "_" + anchor.getX() + "_expected_" + expected + "_actual_" + actual);
	}
	private void all(DoorLampRules.Meaning expected, String name) { for (BlockPos anchor : List.of(A, B, C, APG_A, APG_B)) expect(anchor, expected, name); }
	private static int textureCount() throws Exception {
		var field = Class.forName("dev.hibari.client.render.HoshinoPsdSignTextureCache").getDeclaredField("TEXTURES");
		field.setAccessible(true);
		Object cache = field.get(null);
		var textures = cache.getClass().getDeclaredField("textures");
		textures.setAccessible(true);
		return ((Map<?, ?>) textures.get(cache)).size();
	}
	private void capture(String name) throws Exception { Files.createDirectories(output); Screenshot.grab(output.toFile(), name, Minecraft.getInstance().getMainRenderTarget(), ignored -> {}); }
	private static ServerPlayer player() { Minecraft client = Minecraft.getInstance(); return client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID()); }
	private void advance() throws Exception { move(stage + 1); }
	private void move(int next) throws Exception {
		stage = next; ticks = 0; checks.put("success", false); checks.put("stage", stage); writeReport();
		System.out.println("HOSHINO_LAMP_RUNTIME_STAGE " + stage);
	}
	private void server(Checked action) {
		pending = CompletableFuture.runAsync(() -> {
			try { action.run(); serverActionTick = player().serverLevel().getGameTime(); }
			catch (Exception e) { throw new RuntimeException(e); }
		}, Minecraft.getInstance().getSingleplayerServer());
	}
	private boolean ready(int delay) {
		if (!pending.isDone()) return false;
		pending.join();
		// Client ticks can run ahead while the integrated server is busy starting chunks.
		return ticks >= delay && player().serverLevel().getGameTime() - serverActionTick >= delay;
	}
	private void check(boolean condition, String name) { if (!condition) throw new AssertionError(name); checks.put(name, true); }
	private void finish(Throwable failure) {
		finished = true; checks.put("success", failure == null); checks.put("stage", stage);
		if (failure != null) {
			checks.put("error", failure.toString()); failure.printStackTrace();
			try { capture("hoshino-lamps-failed-stage-" + stage + ".png"); } catch (Exception error) { error.printStackTrace(); }
		}
		try { writeReport(); }
		catch (Exception error) { error.printStackTrace(); }
		System.out.println("HOSHINO_LAMP_RUNTIME_CHECKS " + (failure == null ? "PASSED" : "FAILED")); Minecraft.getInstance().stop();
	}
	private void writeReport() throws Exception {
		Files.createDirectories(output);
		synchronized (checks) { Files.writeString(output.resolve("report.json"), new GsonBuilder().setPrettyPrinting().create().toJson(checks)); }
	}
	@FunctionalInterface private interface Checked { void run() throws Exception; }

	private static final class ProgramTrain extends TrainServer {
		ProgramTrain(long id) {
			super(9200 + id, 9100, 120, "sp1900", TrainType.SP1900.baseTrainType, 4, List.of(), List.of(), 0, 0, 0.001F, List.of(), false, 120, 0);
			usePath(true, false, false);
		}
		void usePath(boolean stopping, boolean neighbour, boolean reverse) {
			BlockPos start = reverse ? END : START, end = reverse ? START : END;
			if (neighbour) { start = start.south(12); end = end.south(12); }
			RailAngle angle = reverse ? RailAngle.W : RailAngle.E;
			BlockPos before = start.relative(reverse ? Direction.EAST : Direction.WEST, 100);
			BlockPos after = end.relative(reverse ? Direction.WEST : Direction.EAST, 300);
			path = new ArrayList<>(List.of(
					segment(before, start, angle, RailType.WOODEN, 0, 0),
					segment(start, end, angle, RailType.PLATFORM, stopping ? PLATFORM : 0, stopping ? 20 : 0),
					segment(end, after, angle, RailType.WOODEN, 0, 0)));
			path.get(1).stopWithoutOpeningDoors = stopping; distances = List.of(100D, 220D, 520D);
		}
		private static PathData segment(BlockPos start, BlockPos end, RailAngle angle, RailType type, long id, int dwell) {
			return new PathData(new Rail(start, angle, end, angle.getOpposite(), type, TransportMode.TRAIN), id, dwell, start, end, 0);
		}
		void position(double head, float speed, boolean atStop) {
			railProgress = head; this.speed = speed; isOnRoute = true; nextStoppingIndex = atStop || head <= 220 && path.get(1).dwellTime > 0 ? 1 : 2;
		}
		double length() { return (double) trainCars * spacing; }
		void manual(boolean manual) { isCurrentlyManual = manual; }
	}
}
