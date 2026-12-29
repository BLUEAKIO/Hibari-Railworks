package dev.hibari.forge;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.PrimaryLevelData;
//? if <1.18 {
/*
import net.minecraftforge.fmlserverevents.FMLServerAboutToStartEvent;
*/
//? } else {
import net.minecraftforge.event.server.ServerAboutToStartEvent;
//? }
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

/** Removes only unavailable Extshape recipes from a Fabric world's saved recipe books. */
final class LegacyExtshapeRecipeMigration {
	private static final Logger LOGGER = LoggerFactory.getLogger(LegacyExtshapeRecipeMigration.class);
	private static final String BACKUP_SUFFIX = ".hibari-extshape-recipes.bak";

	private LegacyExtshapeRecipeMigration() {
	}

	//? if <1.18 {
	/*
	static void onServerAboutToStart(FMLServerAboutToStartEvent event) {
	*/
	//? } else {
	static void onServerAboutToStart(ServerAboutToStartEvent event) {
	//? }
		MinecraftServer server = event.getServer();
		RecipeManager recipes = server.getRecipeManager();
		int removed = 0;
		int changedFiles = 0;

		// Integrated worlds also keep their last local player inside level.dat.
		if (server.getWorldData() instanceof PrimaryLevelData data) {
			CompoundTag player = data.getLoadedPlayerTag();
			if (player != null) {
				CompoundTag cleaned = player.copy();
				int count = removeUnavailableRecipes(cleaned, recipes);
				if (count > 0) {
					try {
						backup(server.getWorldPath(LevelResource.LEVEL_DATA_FILE));
						player.put("recipeBook", cleaned.getCompound("recipeBook"));
						removed += count;
					} catch (IOException exception) {
						LOGGER.error("Cannot back up level.dat before cleaning old Extshape recipes", exception);
					}
				}
			}
		}

		Path playerDirectory = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
		if (Files.isDirectory(playerDirectory)) {
			try (Stream<Path> files = Files.list(playerDirectory)) {
				for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".dat")).toList()) {
					try {
						CompoundTag player = NbtIo.readCompressed(file.toFile());
						int count = removeUnavailableRecipes(player, recipes);
						if (count == 0) continue;
						backup(file);
						writeAtomically(file, player);
						removed += count;
						changedFiles++;
					} catch (IOException exception) {
						LOGGER.error("Cannot clean old Extshape recipes in {}", file, exception);
					}
				}
			} catch (IOException exception) {
				LOGGER.error("Cannot list player data in {}", playerDirectory, exception);
			}
		}
		if (removed > 0) {
			LOGGER.info("Removed {} unavailable Extshape recipe-book entries from level.dat and {} player files; originals backed up", removed, changedFiles);
		}
	}

	private static int removeUnavailableRecipes(CompoundTag player, RecipeManager recipes) {
		if (!player.contains("recipeBook", Tag.TAG_COMPOUND)) return 0;
		CompoundTag book = player.getCompound("recipeBook");
		return filterList(book, "recipes", recipes) + filterList(book, "toBeDisplayed", recipes);
	}

	private static int filterList(CompoundTag book, String key, RecipeManager recipes) {
		if (!book.contains(key, Tag.TAG_LIST)) return 0;
		ListTag original = book.getList(key, Tag.TAG_STRING);
		ListTag retained = new ListTag();
		int removed = 0;
		for (Tag tag : original) {
			String id = ((StringTag) tag).getAsString();
			ResourceLocation recipeId = ResourceLocation.tryParse(id);
			if (id.startsWith("extshape:") && (recipeId == null || recipes.byKey(recipeId).isEmpty())) {
				removed++;
			} else {
				retained.add(tag.copy());
			}
		}
		if (removed > 0) book.put(key, retained);
		return removed;
	}

	private static void backup(Path file) throws IOException {
		Path backup = file.resolveSibling(file.getFileName() + BACKUP_SUFFIX);
		for (int index = 1; Files.exists(backup); index++) {
			if (Files.mismatch(file, backup) == -1) return;
			backup = file.resolveSibling(file.getFileName() + BACKUP_SUFFIX + "." + index);
		}
		Path temporary = Files.createTempFile(file.getParent(), BACKUP_SUFFIX, ".tmp");
		try {
			Files.copy(file, temporary, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
			if (Files.mismatch(file, temporary) != -1) throw new IOException("Backup verification failed: " + file);
			Files.move(temporary, backup);
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	private static void writeAtomically(Path file, CompoundTag data) throws IOException {
		Path temporary = Files.createTempFile(file.getParent(), BACKUP_SUFFIX, ".tmp");
		try {
			NbtIo.writeCompressed(data, temporary.toFile());
			try {
				Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
	}
}
