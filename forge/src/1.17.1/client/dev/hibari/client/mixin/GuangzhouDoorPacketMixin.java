package dev.hibari.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class GuangzhouDoorPacketMixin {
	@Inject(method = "handleBlockEntityData", at = @At("HEAD"), cancellable = true)
	private void skipUnloadedDoorUpdate(ClientboundBlockEntityDataPacket packet, CallbackInfo callback) {
		var client = Minecraft.getInstance();
		if (!client.isSameThread() || client.level == null || client.getConnection() != (Object) this) return;
		var tag = packet.getTag();
		if (tag == null || !"hibarirail:guangzhou_psd_door_2017".equals(tag.getString("id"))) return;
		var pos = packet.getPos();
		if (client.level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) == null) {
			callback.cancel();
		}
	}
}
