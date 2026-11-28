package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class KivotosRailwayClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KrDoorNumberClient.register();
		ItemTooltipCallback.EVENT.register((stack, context, lines) -> {
			final ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
			if (!KivotosRailwayMod.MOD_ID.equals(id.getNamespace())) return;
			if (switch (id.getPath()) {
				case "lanzhou_psd_door", "lanzhou_psd_glass", "lanzhou_psd_glass_end",
						"guangzhou_psd_door_2017", "guangzhou_psd_glass_2017", "guangzhou_psd_glass_end_2017",
						"guangzhou_psd_glass_color_strip_2017" -> true;
				default -> false;
			}) lines.add(Component.translatable("tooltip." + KivotosRailwayMod.MOD_ID + ".experimental")
					.withStyle(ChatFormatting.GOLD));
		});
		new KrYmtrClientInitializer().onInitializeClient();
	}
}
