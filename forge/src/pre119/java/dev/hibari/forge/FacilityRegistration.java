package dev.hibari.forge;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.IForgeRegistryEntry;

import java.util.function.Consumer;

/** Forge 40 dispatches separate typed events, before item and entity types can be assembled. */
public final class FacilityRegistration {
	private FacilityRegistration() { }

	public static void listen(IEventBus bus, Consumer<Registry<?>> callback) {
		bus.addGenericListener(Block.class, (RegistryEvent.Register<Block> e) -> callback.accept(Registry.BLOCK));
		bus.addGenericListener(Item.class, (RegistryEvent.Register<Item> e) -> callback.accept(Registry.ITEM));
		bus.addGenericListener(BlockEntityType.class, (RegistryEvent.Register<BlockEntityType<?>> e) -> callback.accept(Registry.BLOCK_ENTITY_TYPE));
	}

	public static <T> void register(Registry<T> registry, ResourceLocation id, T value) {
		((IForgeRegistryEntry<?>) value).setRegistryName(id);
		if (registry == Registry.BLOCK) net.minecraftforge.registries.ForgeRegistries.BLOCKS.register((Block) value);
		else if (registry == Registry.ITEM) net.minecraftforge.registries.ForgeRegistries.ITEMS.register((Item) value);
		else if (registry == Registry.BLOCK_ENTITY_TYPE) net.minecraftforge.registries.ForgeRegistries.BLOCK_ENTITIES.register((BlockEntityType<?>) value);
		else throw new IllegalArgumentException("Unsupported Hibari registry: " + registry);
	}
}
