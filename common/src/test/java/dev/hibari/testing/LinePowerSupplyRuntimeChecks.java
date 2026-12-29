package dev.hibari.testing;

import com.google.gson.GsonBuilder;
import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.screen.StationNumberScreen;
import mtr.data.Platform;
import mtr.data.Rail;
import mtr.data.RailAngle;
import mtr.data.RailType;
import mtr.data.Station;
import mtr.screen.EditStationScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Tuple;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.StationCodes;
import mtr.client.ClientData;
import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.TransportMode;
import mtr.screen.DashboardScreen;
import mtr.screen.EditNameColorScreenBase;
import mtr.screen.EditRouteScreen;
import mtr.screen.WidgetColorSelector;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
//? if <1.19 {
//? } else {
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
//? }

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/** Explicit opt-in QA: real route screen, production packets, and a full test-world disconnect/reopen. */
public final class LinePowerSupplyRuntimeChecks {
	interface RecolorCheck {
		void run(ServerPlayer player, Route route, long station, int color);
	}

	private final RecolorCheck recolor;
	private static final long A = 1001001L, B = 1001002L, MISSING = 1001099L;
	private static final long STATION = 1002001L, EMPTY = 1002002L, PLATFORM = 1003001L;
	private static final BlockPos START = new BlockPos(-24, 79, 0), END = new BlockPos(24, 79, 0);
	private static final int ORIGINAL_COLOR = 0x2288CC, NEW_COLOR = 0xCC8822;
	private static final List<String> CAPTURES = List.of("default-overhead.png", "third-rail.png",
			"same-color-overhead.png", "back-to-overhead.png", "read-only.png",
			"recolored-third-rail.png", "after-reopen.png",
			"station-entry.png", "station-empty.png", "station-number.png");
	private final Path output;
	private final String ymtrVersion;
	private final Map<String, Object> checks = Collections.synchronizedMap(new LinkedHashMap<>());
	private final AtomicInteger screenshotsWritten = new AtomicInteger();
	private final long startedAt = System.currentTimeMillis();
	private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);
	private EditRouteScreen screen;
	private String world;
	private int stage, ticks, totalTicks, colorA = ORIGINAL_COLOR;
	private boolean finished, inAction;

	public LinePowerSupplyRuntimeChecks(Path output, String ymtrVersion) {
		this(output, ymtrVersion, null);
	}

	LinePowerSupplyRuntimeChecks(Path output, String ymtrVersion, RecolorCheck recolor) {
		this.recolor = recolor;
		this.output = output;
		this.ymtrVersion = ymtrVersion;
	}

	public void tick() {
		if (finished || inAction) return;
		inAction = true;
		final Minecraft client = Minecraft.getInstance();
		try {
			if (++totalTicks > 18000 || (stage > 1 && ++ticks > 900)) throw new AssertionError("Line setting timeout at stage " + stage);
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
					if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding) { onboarding.onClose(); return; }
					//? }
					if (!(client.screen instanceof TitleScreen) || client.getOverlay() != null) return;
					final Path actual = client.gameDirectory.getCanonicalFile().toPath();
					final Path expected = Path.of(System.getProperty("hibari.expectedGameDirectory")).toRealPath();
					check(actual.equals(expected), "isolated_game_directory");
					checks.put("game_directory", actual.toString());
					checks.put("ymtr_version", ymtrVersion);
					check(ymtrVersion.equals(System.getProperty("hibari.expectedYmtrVersion")), "expected_ymtr_version_loaded");
					checks.put("started_at_epoch_ms", startedAt);
					checks.put("user_saves_opened", false);
					client.options.pauseOnLostFocus = false;
					world = "qa-line-power-" + System.currentTimeMillis();
					checks.put("world", world);
					//? if <1.19 {
					/*
					MtrTestWorld.create(client, world);
					*/
					//? } else {
					client.createWorldOpenFlows().createFreshLevel(world,
							new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
							new WorldOptions(12345L, false, false), registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
									.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
					//? }
					advance();
				}
				case 1 -> {
					if (!inWorld()) return;
					server(this::prepare); advance();
				}
				case 2 -> {
					if (!ready(40) || !StationCodeClient.isReady() || !ClientData.hasPermission()) return;
					check(StationCodeClient.powerSupply(A) == LinePowerSupply.OVERHEAD, "client_default_is_overhead");
					open(A); advance();
				}
				case 3 -> {
					if (ticks < 12 || !selector().active) return;
					check(selector().getValue() == LinePowerSupply.OVERHEAD, "native_editor_defaults_to_overhead");
					//? if <1.19 {
					/*
					check(selector().getMessage().getString().contains(new net.minecraft.network.chat.TranslatableComponent(LinePowerSupply.OVERHEAD.translationKey()).getString()), "translated_selector_label");
					*/
					//? } else {
					check(selector().getMessage().getString().contains(Component.translatable(LinePowerSupply.OVERHEAD.translationKey()).getString()), "translated_selector_label");
					//? }
					capture("default-overhead.png"); click(); advance();
				}
				case 4 -> {
					if (!settled(A, LinePowerSupply.THIRD_RAIL)) return;
					server(() -> { verifyValues(LinePowerSupply.THIRD_RAIL, "real_packet_saved_third_rail"); });
					field(screen, "line_code").setValue("HB7");
					field(screen, "station_number").setValue("07");
					screen.onClose(); open(B); advance();
				}
				case 5 -> {
					if (!ready(15) || !selector().active) return;
					check(selector().getValue() == LinePowerSupply.OVERHEAD
							&& StationCodeClient.powerSupply(A) == LinePowerSupply.THIRD_RAIL, "same_color_routes_are_independent");
					if (!field(screen, "line_code").getValue().equals("HB7") || !field(screen, "station_number").getValue().equals("07")) return;
					check(StationCodeClient.lineCode(ORIGINAL_COLOR).equals("HB7")
							&& StationCodeClient.stationNumber(STATION, ORIGINAL_COLOR).equals("07"), "same_color_route_receives_code_and_batch");
					capture("same-color-overhead.png"); open(A); advance();
				}
				case 6 -> {
					if (ticks < 12 || !selector().active) return;
					check(selector().getValue() == LinePowerSupply.THIRD_RAIL, "selection_survives_editor_reopen");
					capture("third-rail.png"); click(); advance();
				}
				case 7 -> {
					if (!settled(A, LinePowerSupply.OVERHEAD)) return;
					server(() -> {
						verifyValues(LinePowerSupply.OVERHEAD, "real_packet_restores_overhead");
						//? if <1.20 {
						/*
						check(!StationCodes.get(player().getLevel()).displaySnapshot().getCompound("power_supplies").contains(Long.toString(A)), "overhead_removes_only_its_override");
						*/
						//? } else {
						check(!StationCodes.get(player().serverLevel()).displaySnapshot().getCompound("power_supplies").contains(Long.toString(A)), "overhead_removes_only_its_override");
						//? }
					});
					capture("back-to-overhead.png"); click(); advance();
				}
				case 8 -> {
					if (!ready(12) || !settled(A, LinePowerSupply.THIRD_RAIL)) return;
					final var field = EditNameColorScreenBase.class.getDeclaredField("colorSelector");
					field.setAccessible(true);
					((WidgetColorSelector) field.get(screen)).setColor(NEW_COLOR);
					field(screen, "line_code").setValue("HB8");
					field(screen, "station_number").setValue("08");
					colorA = NEW_COLOR;
					screen.onClose(); client.setScreen(null); advance();
				}
				case 9 -> {
					if (ticks < 30) return;
					server(() -> {
						check(route(A).color == NEW_COLOR, "native_ymtr_recolor_packet_saved");
						verifyValues(LinePowerSupply.THIRD_RAIL, "supply_survives_recolor");
						//? if <1.20 {
						/*
						final var codes = StationCodes.get(player().getLevel());
						*/
						//? } else {
						final var codes = StationCodes.get(player().serverLevel());
						//? }
						check(codes.lineCode(ORIGINAL_COLOR).equals("HB7") && codes.stationNumber(STATION, ORIGINAL_COLOR).equals("07")
								&& codes.lineCode(NEW_COLOR).equals("HB8") && codes.stationNumber(STATION, NEW_COLOR).equals("08"), "edits_use_saved_route_color");
						player().setGameMode(GameType.ADVENTURE);
					}); advance();
				}
				case 10 -> {
					if (!ready(25) || ClientData.hasPermission()) return;
					open(A); advance();
				}
				case 11 -> {
					if (ticks < 12) return;
					check(!selector().active, "unprivileged_editor_is_read_only");
					//? if <1.19 {
					/*
					screen.mouseClicked(selector().x + 5, selector().y + 5, 0);
					*/
					//? } else {
					screen.mouseClicked(selector().getX() + 5, selector().getY() + 5, 0);
					//? }
					check(selector().getValue() == LinePowerSupply.THIRD_RAIL, "disabled_selector_does_not_change");
					capture("read-only.png");
					// Bypass the disabled widget to exercise the actual server permission check.
					for (String key : List.of("line_code", "station_number")) {
						EditBox box = field(screen, key);
						//? if <1.19 {
						/*
						box.setFocus(true);
						*/
						//? } else {
						box.setFocused(true);
						//? }
						check(!box.canConsumeInput(), "read_only_" + key);
					}
					StationCodeClient.update(false, A, NEW_COLOR, "denied");
					StationCodeClient.update(true, STATION, NEW_COLOR, "denied");
					StationCodeClient.updateStationBatch(A, NEW_COLOR, Map.of(STATION, "denied"));
					StationCodeClient.updatePowerSupply(A, LinePowerSupply.OVERHEAD); advance();
				}
				case 12 -> {
					if (ticks < 30) return;
					server(() -> {
						verifyValues(LinePowerSupply.THIRD_RAIL, "unauthorized_packet_rejected");
						//? if <1.20 {
						/*
						final var codes = StationCodes.get(player().getLevel());
						*/
						//? } else {
						final var codes = StationCodes.get(player().serverLevel());
						//? }
						check(codes.lineCode(NEW_COLOR).equals("HB8") && codes.stationNumber(STATION, NEW_COLOR).equals("08"), "unauthorized_code_edits_rejected");
						player().setGameMode(GameType.CREATIVE);
					}); advance();
				}
				case 13 -> {
					if (!ready(25) || !ClientData.hasPermission()) return;
					open(A); StationCodeClient.updatePowerSupply(MISSING, LinePowerSupply.THIRD_RAIL); advance();
				}
				case 14 -> {
					if (ticks < 25 || !selector().active) return;
					check(selector().getValue() == LinePowerSupply.THIRD_RAIL, "client_keeps_authoritative_selection");
					capture("recolored-third-rail.png");
					server(() -> {
						//? if <1.20 {
						/*
						final var level = player().getLevel();
						*/
						//? } else {
						final var level = player().serverLevel();
						//? }
						check(!StationCodes.get(level).displaySnapshot().getCompound("power_supplies").contains(Long.toString(MISSING)), "missing_route_update_rejected");
						RailwayData.getInstance(level).setDirty();
						level.getDataStorage().save();
						//? if <1.18 {
						/*
						final CompoundTag saved = level.getDataStorage().readTagFromDisk("hibarirail_station_codes", SharedConstants.getCurrentVersion().getWorldVersion());
						*/
						//? } else {
						final CompoundTag saved = level.getDataStorage().readTagFromDisk("hibarirail_station_codes", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
						//? }
						check(saved != null && StationCodes.load(saved.getCompound("data")).powerSupply(A) == LinePowerSupply.THIRD_RAIL, "third_rail_written_to_world_disk");
					}); advance();
				}
				case 15 -> {
					if (!ready(15) || screenshotsWritten.get() < 6) return;
					check(world.startsWith("qa-line-power-"), "only_owned_test_world_is_reopened");
					client.level.disconnect();
					//? if <1.19 {
					/*
					client.clearLevel(new GenericDirtMessageScreen(new net.minecraft.network.chat.TranslatableComponent("menu.savingLevel")));
					*/
					//? } else {
					client.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
					//? }
					client.setScreen(new TitleScreen()); advance();
				}
				case 16 -> {
					if (!(client.screen instanceof TitleScreen) || client.getSingleplayerServer() != null) return;
					check(!StationCodeClient.isReady() && StationCodeClient.powerSupply(A) == LinePowerSupply.OVERHEAD, "disconnect_clears_client_cache");
					check(Files.isRegularFile(client.gameDirectory.toPath().resolve("saves").resolve(world).resolve("level.dat")), "owned_world_saved_before_reopen");
					//? if <1.19 {
					/*
					client.loadLevel(world); advance();
					*/
					//? } else {
					client.createWorldOpenFlows().loadLevel(new TitleScreen(), world); advance();
					//? }
				}
				case 17 -> {
					if (!inWorld() || ticks < 40 || !StationCodeClient.isReady()) return;
					check(StationCodeClient.powerSupply(A) == LinePowerSupply.THIRD_RAIL
							&& StationCodeClient.powerSupply(B) == LinePowerSupply.OVERHEAD, "supplies_sync_after_actual_world_reopen");
					server(() -> {
						check(route(A).color == NEW_COLOR && route(B).color == ORIGINAL_COLOR, "ymtr_routes_survive_actual_world_reopen");
						//? if <1.20 {
						/*
						final var linked = RailwayData.getInstance(player().getLevel()).dataCache.platformIdToStation.get(PLATFORM);
						*/
						//? } else {
						final var linked = RailwayData.getInstance(player().serverLevel()).dataCache.platformIdToStation.get(PLATFORM);
						//? }
						check(linked != null && linked.id == STATION && route(A).platformIds.stream().anyMatch(stop -> stop.platformId == PLATFORM),
								"server_station_link_survives_reopen");
						verifyValues(LinePowerSupply.THIRD_RAIL, "server_supply_survives_actual_world_reopen");
					}); open(A); advance();
				}
				case 18 -> {
					if (!ready(20) || !selector().active) return;
					check(selector().getValue() == LinePowerSupply.THIRD_RAIL, "editor_restores_third_rail_after_world_reopen");
					capture("after-reopen.png"); advance();
				}
				case 19 -> {
					if (ticks < 10) return;
					check(field(screen, "line_code").getValue().equals("HB8") && field(screen, "station_number").getValue().equals("08"), "route_edits_survive_world_reopen");
					openStation(EMPTY); advance();
				}
				case 20 -> {
					if (ticks < 10) return;
					capture("station-entry.png"); openNumbers(); advance();
				}
				case 21 -> {
					if (ticks < 10) return;
					final String key = "gui.hibarirail.no_lines";
					check(client.screen.children().stream().noneMatch(EditBox.class::isInstance)
							//? if <1.19 {
							/*
							&& !new net.minecraft.network.chat.TranslatableComponent(key).getString().equals(key), "empty_station_translated_no_rows");
							*/
							//? } else {
							&& !Component.translatable(key).getString().equals(key), "empty_station_translated_no_rows");
							//? }
					capture("station-empty.png"); client.screen.onClose();
					check(client.screen instanceof EditStationScreen, "back_to_native_station");
					openStation(STATION); advance();
				}
				case 22 -> {
					if (ticks < 10) return;
					openNumbers(); advance();
				}
				case 23 -> {
					if (ticks < 10) return;
					var rows = client.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
					check(rows.size() == 2 && rows.get(0).getValue().equals("08") && rows.get(1).getValue().equals("07"), "station_numbers_by_route_color");
					capture("station-number.png"); rows.get(0).setValue("09"); client.screen.onClose(); advance();
				}
				case 24 -> {
					if (ticks < 15 || !StationCodeClient.stationNumber(STATION, NEW_COLOR).equals("09")) return;
					server(() -> {
						//? if <1.20 {
						/*
						var codes = StationCodes.get(player().getLevel());
						*/
						//? } else {
						var codes = StationCodes.get(player().serverLevel());
						//? }
						check(codes.stationNumber(STATION, NEW_COLOR).equals("09") && codes.stationNumber(STATION, ORIGINAL_COLOR).equals("07"), "single_station_edit_persisted_by_color");
					}); advance();
				}
				case 25 -> {
					if (!ready(1)) return;
					if (screenshotsWritten.get() < CAPTURES.size()) return;
					for (String name : CAPTURES) {
						final Path file = output.resolve("screenshots").resolve(name);
						check(Files.isRegularFile(file) && Files.size(file) > 0 && Files.getLastModifiedTime(file).toMillis() >= startedAt, "fresh_screenshot_" + name);
					}
					checks.put("screenshots", CAPTURES); finish(null);
				}
				default -> throw new AssertionError("Unexpected line setting stage");
			}
		} catch (Throwable failure) { finish(failure); }
		finally { inAction = false; }
	}

	private void prepare() {
		//? if <1.20 {
		/*
		final var level = player().getLevel();
		*/
		//? } else {
		final var level = player().serverLevel();
		//? }
		player().setGameMode(GameType.CREATIVE);
		final RailwayData railway = RailwayData.getInstance(level);
		check(railway != null && railway.routes.isEmpty(), "fresh_world_has_no_existing_routes");
		for (long id : List.of(A, B)) {
			final Route route = new Route(id, TransportMode.TRAIN);
			route.name = id == A ? "QA Line A" : "QA Line B"; route.color = ORIGINAL_COLOR;
			route.platformIds.add(new Route.RoutePlatform(PLATFORM));
			railway.routes.add(route);
		}
		railway.stations.add(station(STATION));
		railway.stations.add(station(EMPTY));
		// A stand-alone Platform is discarded when YMTR validates saved rails on reopen.
		//? if <1.20 {
		/*
		RailwayData.addRail(MtrTestWorld.rails(railway), railway.platforms, railway.sidings, TransportMode.TRAIN, START, END,
		*/
		//? } else {
		RailwayData.addRail(railway.getRailsMap(), railway.platforms, railway.sidings, TransportMode.TRAIN, START, END,
		//? }
				new Rail(START, RailAngle.E, END, RailAngle.W, RailType.PLATFORM, TransportMode.TRAIN), PLATFORM);
		//? if <1.20 {
		/*
		RailwayData.addRail(MtrTestWorld.rails(railway), railway.platforms, railway.sidings, TransportMode.TRAIN, END, START,
		*/
		//? } else {
		RailwayData.addRail(railway.getRailsMap(), railway.platforms, railway.sidings, TransportMode.TRAIN, END, START,
		//? }
				new Rail(END, RailAngle.W, START, RailAngle.E, RailType.PLATFORM, TransportMode.TRAIN), 0);
		railway.dataCache.sync(); railway.setDirty();
		check(railway.dataCache.platformIdToStation.containsKey(PLATFORM), "server_station_linked_to_platform");
		StationCodes.get(level).setLineCode(ORIGINAL_COLOR, "A1");
		if (recolor != null) {
			recolor.run(player(), route(A), STATION, NEW_COLOR);
			check(true, "edits_before_native_recolor");
		}
		check(StationCodes.get(level).powerSupply(A) == LinePowerSupply.OVERHEAD, "server_default_is_overhead");
	}

	private static Station station(long id) {
		final Station station = new Station(id);
		station.color = 0x336699;
		station.name = id == STATION ? "QA Central" : "QA Empty";
		int x = id == STATION ? 0 : 200;
		station.corner1 = new Tuple<>(x - 40, -40);
		station.corner2 = new Tuple<>(x + 40, 40);
		return station;
	}

	private static Platform platform() {
		return new Platform(PLATFORM, TransportMode.TRAIN, START, END);
	}

	private static EditBox field(Screen screen, String key) {
		//? if <1.19 {
		/*
		var label = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail." + key).getString();
		*/
		//? } else {
		var label = Component.translatable("gui.hibarirail." + key).getString();
		//? }
		var fields = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
				.filter(box -> box.visible && box.getMessage().getString().equals(label)).toList();
		if (fields.size() != 1) throw new AssertionError("Expected one visible " + key + ", got " + fields.size());
		return fields.get(0);
	}

	private void openStation(long id) {
		Minecraft.getInstance().setScreen(new EditStationScreen(station(id), new DashboardScreen(TransportMode.TRAIN, false)));
	}

	private void openNumbers() {
		final var client = Minecraft.getInstance();
		//? if <1.19 {
		/*
		var label = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_numbers").getString();
		*/
		//? } else {
		var label = Component.translatable("gui.hibarirail.station_numbers").getString();
		//? }
		var buttons = client.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
				.filter(b -> b.visible && b.active && b.getMessage().getString().equals(label)).toList();
		check(buttons.size() == 1, "one_station_numbers_entry");
		Button button = buttons.get(0);
		//? if <1.19 {
		/*
		client.screen.mouseClicked(button.x + 5, button.y + 5, 0);
		*/
		//? } else {
		client.screen.mouseClicked(button.getX() + 5, button.getY() + 5, 0);
		//? }
		check(client.screen instanceof StationNumberScreen, "station_numbers_opens_from_native_screen");
	}

	private Route clientRoute(long id) {
		final Route route = new Route(id, TransportMode.TRAIN);
		route.name = id == A ? "QA Line A" : "QA Line B"; route.color = id == A ? colorA : ORIGINAL_COLOR;
		route.platformIds.add(new Route.RoutePlatform(PLATFORM));
		return route;
	}

	private void open(long id) {
		// The fixture does not open YMTR's dashboard first, so seed its client-side route data.
		ClientData.STATIONS.removeIf(station -> station.id == STATION || station.id == EMPTY);
		ClientData.PLATFORMS.removeIf(platform -> platform.id == PLATFORM);
		ClientData.ROUTES.removeIf(route -> route.id == A || route.id == B);
		ClientData.STATIONS.add(station(STATION));
		ClientData.STATIONS.add(station(EMPTY));
		ClientData.PLATFORMS.add(platform());
		ClientData.ROUTES.add(clientRoute(A));
		ClientData.ROUTES.add(clientRoute(B));
		ClientData.DATA_CACHE.sync();
		screen = new EditRouteScreen(clientRoute(id), new DashboardScreen(TransportMode.TRAIN, false));
		Minecraft.getInstance().setScreen(screen);
		//? if <1.19 {
		/*
		check(selector().x >= 190 && selector().x + selector().getWidth() <= screen.width - 20, "selector_fits_right_column");
		*/
		//? } else {
		check(selector().getX() >= 190 && selector().getX() + selector().getWidth() <= screen.width - 20, "selector_fits_right_column");
		//? }
	}

	@SuppressWarnings("unchecked")
	private CycleButton<LinePowerSupply> selector() {
		final var matches = screen.children().stream().filter(child -> child instanceof CycleButton<?> button && button.getValue() instanceof LinePowerSupply).toList();
		if (matches.size() != 1) throw new AssertionError("Expected one power selector, got " + matches.size());
		return (CycleButton<LinePowerSupply>) matches.get(0);
	}

	private void click() {
		final var button = selector();
		check(button.active, "selector_enabled_with_edit_permission");
		//? if <1.19 {
		/*
		check(screen.mouseClicked(button.x + button.getWidth() / 2.0, button.y + 10, 0), "native_screen_dispatches_selector_click");
		screen.mouseReleased(button.x + 5, button.y + 5, 0);
		*/
		//? } else {
		check(screen.mouseClicked(button.getX() + button.getWidth() / 2.0, button.getY() + 10, 0), "native_screen_dispatches_selector_click");
		screen.mouseReleased(button.getX() + 5, button.getY() + 5, 0);
		//? }
	}

	private boolean settled(long id, LinePowerSupply value) {
		return ticks >= 10 && selector().active && selector().getValue() == value && StationCodeClient.powerSupply(id) == value;
	}

	private void verifyValues(LinePowerSupply a, String name) {
		//? if <1.20 {
		/*
		final StationCodes codes = StationCodes.get(player().getLevel());
		*/
		//? } else {
		final StationCodes codes = StationCodes.get(player().serverLevel());
		//? }
		check(codes.powerSupply(A) == a && codes.powerSupply(B) == LinePowerSupply.OVERHEAD, name);
	}

	//? if <1.20 {
	/*
	private static Route route(long id) { return RailwayData.getInstance(player().getLevel()).routes.stream().filter(route -> route.id == id).findFirst().orElseThrow(); }
	*/
	//? } else {
	private static Route route(long id) { return RailwayData.getInstance(player().serverLevel()).routes.stream().filter(route -> route.id == id).findFirst().orElseThrow(); }
	//? }
	private static boolean inWorld() { var client = Minecraft.getInstance(); return client.player != null && client.level != null && client.screen == null && client.getOverlay() == null; }
	private static ServerPlayer player() { var client = Minecraft.getInstance(); return client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID()); }
	private boolean ready(int delay) { if (!pending.isDone()) return false; pending.join(); return ticks >= delay; }
	private void server(Checked action) { pending = CompletableFuture.runAsync(() -> { try { action.run(); } catch (Exception error) { throw new RuntimeException(error); } }, Minecraft.getInstance().getSingleplayerServer()); }
	private void check(boolean valid, String name) { if (!valid) throw new AssertionError(name); checks.put(name, true); }
	private void capture(String name) throws Exception { Files.createDirectories(output); Screenshot.grab(output.toFile(), name, Minecraft.getInstance().getMainRenderTarget(), ignored -> screenshotsWritten.incrementAndGet()); }
	private void advance() throws Exception { stage++; ticks = 0; checks.put("stage", stage); checks.put("success", false); write(); System.out.println("LINE_POWER_SUPPLY_STAGE " + stage); }
	private void write() throws Exception {
		Files.createDirectories(output);
		final Map<String, Object> snapshot;
		synchronized (checks) { snapshot = new LinkedHashMap<>(checks); }
		Files.writeString(output.resolve("report.json"), new GsonBuilder().setPrettyPrinting().create().toJson(snapshot));
	}
	private void finish(Throwable failure) {
		finished = true; checks.put("success", failure == null); checks.put("stage", stage);
		if (failure != null) { checks.put("error", failure.toString()); failure.printStackTrace(); }
		try { write(); } catch (Exception error) { error.printStackTrace(); }
		System.out.println("LINE_POWER_SUPPLY_RUNTIME_CHECKS " + (failure == null ? "PASSED" : "FAILED"));
		Minecraft.getInstance().stop();
	}
	@FunctionalInterface private interface Checked { void run() throws Exception; }
}
