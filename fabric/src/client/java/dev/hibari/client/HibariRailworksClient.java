package dev.hibari.client;

import dev.hibari.client.network.DoorLampClient;
import dev.hibari.client.network.DoorNumberClient;
import dev.hibari.client.render.YmtrClientInitializer;

import dev.hibari.HibariRailworksMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
//? if <1.19 {
/*
import net.minecraft.core.Registry;
*/
//? } else {
import net.minecraft.core.registries.BuiltInRegistries;
//? }
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class HibariRailworksClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// Only the 1.20.1 build bundles this pack. Its filter targets just mtr:font/mtr.json.
		var mod = FabricLoader.getInstance().getModContainer(HibariRailworksMod.MOD_ID).orElseThrow();
		var fontPack = new ResourceLocation(HibariRailworksMod.MOD_ID, "hibari-ymtr-font-compat");
		if (mod.findPath("resourcepacks/" + fontPack.getPath() + "/pack.mcmeta").isPresent()) {
			ResourceManagerHelper.registerBuiltinResourcePack(fontPack, mod, ResourcePackActivationType.ALWAYS_ENABLED);
		}
		DoorNumberClient.register();
		DoorLampClient.register();
		ItemTooltipCallback.EVENT.register((stack, context, lines) -> {
			//? if <1.19 {
			/*
			final ResourceLocation id = Registry.ITEM.getKey(stack.getItem());
			*/
			//? } else {
			final ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
			//? }
			if (!HibariRailworksMod.MOD_ID.equals(id.getNamespace())) return;
			if (switch (id.getPath()) {
				case "lanzhou_psd_door", "lanzhou_psd_glass", "lanzhou_psd_glass_end" -> true;
				default -> false;
			//? if <1.19 {
			/*
			}) lines.add(new net.minecraft.network.chat.TranslatableComponent("tooltip." + HibariRailworksMod.MOD_ID + ".experimental")
			*/
			//? } else {
			}) lines.add(Component.translatable("tooltip." + HibariRailworksMod.MOD_ID + ".experimental")
			//? }
					.withStyle(ChatFormatting.GOLD));
		});
		new YmtrClientInitializer().onInitializeClient();
	}
}
