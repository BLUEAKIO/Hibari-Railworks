package dev.hibari.testing;

import com.google.gson.GsonBuilder;
import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.screen.StationNumberScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import dev.hibari.station.LinePowerSupply;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.mtr.core.data.*;
import org.mtr.core.operation.UpdateDataRequest;
import org.mtr.core.tool.Angle;
import org.mtr.core.tool.Vector;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.mod.InitClient;
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.client.MinecraftClientData;
import org.mtr.mod.packet.PacketUpdateData;
import org.mtr.mod.render.PositionAndRotation;
import org.mtr.mod.render.RenderVehicleHelper;
import org.mtr.mod.screen.*;
import dev.hibari.mtr4.DoorEntity;
import dev.hibari.door.GuangzhouPsdDoorBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Opt-in only: fresh flat world, native simulator packets, real editor widgets and a full reconnect. */
public final class Mtr4RuntimeChecks {
	private static final int COLOR = 0x285993, NEW_COLOR = 0x138569;
	private static final BlockPos DOOR = new BlockPos(-1, 80, 0);
	private static final List<Integer> PAIRS = List.of(-10, -5, -1, 4, 8);
	private final Map<String, Object> checks = Collections.synchronizedMap(new LinkedHashMap<>());
	private final Path output = Path.of(System.getProperty("kr.runtimeChecksOutput"));
	private final AtomicInteger screenshotsWritten = new AtomicInteger();
	private final String version;
	private String world;
	private long station, destination, route, platform;
	private int stage, ticks, totalTicks;
	private boolean inAction, finished;
	private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);
	private EditRouteScreen screen;

	public Mtr4RuntimeChecks(String version) { this.version = version; }

	public void tick() {
		if (finished || inAction) return;
		inAction = true;
		final Minecraft client = Minecraft.getInstance();
		try {
			if (++totalTicks > 12000 || ++ticks > (stage <= 1 ? 3000 : 800)) throw new AssertionError("Timeout in stage " + stage + ", screen=" + client.screen);
			if (!ready(1)) return;
			var data = MinecraftClientData.getDashboardInstance();
			switch (stage) {
				case 0 -> {
					if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding) { onboarding.onClose(); return; }
					if (!(client.screen instanceof TitleScreen) || client.getOverlay() != null) return;
					check(client.gameDirectory.toPath().toRealPath().equals(Path.of(System.getProperty("kr.expectedGameDirectory")).toRealPath()), "isolated_directory");
					check(version.equals(System.getProperty("kr.expectedMtrVersion")), "expected_mtr_loaded");
					checks.put("version", version);
					client.options.pauseOnLostFocus = false;
					client.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
					world = "qa-mtr4-" + System.currentTimeMillis();
					checks.put("world", world);
					client.createWorldOpenFlows().createFreshLevel(world,
							new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
							new WorldOptions(12345L, false, false), registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
									.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
					advance();
				}
				case 1 -> {
					if (!inWorld() || !StationCodeClient.isReady()) return;
					server(this::buildPlatform); advance();
				}
				case 2 -> {
					if (!inWorld() || ticks < 30) return;
					Station a = station(data, 0, "Central"), b = station(data, 48, "Museum");
					station = a.getId(); destination = b.getId();
					send(new UpdateDataRequest(data).addStation(a).addStation(b).addRail(rail(0)).addRail(rail(48)));
					advance();
				}
				case 3 -> {
					if (data.platforms.size() < 2 || data.stations.size() < 2) return;
					Route line = new Route(TransportMode.TRAIN, data);
					line.setColor(COLOR); line.setName("7"); route = line.getId();
					for (long id : List.of(station, destination)) {
						var p = data.platforms.stream().filter(v -> v.area != null && v.area.getId() == id).findFirst().orElseThrow();
						if (id == station) platform = p.getId();
						line.getRoutePlatforms().add(new RoutePlatformData(p.getId()));
					}
					send(new UpdateDataRequest(data).addRoute(line)); advance();
				}
				case 4 -> {
					if (!data.routeIdMap.containsKey(route) || ticks < 20) return;
					check(StationCodeClient.powerSupply(route) == LinePowerSupply.OVERHEAD, "default_overhead");
					screen = new EditRouteScreen(data.routeIdMap.get(route), null);
					client.setScreen(screen); advance();
				}
				case 5 -> {
					if (ticks < 15 || !selector().active) return;
					click(); advance();
				}
				case 6 -> {
					if (ticks < 15 || StationCodeClient.powerSupply(route) != LinePowerSupply.THIRD_RAIL) return;
					check(selector().getValue() == LinePowerSupply.THIRD_RAIL, "third_rail_sync");
					field("line_code").setValue("H7"); field("station_number").setValue("07");
					var picker = EditNameColorScreenBase.class.getDeclaredField("colorSelector");
					picker.setAccessible(true); ((WidgetColorSelector) picker.get(screen)).setColor(NEW_COLOR);
					advance();
				}
				case 7 -> {
					if (ticks < 10) return;
					capture("route.png"); screen.onClose(); advance();
				}
				case 8 -> {
					if (ticks < 20 || !StationCodeClient.stationNumber(station, NEW_COLOR).equals("07")) return;
					check(StationCodeClient.lineCode(NEW_COLOR).equals("H7"), "line_code_and_recolor");
					client.setScreen(new EditStationScreen(data.stationIdMap.get(station), null)); advance();
				}
				case 9 -> {
					if (ticks < 12) return;
					capture("station.png"); openNumbers(); advance();
				}
				case 10 -> {
					if (ticks < 12) return;
					check(field("station_number").getValue().equals("07"), "batch_number_in_station");
					field("station_number").setValue("09"); advance();
				}
				case 11 -> {
					if (ticks < 8) return;
					capture("station-number.png"); client.screen.onClose(); client.setScreen(null); advance();
				}
				case 12 -> {
					if (ticks < 50 || !StationCodeClient.stationNumber(station, NEW_COLOR).equals("09")) return;
					if (!(client.level.getBlockEntity(DOOR) instanceof GuangzhouPsdDoorBlockEntity leaf) || leaf.waistSelection().supply() != LinePowerSupply.THIRD_RAIL) return;
					check(leaf.waistSelection().platformId() == platform, "third_rail_on_correct_platform");
					for (int x : PAIRS) both(x, false);
					client.options.hideGui = true; advance();
				}
				case 13 -> {
					if (ticks < 8) return;
					if (ticks == 8) capture("closed.png");
					for (int x : PAIRS) {
						if (!train(x)) throw new AssertionError("Vehicle failed to find " + x);
						both(x, true);
					}
					if (ticks < 30) return;
					check(true, "mtr_vehicle_door_probe_five_pairs");
					capture("vehicle.png"); client.player.setYRot(0); advance();
				}
				case 14 -> {
					if (ticks < 55) return;
					for (int x : PAIRS) both(x, false);
					check(true, "vehicle_release_closes_doors_off_camera");
					client.player.setYRot(180);
					server(() -> power(true)); advance();
				}
				case 15 -> {
					if (ticks < 25) return;
					both(-1, true); check(true, "redstone_opens_pair"); capture("powered.png");
					server(this::brush); advance();
				}
				case 16 -> {
					if (ticks < 30) return;
					both(-1, false); check(!train(-1), "brush_blocks_redstone_and_train");
					server(() -> { power(false); brush(); }); advance();
				}
				case 17 -> {
					if (ticks < 30) return;
					both(-1, false); check(train(-1), "unlocked_train_detection");
					pending = client.reloadResourcePacks(); advance();
				}
				case 18 -> {
					if (client.getOverlay() != null) { ticks = 0; return; }
					if (ticks < 55 || screenshotsWritten.get() < 6) return;
					both(-1, false); capture("reload.png"); check(true, "resources_reloaded"); advance();
				}
				case 19 -> {
					if (ticks < 20 || screenshotsWritten.get() < 7) return;
					client.level.disconnect();
					client.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
					client.setScreen(new TitleScreen()); advance();
				}
				case 20 -> {
					if (!(client.screen instanceof TitleScreen) || client.getSingleplayerServer() != null) return;
					check(world.startsWith("qa-mtr4-") && Files.isRegularFile(client.gameDirectory.toPath().resolve("saves").resolve(world).resolve("level.dat")), "owned_world_saved");
					client.createWorldOpenFlows().loadLevel(new TitleScreen(), world); advance();
				}
				case 21 -> {
					if (!inWorld() || ticks < 80 || !StationCodeClient.isReady()) return;
					check(StationCodeClient.powerSupply(route) == LinePowerSupply.THIRD_RAIL && StationCodeClient.stationNumber(station, NEW_COLOR).equals("09")
							&& StationCodeClient.lineCode(NEW_COLOR).equals("H7"), "saved_edits_after_rejoin");
					if (!dev.hibari.mtr4.ClientData.current().platformIdMap.containsKey(platform)) return;
					check(dev.hibari.mtr4.ClientData.current().routes.stream().anyMatch(r -> r.id == route && r.color == NEW_COLOR && r.containsPlatformId(platform)), "mtr_route_after_rejoin");
					both(-1, false); capture("rejoined.png"); advance();
				}
				case 22 -> { if (screenshotsWritten.get() == 8) finish(null); }
			}
		} catch (Throwable failure) { finish(failure); } finally { inAction = false; }
	}

	private static void send(UpdateDataRequest request) { InitClient.REGISTRY_CLIENT.sendPacketToServer(new PacketUpdateData(request)); }
	private static Station station(MinecraftClientData data, int x, String name) {
		var s = new Station(data);
		s.setName(name); s.setColor(COLOR); s.setCorners(new Position(x-18, 70, -8), new Position(x+18, 90, 8));
		return s;
	}
	private static Rail rail(int x) {
		return Rail.newPlatformRail(new Position(x-14, 80, -2), Angle.E, new Position(x+14, 80, -2), Angle.W,
				Rail.Shape.QUADRATIC, 0, new ObjectArrayList<>(), TransportMode.TRAIN);
	}
	private static boolean train(int x) {
		return RenderVehicleHelper.canOpenDoors(new org.mtr.mapping.holder.Box(-0.1, 0, -0.1, 0.1, 1, 0.1),
				new PositionAndRotation(new Vector(x + 0.5, 80, 0.5), 0, 0), 1);
	}
	private static void both(int x, boolean open) {
		for (int i = 0; i < 2; i++) {
			var pos = new BlockPos(x + i, 80, 0);
			var door = (DoorEntity) Minecraft.getInstance().level.getBlockEntity(pos);
			if (door == null || Math.abs(door.getDoorValue() - (open ? 1 : 0)) > 0.001) throw new AssertionError(pos + " expected " + open + " got " + (door == null ? null : door.getDoorValue()));
		}
	}

	private void buildPlatform() {
		var p = player(); var level = p.serverLevel();
		level.setDayTime(6000);
		for (int x = -16; x <= 16; x++) for (int z = -3; z <= 14; z++) level.setBlockAndUpdate(new BlockPos(x,79,z), Blocks.SMOOTH_STONE.defaultBlockState());
		p.teleportTo(level, 0.0, 80, 10.5, 180, 0);
		place(-10, "mtr_psd_door"); place(-5, "tokyu_psd_door"); place(-1, "guangzhou_psd_door_2017");
		place(4, "lanzhou_psd_door"); place(8, "mtr_apg_door");
		for (int x : List.of(-8,-7,-6,-3,-2)) place(x,"tokyu_psd_glass");
		for (int x = 1; x < 4; x++) place(x,"guangzhou_psd_glass_2017");
		for (int x = 6; x < 8; x++) place(x,"lanzhou_psd_glass");
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
	}
	private static void place(int x, String item) {
		var p = player(); var floor = new BlockPos(x,79,0);
		var stack = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("hibarirail", item)));
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		var hit = new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false);
		if (!stack.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit)).consumesAction()) throw new AssertionError("Placement failed: " + item + " " + x);
	}
	private static void power(boolean on) {
		player().serverLevel().setBlockAndUpdate(DOOR.below(), (on ? Blocks.REDSTONE_BLOCK : Blocks.SMOOTH_STONE).defaultBlockState());
	}
	private void brush() {
		var p = player(); var level = p.serverLevel(); var state = level.getBlockState(DOOR);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("mtr", "brush"))));
		state.use(level, p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(DOOR), Direction.SOUTH, DOOR, false));
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		check(level.getBlockState(DOOR).getValue(BlockPSDAPGDoorBase.UNLOCKED.data) != state.getValue(BlockPSDAPGDoorBase.UNLOCKED.data), "brush_toggles");
	}


	private EditBox field(String key) {
		Screen screen = Minecraft.getInstance().screen;
		var label = Component.translatable("gui.hibarirail." + key).getString();
		var fields = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
				.filter(box -> box.visible && box.getMessage().getString().equals(label)).toList();
		if (fields.isEmpty()) throw new AssertionError("Expected one visible " + key + ", got " + fields.size());
		return fields.get(0);
	}

	private void openNumbers() {
		final var client = Minecraft.getInstance();
		var label = Component.translatable("gui.hibarirail.station_numbers").getString();
		var buttons = client.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
				.filter(b -> b.visible && b.active && b.getMessage().getString().equals(label)).toList();
		check(buttons.size() == 1, "one_station_numbers_entry");
		Button button = buttons.get(0);
		client.screen.mouseClicked(button.getX() + 5, button.getY() + 5, 0);
		check(client.screen instanceof StationNumberScreen, "station_numbers_opens_from_native_screen");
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
		check(screen.mouseClicked(button.getX() + button.getWidth() / 2.0, button.getY() + 10, 0), "native_screen_dispatches_selector_click");
		screen.mouseReleased(button.getX() + 5, button.getY() + 5, 0);
	}

	private static boolean inWorld() { var client = Minecraft.getInstance(); return client.player != null && client.level != null && client.screen == null && client.getOverlay() == null; }
	private static ServerPlayer player() { var client = Minecraft.getInstance(); return client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID()); }
	private boolean ready(int delay) { if (!pending.isDone()) return false; pending.join(); return ticks >= delay; }
	private void server(Checked action) { pending = CompletableFuture.runAsync(() -> { try { action.run(); } catch (Exception error) { throw new RuntimeException(error); } }, Minecraft.getInstance().getSingleplayerServer()); }
	private void check(boolean valid, String name) { if (!valid) throw new AssertionError(name); checks.put(name, true); }
	private void capture(String name) throws Exception { Files.createDirectories(output); Screenshot.grab(output.toFile(), name, Minecraft.getInstance().getMainRenderTarget(), ignored -> screenshotsWritten.incrementAndGet()); }
	private void advance() throws Exception { stage++; ticks = 0; checks.put("stage", stage); checks.put("success", false); write(); System.out.println("MTR4_STAGE " + stage); }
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
		System.out.println("MTR4_RUNTIME_CHECKS " + (failure == null ? "PASSED" : "FAILED"));
		Minecraft.getInstance().stop();
	}
	@FunctionalInterface private interface Checked { void run() throws Exception; }
}
