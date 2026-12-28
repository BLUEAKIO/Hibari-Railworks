package dev.hibari.forge.network.compat;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class SimpleChannel {
	private final net.minecraftforge.network.SimpleChannel delegate;

	private SimpleChannel(net.minecraftforge.network.SimpleChannel delegate) { this.delegate = delegate; }

	public static SimpleChannel create(ResourceLocation id, String version) {
		return new SimpleChannel(ChannelBuilder.named(id)
				.networkProtocolVersion(Integer.parseInt(version)).simpleChannel());
	}

	public <M> void registerMessage(int id, Class<M> type, BiConsumer<M, FriendlyByteBuf> encoder,
			Function<FriendlyByteBuf, M> decoder, BiConsumer<M, Supplier<NetworkEvent.Context>> handler,
			Optional<NetworkDirection> direction) {
		delegate.messageBuilder(type, id, direction.orElse(null)).encoder(encoder).decoder(decoder)
				.consumerNetworkThread((BiConsumer<M, CustomPayloadEvent.Context>)
						(packet, context) -> handler.accept(packet, () -> new NetworkEvent.Context(context)))
				.add();
	}

	public void send(PacketDistributor.PacketTarget target, Object packet) { delegate.send(packet, target); }
	public void sendToServer(Object packet) { delegate.send(packet, PacketDistributor.SERVER.noArg()); }
}
