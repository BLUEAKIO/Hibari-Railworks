package dev.hibari.testing;

import com.google.gson.GsonBuilder;
import dev.hibari.client.render.GuangzhouDoorWaistRenderer;
import dev.hibari.door.GuangzhouPsdDoorBlockEntity;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.waist.GuangzhouDoorWaist;
import dev.hibari.door.waist.GuangzhouDoorWaist.Style;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/** Explicitly enabled in-game checks; creates a fresh world and never opens a user save. */
public final class GuangzhouWaistRuntimeChecks {
	private static final BlockPos A = new BlockPos(0, 80, 0), B = new BlockPos(4, 80, 0), REAR = new BlockPos(0, 80, 3);
	private static final Style SECOND = GuangzhouDoorWaist.DEFAULT_CONTENTS.styleFor(GuangzhouDoorWaist.Mode.MODE_2);
	private final Path output;
	private final Map<String, Object> checks = new LinkedHashMap<>();
	private final AtomicInteger resolutions = new AtomicInteger();
	private final AtomicInteger screenshotsWritten = new AtomicInteger();
	private final long startedAt = System.currentTimeMillis();
	private static final List<String> CAPTURES = List.of("waist-closed-front.png", "waist-open-front.png",
			"waist-closed-back.png", "waist-after-reload.png");
	private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null), reload;
	private volatile long actionTick;
	private int stage, ticks, totalTicks, reloadSettledTicks;
	private boolean finished;
	private final GuangzhouGlassWaistRuntimeChecks glassChecks;
	public GuangzhouWaistRuntimeChecks(Path output) {
		this.output = output;
		glassChecks = Boolean.getBoolean("hibari.glassWaistChecks")
				? new GuangzhouGlassWaistRuntimeChecks(Path.of(System.getProperty("hibari.glassWaistOutput", output.toString()))) : null;
	}

	public void tick() {
		if (glassChecks != null) { glassChecks.tick(); return; }
		if (finished) return;
		Minecraft client = Minecraft.getInstance();
		try {
			if (++totalTicks > 12000 || (stage > 1 && ++ticks > 600)) throw new AssertionError("Waist check timeout at " + stage);
			switch (stage) {
				case 0 -> {
					if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen screen) { screen.onClose(); return; }
					if (!(client.screen instanceof TitleScreen)) return;
					client.options.pauseOnLostFocus = false;
					String world = "qa-guangzhou-waist-" + System.currentTimeMillis(); checks.put("world", world);
					client.createWorldOpenFlows().createFreshLevel(world,
							new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
							new WorldOptions(12345L, false, false), registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
									.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
					advance();
				}
				case 1 -> {
					if (client.player == null || client.level == null || client.screen != null) return;
					server(this::prepare);
					GuangzhouDoorWaistRenderer.resetModeContents();
					GuangzhouDoorWaistRenderer.setModeResolver((level, anchor) -> {
						resolutions.incrementAndGet(); return anchor.equals(B) ? GuangzhouDoorWaist.Mode.MODE_2 : GuangzhouDoorWaist.DEFAULT_MODE;
					}); advance();
				}
				case 2 -> {
					if (!ready(40)) return;
					checkOpen(false);
					GuangzhouDoorWaistRenderer.invalidate(); int before = resolutions.get();
					for (BlockPos anchor : List.of(A, B)) for (int leaf = 0; leaf < 2; leaf++) for (int h = 0; h < 2; h++) {
						Style actual = GuangzhouDoorWaistRenderer.styleFor(client.level.getBlockEntity(anchor.west(leaf).above(h)));
						check(actual.equals(anchor.equals(B) ? SECOND : GuangzhouDoorWaist.DEFAULT_STYLE),
								"pair_" + anchor.getX() + "_leaf_" + leaf + "_height_" + h + "_same_style");
					}
					check(resolutions.get() - before == 2, "resolve_once_per_pair_per_tick");
					textures(); capture("waist-closed-front.png");
					server(() -> open(true)); advance();
				}
				case 3 -> {
					if (!ready(50)) return;
					checkOpen(true);
					capture("waist-open-front.png");
					server(() -> { open(false); player().teleportTo(player().serverLevel(), 0, 80, 7, 180, 8); }); advance();
				}
				case 4 -> {
					if (!ready(40)) return;
					checkOpen(false);
					textures(); capture("waist-closed-back.png");
					reload = client.reloadResourcePacks(); advance();
				}
				case 5 -> {
					if (!reload.isDone()) return;
					reload.join();
					// The reload future completes before the loading overlay finishes fading out.
					if (client.getOverlay() != null) { reloadSettledTicks = 0; return; }
					if (++reloadSettledTicks < 20) return;
					textures();
					check(GuangzhouDoorWaistRenderer.styleFor(client.level.getBlockEntity(B)).equals(SECOND), "mode_resolver_survives_reload");
					capture("waist-after-reload.png"); advance();
				}
				case 6 -> {
					if (screenshotsWritten.get() < CAPTURES.size()) return;
					for (String name : CAPTURES) {
						Path saved = output.resolve("screenshots").resolve(name);
						check(Files.isRegularFile(saved) && Files.size(saved) > 0
								&& Files.getLastModifiedTime(saved).toMillis() >= startedAt, "fresh_screenshot_" + name);
					}
					finish(null);
				}
				default -> throw new AssertionError("Unknown waist stage");
			}
		} catch (Throwable failure) { finish(failure); }
	}

	private void prepare() {
		var level = player().serverLevel(); player().teleportTo(level, 1.5, 80, -4, 0, 10);
		for (int x = -5; x <= 8; x++) for (int z = -6; z <= 8; z++) level.setBlock(new BlockPos(x, 79, z), Blocks.STONE.defaultBlockState(), 2);
		for (BlockPos anchor : List.of(A, B, REAR)) for (int leaf = 0; leaf < 2; leaf++) {
			BlockPos lower = anchor.west(leaf);
			for (int h = 0; h < 2; h++) level.setBlock(lower.above(h), HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK.defaultBlockState()
					.setValue(BlockPSDAPGDoorBase.FACING, Direction.SOUTH).setValue(BlockPSDAPGDoorBase.SIDE, leaf == 0 ? EnumSide.LEFT : EnumSide.RIGHT)
					.setValue(BlockPSDAPGDoorBase.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER).setValue(BlockPSDAPGDoorBase.UNLOCKED, true), 2);
			level.setBlock(lower.above(2), HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK.defaultBlockState().setValue(BlockPSDTop.FACING, Direction.SOUTH), 2);
		}
	}
	private void open(boolean value) {
		// A one-shot train command expires in YMTR. Real redstone keeps the pair open for the capture.
		for (BlockPos anchor : List.of(A, B)) {
			player().serverLevel().setBlock(anchor.below(),
					(value ? Blocks.REDSTONE_BLOCK : Blocks.STONE).defaultBlockState(), 3);
		}
	}
	private void checkOpen(boolean open) {
		for (BlockPos anchor : List.of(A, B)) for (int leaf = 0; leaf < 2; leaf++) for (int h = 0; h < 2; h++) {
			var entity = (GuangzhouPsdDoorBlockEntity) Minecraft.getInstance().level.getBlockEntity(anchor.west(leaf).above(h));
			check(entity.getDoorOpenValue() == (open ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : 0),
					"client_" + (open ? "open_" : "closed_") + anchor.getX() + "_leaf_" + leaf + "_height_" + h);
		}
	}
	private void textures() {
		Minecraft client = Minecraft.getInstance();
		for (var artwork : GuangzhouDoorWaist.Artwork.values()) {
			Style style = new Style(GuangzhouDoorWaist.Mode.MODE_1, artwork);
			check(client.getTextureManager().getTexture(GuangzhouDoorWaistRenderer.texture(style)) instanceof SimpleTexture,
					"standalone_texture_" + artwork);
			String path = artwork.texturePath().substring("textures/".length()).replace(".png", "");
			check(client.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation("hibarirail", path))
					.contents().name().equals(MissingTextureAtlasSprite.getLocation()), "outside_block_atlas_" + artwork);
		}
	}
	private static ServerPlayer player() { Minecraft client = Minecraft.getInstance(); return client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID()); }
	private void server(Runnable action) { pending = CompletableFuture.runAsync(() -> { action.run(); actionTick = player().serverLevel().getGameTime(); }, Minecraft.getInstance().getSingleplayerServer()); }
	private boolean ready(int delay) { if (!pending.isDone()) return false; pending.join(); return ticks >= delay && player().serverLevel().getGameTime() - actionTick >= delay; }
	private void check(boolean valid, String name) { if (!valid) throw new AssertionError(name); checks.put(name, true); }
	private void capture(String name) throws Exception {
		Files.createDirectories(output);
		Screenshot.grab(output.toFile(), name, Minecraft.getInstance().getMainRenderTarget(), ignored -> screenshotsWritten.incrementAndGet());
	}
	private void advance() throws Exception { stage++; ticks = 0; checks.put("stage", stage); checks.put("success", false); write(); }
	private void write() throws Exception { Files.createDirectories(output); Files.writeString(output.resolve("report.json"), new GsonBuilder().setPrettyPrinting().create().toJson(checks)); }
	private void finish(Throwable failure) {
		finished = true; checks.put("success", failure == null); checks.put("stage", stage);
		if (failure != null) { checks.put("error", failure.toString()); failure.printStackTrace(); }
		try { write(); } catch (Exception error) { error.printStackTrace(); }
		GuangzhouDoorWaistRenderer.resetModeResolver();
		GuangzhouDoorWaistRenderer.resetModeContents();
		System.out.println("GUANGZHOU_WAIST_RUNTIME_CHECKS " + (failure == null ? "PASSED" : "FAILED")); Minecraft.getInstance().stop();
	}
}
