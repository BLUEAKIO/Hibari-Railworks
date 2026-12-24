package dev.hibari.client.mtr4;

import dev.hibari.client.render.TransitDoorRenderer;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.PlatformDesign;
import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import dev.hibari.door.HibariRailworksFacilities.GlassEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.Block;
import org.mtr.mod.block.BlockPSDAPGGlassBase;
import org.mtr.mapping.mapper.BlockEntityRenderer.Argument;
import org.mtr.mod.render.RenderAPGGlass;
import org.mtr.mod.render.RenderPSDAPGDoor;

public final class TransitRenderers {
	private TransitRenderers() { }

	public static BlockEntityRendererProvider<DoorEntity> door(PlatformDesign design) {
		return context -> new TransitDoorRenderer(design, switch (design) {
			case DEFAULT -> new RenderPSDAPGDoor<>(new Argument(context), 0);
			case DEFAULT_APG -> new RenderPSDAPGDoor<>(new Argument(context), 2);
			default -> null;
		});
	}

	public static boolean layered(Block block) {
		if (!(block instanceof BlockPSDAPGGlassBase)) return false;
		return switch (HibariRailworksFacilities.design(block)) {
			case HOSHINO, GUANGZHOU, TOKYU, LANZHOU -> true;
			default -> false;
		};
	}

	@SuppressWarnings("unchecked")
	public static BlockEntityRenderer<GlassEntity> glass(Context context) {
		BlockEntityRenderer<?> renderer = new RenderAPGGlass(new Argument(context));
		return (BlockEntityRenderer<GlassEntity>) renderer;
	}
}
