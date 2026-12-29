package dev.hibari.testing;

import mtr.data.Rail;
import mtr.data.RailwayData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.CommonComponents;
//? if 1.19.4 {
//? } else {
import net.minecraft.network.chat.TranslatableComponent;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.FlatLevelSource;
//? if 1.19.4 {
//? } else {
import net.minecraft.world.level.levelgen.WorldGenSettings;
//? }
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Shared, opt-in fixtures for the original MTR client. Never reopen an existing user world. */
final class MtrTestWorld {
	static Runnable checks(String version) {
		return checks(version, null);
	}

	static Runnable checks(String version, LinePowerSupplyRuntimeChecks.RecolorCheck recolor) {
		var output = Path.of(System.getProperty("hibari.runtimeChecksOutput"));
		if (!version.equals(System.getProperty("hibari.expectedYmtrVersion"))) throw new AssertionError(version);
		if (Boolean.getBoolean("hibari.lineSettingsChecks")) return new LinePowerSupplyRuntimeChecks(output, version, recolor)::tick;
		if (Boolean.getBoolean("hibari.waistPowerChecks")) return new GuangzhouWaistPowerRuntimeChecks(output)::tick;
		throw new IllegalArgumentException("Select hibariLineSettingsChecks or hibariWaistPowerChecks");
	}

	static void confirm(Minecraft client, String name) {
		if (name == null || !name.startsWith("qa-") || client.screen == null) return;
		var screen = client.screen;
		if (!(screen instanceof ConfirmScreen || screen instanceof BackupConfirmScreen)
		//? if 1.19.4 {
		/*
				|| !screen.getTitle().getString().equals(net.minecraft.network.chat.Component.translatable("selectWorld.backupQuestion.experimental").getString())) return;
		var label = screen instanceof BackupConfirmScreen ? net.minecraft.network.chat.Component.translatable("selectWorld.backupJoinSkipButton") : CommonComponents.GUI_PROCEED;
		*/
		//? } else {
				|| !screen.getTitle().getString().equals(new TranslatableComponent("selectWorld.backupQuestion.experimental").getString())) return;
		var label = screen instanceof BackupConfirmScreen ? new TranslatableComponent("selectWorld.backupJoinSkipButton") : CommonComponents.GUI_PROCEED;
		//? }
		for (var child : screen.children()) {
			if (child instanceof Button button && button.active && button.getMessage().getString().equals(label.getString())) {
				System.out.println("QA: accepting experimental world prompt for " + name);
				button.onPress();
				return;
			}
		}
	}

	//? if <1.18 {
	/*
	static void create(Minecraft client, String name) throws Exception {
		var dir = client.gameDirectory.toPath().toRealPath();
		if (!dir.equals(Path.of(System.getProperty("hibari.expectedGameDirectory")).toRealPath()) || !name.startsWith("qa-")
				|| Files.exists(dir.resolve("saves").resolve(name))) throw new AssertionError(dir + ": " + name);
		client.options.renderDistance = 6;

		var access = RegistryAccess.builtin();
		var biomes = access.registryOrThrow(Registry.BIOME_REGISTRY);
		var flat = new FlatLevelSource(FlatLevelGeneratorSettings.getDefault(biomes));
		var dimensions = WorldGenSettings.withOverworld(access.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY),
				WorldGenSettings.makeDefault(access.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY), biomes, access.registryOrThrow(Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)).dimensions(), flat);
		client.createLevel(name, new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), DataPackConfig.DEFAULT),
				access, new WorldGenSettings(12345L, false, false, dimensions));
	}

	// Original MTR lacks YMTR's getRailsMap(). Preserve deterministic platform IDs for the fixtures.
	*/
	//? } else if 1.19.4 {
	//? } else {
	static void create(Minecraft client, String name) throws Exception {
		var dir = client.gameDirectory.toPath().toRealPath();
		if (!dir.equals(Path.of(System.getProperty("hibari.expectedGameDirectory")).toRealPath()) || !name.startsWith("qa-")
				|| Files.exists(dir.resolve("saves").resolve(name))) throw new AssertionError(dir + ": " + name);
		client.options.renderDistance = 6;
		client.options.simulationDistance = 6;
		var access = RegistryAccess.builtinCopy();
		var structures = access.registryOrThrow(Registry.STRUCTURE_SET_REGISTRY);
		var flat = new FlatLevelSource(structures, FlatLevelGeneratorSettings.getDefault(access.registryOrThrow(Registry.BIOME_REGISTRY), structures));
		var dimensions = WorldGenSettings.withOverworld(access.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY),
				WorldGenSettings.makeDefault(access).dimensions(), flat);
		client.createLevel(name, new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), DataPackConfig.DEFAULT),
				access, new WorldGenSettings(12345L, false, false, dimensions));
	}

	// Original MTR lacks YMTR's getRailsMap(). Preserve deterministic platform IDs for the fixtures.
	//? }
	@SuppressWarnings("unchecked")
	static Map<BlockPos, Map<BlockPos, Rail>> rails(RailwayData railway) {
		try {
			var field = RailwayData.class.getDeclaredField("rails");
			field.setAccessible(true);
			return (Map<BlockPos, Map<BlockPos, Rail>>) field.get(railway);
		} catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
	}
}
