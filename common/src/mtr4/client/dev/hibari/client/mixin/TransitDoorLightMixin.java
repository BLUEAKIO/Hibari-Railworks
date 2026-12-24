package dev.hibari.client.mixin;

import dev.hibari.client.render.TransitDoorWarnings;
import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import org.mtr.mapping.holder.Identifier;
import org.mtr.mapping.holder.Vector3d;
import org.mtr.mapping.mapper.GraphicsHolder;
import org.mtr.mod.block.BlockPSDAPGDoorBase.BlockEntityBase;
import org.mtr.mod.render.MainRenderer;
import org.mtr.mod.render.QueuedRenderLayer;
import org.mtr.mod.render.RenderPSDAPGDoor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.BiConsumer;

@Mixin(value = RenderPSDAPGDoor.class, remap = false)
abstract class TransitDoorLightMixin {
	private static final String RENDER = "render(Lorg/mtr/mod/block/BlockPSDAPGDoorBase$BlockEntityBase;FLorg/mtr/mapping/mapper/GraphicsHolder;II)V";
	private static final String QUEUE = "Lorg/mtr/mod/render/MainRenderer;scheduleRender(Lorg/mtr/mapping/holder/Identifier;ZLorg/mtr/mod/render/QueuedRenderLayer;Ljava/util/function/BiConsumer;)V";

	@Redirect(method = RENDER, at = @At(value = "INVOKE", target = QUEUE, ordinal = 0))
	private void hibarirail$fullLight(Identifier identifier, boolean flip, QueuedRenderLayer layer, BiConsumer<GraphicsHolder, Vector3d> render, BlockEntityBase entity) {
		hibarirail$queue(identifier, flip, layer, render, entity, "light_", QueuedRenderLayer.LIGHT);
	}

	@Redirect(method = RENDER, at = @At(value = "INVOKE", target = QUEUE, ordinal = 2))
	private void hibarirail$halfLight(Identifier identifier, boolean flip, QueuedRenderLayer layer, BiConsumer<GraphicsHolder, Vector3d> render, BlockEntityBase entity) {
		hibarirail$queue(identifier, flip, layer, render, entity, "apg_door_light_", QueuedRenderLayer.LIGHT_TRANSLUCENT);
	}

	@Unique
	private static void hibarirail$queue(Identifier identifier, boolean flip, QueuedRenderLayer layer, BiConsumer<GraphicsHolder, Vector3d> render, BlockEntityBase entity, String prefix, QueuedRenderLayer active) {
		if (entity instanceof DoorEntity door) {
			boolean ordinary = layer == active;
			boolean lit = TransitDoorWarnings.nativeLamp(door, ordinary);
			if (lit != ordinary) {
				MainRenderer.scheduleRender(new Identifier("mtr:textures/block/" + prefix + (lit ? "on.png" : "off.png")), flip, lit ? active : QueuedRenderLayer.EXTERIOR, render);
				return;
			}
		}
		MainRenderer.scheduleRender(identifier, flip, layer, render);
	}
}
