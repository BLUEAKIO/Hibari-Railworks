package dev.hibari.testing;

import com.google.gson.GsonBuilder;
import dev.hibari.client.render.GuangzhouGlassWaistRenderer;
import dev.hibari.client.render.PsdRouteVisibility;
import dev.hibari.door.GuangzhouPsdTopBlockEntity;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.waist.DoorWaistGeometry;
import mtr.block.BlockPSDAPGBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.block.IBlock.EnumSide;
import mtr.client.ClientData;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;
import mtr.data.TransportMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Tuple;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/** Isolated in-game comparison of colour-strip-only covers and their ordinary adaptive glass waists.
 * Uses controlled client display data, real world blocks and the production block-entity renderer. */
public final class GuangzhouGlassWaistRuntimeChecks {
	private record Run(int panels, boolean stripOnly, BlockPos first) {
		String name() { return (stripOnly ? "strip" : "ordinary") + "-" + panels; }
		Block block() { return stripOnly ? HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK
				: HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK; }
	}
	private static final long PLATFORM = 97001, NEXT = 97002, ROUTE = 97003;
	private final List<Run> runs = new ArrayList<>();
	private final List<String> captures = new ArrayList<>();
	private final Map<String, Object> checks = new LinkedHashMap<>();
	private final Path output;
	private final long startedAt = System.currentTimeMillis();
	private final AtomicInteger screenshotsWritten = new AtomicInteger();
	private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null), reload;
	private volatile long actionTick;
	private int stage, ticks, totalTicks, view, reloadSettledTicks, coverSettledTicks;
	private boolean finished;

	public GuangzhouGlassWaistRuntimeChecks(Path output) {
		this.output = output;
		int x = 0;
		for (int panels : new int[]{1, 2, 3, 5}) for (boolean strip : new boolean[]{false, true}) {
			runs.add(new Run(panels, strip, new BlockPos(x, 80, 0))); x += panels + 5;
		}
		checks.put("scope", "real blocks, controlled YMTR client station/route display data; no user save opened");
	}

	public void tick() {
		if (finished) return;
		Minecraft client = Minecraft.getInstance();
		try {
			ticks++;
			if (++totalTicks > 16000 || stage > 1 && ticks > 1600) throw new AssertionError("Glass waist timeout at " + stage);
			switch (stage) {
				case 0 -> {
					if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen screen) { screen.onClose(); return; }
					if (!(client.screen instanceof TitleScreen)) return;
					client.options.pauseOnLostFocus = false; client.options.hideGui = true;
					client.options.renderDistance().set(4); client.options.simulationDistance().set(5); client.options.fov().set(60);
					String world = "qa-guangzhou-glass-" + startedAt; checks.put("world", world);
					checks.put("game_directory", client.gameDirectory.getAbsolutePath());
					client.createWorldOpenFlows().createFreshLevel(world,
							new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
							new WorldOptions(12345L, false, false), registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
									.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
					advance(1);
				}
				case 1 -> {
					if (client.player == null || client.level == null || client.screen != null) return;
					server(this::prepare); advance(2);
				}
				case 2 -> {
					if (!ready(50)) return;
					seedDisplay(); server(() -> camera(runs.get(0), false)); advance(3);
				}
				case 3 -> {
					if (!ready(50) || client.getOverlay() != null) return;
					verifyGeometry();
					Run run = runs.get(view % runs.size()); boolean back = view >= runs.size();
					if (ticks % 100 == 0) {
						diagnostics();
						if (view == 0 && !captures.contains("glass-initial-diagnostic.png")) capture("glass-initial-diagnostic.png");
						if (!PsdRouteVisibility.hasRoute(PLATFORM) || ClientData.DATA_CACHE.platformIdToStation.get(PLATFORM) == null) seedDisplay();
					}
					if (!back && !displayRendered(run)) { coverSettledTicks = 0; return; }
					if (!back && ++coverSettledTicks < 5) return;
					capture("glass-" + run.name() + (back ? "-back" : "-front") + ".png");
					if (++view < runs.size() * 2) {
						server(() -> camera(runs.get(view % runs.size()), view >= runs.size())); ticks = 0; coverSettledTicks = 0;
					} else { reload = client.reloadResourcePacks(); advance(4); }
				}
				case 4 -> {
					if (!reload.isDone()) return; reload.join();
					if (client.getOverlay() != null) { reloadSettledTicks = 0; return; }
					if (++reloadSettledTicks < 30) return;
					seedDisplay(); server(() -> camera(runs.get(5), false)); advance(5);
				}
				case 5 -> {
					if (!ready(60) || !displayRendered(runs.get(5))) return;
					verifyGeometry(); capture("glass-strip-3-after-reload.png");
					check(true, "resource_reload_restores_glass_geometry_and_cover_textures");
					ClientData.ROUTES.clear(); ClientData.DATA_CACHE.sync(); PsdRouteVisibility.invalidate(); advance(6);
				}
				case 6 -> {
					if (ticks < 60) return;
					check(!PsdRouteVisibility.hasRoute(PLATFORM), "no_route_hides_dynamic_cover");
					verifyGeometry(); capture("glass-strip-3-without-route.png"); advance(7);
				}
				case 7 -> {
					if (screenshotsWritten.get() < captures.size()) return;
					for (String name : captures) {
						Path path = output.resolve("screenshots").resolve(name);
						check(Files.isRegularFile(path) && Files.size(path) > 0 && Files.getLastModifiedTime(path).toMillis() >= startedAt, "fresh_" + name);
					}
					checks.put("screenshots", List.copyOf(captures)); finish(null);
				}
				default -> throw new AssertionError("Unknown glass stage " + stage);
			}
		} catch (Throwable failure) { finish(failure); }
	}

	private void prepare() {
		var level = player().serverLevel();
		level.setDayTime(6000); level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
		for (int x = -5; x <= 66; x++) for (int z = -7; z <= 8; z++) level.setBlock(new BlockPos(x, 79, z), Blocks.STONE.defaultBlockState(), 2);
		for (Run run : runs) for (int i = 0; i < run.panels(); i++) {
			EnumSide side = run.panels() == 1 ? EnumSide.SINGLE : i == 0 ? EnumSide.RIGHT : i == run.panels() - 1 ? EnumSide.LEFT : EnumSide.MIDDLE;
			BlockPos lower = run.first().east(i);
			for (int h = 0; h < 2; h++) level.setBlock(lower.above(h), run.block().defaultBlockState()
					.setValue(BlockPSDAPGBase.FACING, Direction.SOUTH).setValue(IBlock.SIDE_EXTENDED, side)
					.setValue(BlockPSDAPGBase.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), 2);
			level.setBlock(lower.above(2), HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK.defaultBlockState()
					.setValue(BlockPSDTop.FACING, Direction.SOUTH).setValue(IBlock.SIDE_EXTENDED, side), 2);
		}
		camera(runs.get(0), false);
	}

	private void seedDisplay() {
		Platform platform = new Platform(PLATFORM, TransportMode.TRAIN, new BlockPos(-5, 79, 3), new BlockPos(70, 79, 3)); platform.name = "01";
		Platform end = new Platform(NEXT, TransportMode.TRAIN, new BlockPos(200, 79, 3), new BlockPos(250, 79, 3)); end.name = "02";
		Station station = new Station(97004); station.name = "腰线验收|Waist checks";
		Station terminal = new Station(97005); terminal.name = "验收终点|Test terminal";
		Route route = new Route(ROUTE, TransportMode.TRAIN); route.name = "验收线|Test Line"; route.color = 0xC00000;
		route.platformIds.add(new Route.RoutePlatform(PLATFORM)); route.platformIds.add(new Route.RoutePlatform(NEXT));
		station.corner1 = new Tuple<>(-20, -10); station.corner2 = new Tuple<>(80, 10);
		terminal.corner1 = new Tuple<>(190, -10); terminal.corner2 = new Tuple<>(260, 10);
		ClientData.STATIONS.removeIf(s -> s.id == station.id || s.id == terminal.id);
		ClientData.STATIONS.add(station); ClientData.STATIONS.add(terminal);
		ClientData.PLATFORMS.removeIf(p -> p.id == PLATFORM || p.id == NEXT); ClientData.ROUTES.removeIf(r -> r.id == ROUTE);
		ClientData.PLATFORMS.add(platform); ClientData.PLATFORMS.add(end); ClientData.ROUTES.add(route);
		ClientData.DATA_CACHE.sync(); ClientData.DATA_CACHE.platformIdToStation.put(PLATFORM, station); ClientData.DATA_CACHE.platformIdToStation.put(NEXT, terminal);
		for (Run run : runs) for (int i = 0; i < run.panels(); i++) ClientData.DATA_CACHE.blockPosToPlatformId.put(run.first().east(i).above(2).asLong(), PLATFORM);
		PsdRouteVisibility.invalidate();
	}

	private void verifyGeometry() throws Exception {
		Minecraft client = Minecraft.getInstance();
		Method method = GuangzhouGlassWaistRenderer.class.getDeclaredMethod("geometry", Level.class, BlockPos.class, Direction.class, BlockState.class); method.setAccessible(true);
		for (int pair = 0; pair < runs.size(); pair += 2) {
			Run ordinary = runs.get(pair), strip = runs.get(pair + 1); float low = 1, high = 0;
			for (int i = 0; i < strip.panels(); i++) {
				BlockPos a = ordinary.first().east(i), b = strip.first().east(i);
				var first = (DoorWaistGeometry) method.invoke(null, client.level, a, Direction.SOUTH, client.level.getBlockState(a));
				var second = (DoorWaistGeometry) method.invoke(null, client.level, b, Direction.SOUTH, client.level.getBlockState(b));
				check(!second.quads().isEmpty() && first.equals(second), "matching_waist_" + strip.panels() + "_panel_" + i);
				for (var quad : second.quads()) for (var vertex : quad.vertices()) { low = Math.min(low, vertex.u()); high = Math.max(high, vertex.u()); }
				check(client.level.getBlockEntity(b.above(2)) instanceof GuangzhouPsdTopBlockEntity, "real_cover_entity_" + strip.panels() + "_" + i);
			}
			check(strip.panels() < 3 ? high - low < 0.00001F : low < 0.00001F && high > 0.99999F,
					(strip.panels() < 3 ? "plain_band_" : "complete_artwork_") + strip.panels());
		}
	}

	private boolean displayRendered(Run run) throws Exception {
		var field = Class.forName("dev.hibari.client.render.GuangzhouPsdTextureCache").getDeclaredField("TEXTURES"); field.setAccessible(true);
		String expected = run.stripOnly() || run.panels() == 1 ? "BLANK" : "ROUTE";
		for (var entry : ((Map<?, ?>) field.get(null)).entrySet()) {
			Object spec = entry.getKey();
			Method kind = spec.getClass().getDeclaredMethod("kind"); kind.setAccessible(true);
			Method routePanels = spec.getClass().getDeclaredMethod("routePanels"); routePanels.setAccessible(true);
			if (!kind.invoke(spec).toString().equals(expected)
					|| (int) routePanels.invoke(spec) != (run.stripOnly() ? 0 : run.panels())) continue;
			Object[] tiles = (Object[]) entry.getValue();
			int expectedTiles = run.stripOnly() ? 1 : run.panels();
			if (tiles.length != expectedTiles || java.util.Arrays.stream(tiles).anyMatch(java.util.Objects::isNull)) continue;
			check(true, "cover_ready_" + run.name());
			check(true, expected.equals("BLANK") ? "real_blank_cover_rendered" : "real_route_cover_rendered");
			return true;
		}
		return false;
	}
	private void diagnostics() throws Exception {
		Minecraft client = Minecraft.getInstance();
		var entity = (GuangzhouPsdTopBlockEntity) client.level.getBlockEntity(runs.get(0).first().above(2));
		checks.put("diagnostic_routes", ClientData.ROUTES.size());
		checks.put("diagnostic_platforms", ClientData.PLATFORMS.size());
		checks.put("diagnostic_has_route", PsdRouteVisibility.hasRoute(PLATFORM));
		checks.put("diagnostic_detected_platform", entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE));
		checks.put("diagnostic_station_present", ClientData.DATA_CACHE.platformIdToStation.containsKey(PLATFORM));
		var renderer = client.getBlockEntityRenderDispatcher().getRenderer(entity);
		checks.put("diagnostic_renderer", renderer == null ? "missing" : renderer.getClass().getName());
		checks.put("diagnostic_player", client.player.position().toString());
		for (String name : List.of("TEXTURES", "PENDING", "FAILED")) {
			var field = Class.forName("dev.hibari.client.render.GuangzhouPsdTextureCache").getDeclaredField(name); field.setAccessible(true);
			Object value = field.get(null); checks.put("diagnostic_" + name, value instanceof Map<?, ?> map ? map.size() : ((java.util.Set<?>) value).size());
		}
		write();
	}
	private static void camera(Run run, boolean back) { player().teleportTo(player().serverLevel(), run.first().getX() + run.panels() / 2D, 80, back ? 5.5 : -4.5, back ? 180 : 0, 0); }
	private static ServerPlayer player() { Minecraft client = Minecraft.getInstance(); return client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID()); }
	private void server(Runnable action) { pending = CompletableFuture.runAsync(() -> { action.run(); actionTick = player().serverLevel().getGameTime(); }, Minecraft.getInstance().getSingleplayerServer()); }
	private boolean ready(int delay) { if (!pending.isDone()) return false; pending.join(); return ticks >= delay && player().serverLevel().getGameTime() - actionTick >= delay; }
	private void check(boolean valid, String name) { if (!valid) throw new AssertionError(name); checks.put(name, true); }
	private void capture(String name) throws Exception {
		Files.createDirectories(output); captures.add(name);
		Screenshot.grab(output.toFile(), name, Minecraft.getInstance().getMainRenderTarget(), ignored -> screenshotsWritten.incrementAndGet());
	}
	private void advance(int next) throws Exception { stage = next; ticks = 0; checks.put("stage", stage); checks.put("success", false); write(); }
	private void write() throws Exception { Files.createDirectories(output); Files.writeString(output.resolve("report.json"), new GsonBuilder().setPrettyPrinting().create().toJson(checks)); }
	private void finish(Throwable failure) {
		finished = true; checks.put("success", failure == null); checks.put("stage", stage);
		if (failure != null) { checks.put("error", failure.toString()); failure.printStackTrace(); }
		try { write(); } catch (Exception error) { error.printStackTrace(); }
		System.out.println("GUANGZHOU_GLASS_WAIST_RUNTIME_CHECKS " + (failure == null ? "PASSED" : "FAILED")); Minecraft.getInstance().stop();
	}
}
