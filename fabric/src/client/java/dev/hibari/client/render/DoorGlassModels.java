package dev.hibari.client.render;

import dev.hibari.HibariRailworksMod;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;

public final class DoorGlassModels {
	private DoorGlassModels() { }

	public static BakedModel wrap(ResourceLocation id, BakedModel model) {
		if (model == null || !id.getNamespace().equals(HibariRailworksMod.MOD_ID)) {
			return model;
		}
		if ((id.getPath().startsWith("block/railway/hoshino-railway-platform-door/hoshino_psd_glass_")
				|| id.getPath().startsWith("block/railway/tokyu-railway-platform-door/tokyu_psd_glass_")
				|| id.getPath().startsWith("block/railway/guangzhou-railway-platform-door/guangzhou_psd_glass_"))
				&& id.getPath().endsWith("_full")) {
			return new HoshinoPsdLayeredModel(model);
		}
		if (id.getPath().startsWith("block/railway/lanzhou-railway-platform-door/lanzhou_")
				&& (id.getPath().contains("glass_lower") || id.getPath().contains("glass_upper")
				|| id.getPath().contains("end_lower") || id.getPath().contains("end_upper"))) {
			return new LanzhouPsdLayeredModel(model);
		}
		return model;
	}
}
