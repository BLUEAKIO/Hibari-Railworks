package dev.hibari.forge.network.compat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

import java.util.concurrent.CompletableFuture;

public final class NetworkEvent {
	private NetworkEvent() { }

	public static final class Context {
		private final CustomPayloadEvent.Context delegate;

		Context(CustomPayloadEvent.Context delegate) { this.delegate = delegate; }

		public ServerPlayer getSender() { return delegate.getSender(); }
		public CompletableFuture<Void> enqueueWork(Runnable action) { return delegate.enqueueWork(action); }
		public void setPacketHandled(boolean handled) { delegate.setPacketHandled(handled); }
	}
}
