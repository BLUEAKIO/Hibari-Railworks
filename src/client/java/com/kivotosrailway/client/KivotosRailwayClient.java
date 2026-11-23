package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Keep classes linked to YMTR out of the standalone client initialization path. */
public final class KivotosRailwayClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ItemTooltipCallback.EVENT.register((stack, context, lines) -> {
			final ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
			if (!KivotosRailwayMod.MOD_ID.equals(id.getNamespace())) return;
			if (switch (id.getPath()) {
				case "lanzhou_psd_door", "lanzhou_psd_glass", "lanzhou_psd_glass_end" -> true;
				default -> false;
			}) lines.add(Component.translatable("tooltip." + KivotosRailwayMod.MOD_ID + ".experimental")
					.withStyle(ChatFormatting.GOLD));
		});
		if (FabricLoader.getInstance().isModLoaded("mtr")) {
			new KrYmtrClientInitializer().onInitializeClient();
		}
	}
}
