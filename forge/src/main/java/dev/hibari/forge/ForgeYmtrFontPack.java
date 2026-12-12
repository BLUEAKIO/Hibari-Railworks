package dev.hibari.forge;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.event.AddPackFindersEvent;

import java.io.IOException;
import java.io.InputStream;
import java.util.Set;

/** Forge cannot parse YMTR's legacy_unicode provider. Mask only that font JSON. */
final class ForgeYmtrFontPack extends AbstractPackResources {
	private static final String ID = "hibarirail_ymtr_font_compat";
	private static final String ROOT = "hibari-ymtr-font-compat/";
	private static final ResourceLocation FONT = new ResourceLocation("mtr", "font/mtr.json");

	private ForgeYmtrFontPack(String name) {
		super(name, true);
	}

	static void addPack(AddPackFindersEvent event) {
		if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
		event.addRepositorySource(consumer -> {
			Pack pack = Pack.readMetaAndCreate(ID, Component.literal("Hibari YMTR font compatibility"),
					true, ForgeYmtrFontPack::new, PackType.CLIENT_RESOURCES,
					Pack.Position.TOP, PackSource.BUILT_IN);
			if (pack == null) throw new IllegalStateException("Cannot load Hibari YMTR font compatibility pack");
			consumer.accept(pack);
		});
	}

	@Override
	public IoSupplier<InputStream> getRootResource(String... names) {
		return names.length == 1 && "pack.mcmeta".equals(names[0]) ? resource(ROOT + "pack.mcmeta") : null;
	}

	@Override
	public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
		return type == PackType.CLIENT_RESOURCES && FONT.equals(id)
				? resource(ROOT + "assets/mtr/font/mtr.json") : null;
	}

	@Override
	public void listResources(PackType type, String namespace, String prefix, ResourceOutput output) {
		if (type == PackType.CLIENT_RESOURCES && "mtr".equals(namespace)
				&& FONT.getPath().startsWith(prefix)) {
			output.accept(FONT, resource(ROOT + "assets/mtr/font/mtr.json"));
		}
	}

	@Override
	public Set<String> getNamespaces(PackType type) {
		return type == PackType.CLIENT_RESOURCES ? Set.of("mtr") : Set.of();
	}

	@Override
	public void close() {
	}

	private static IoSupplier<InputStream> resource(String name) {
		return () -> {
			InputStream stream = ForgeYmtrFontPack.class.getClassLoader().getResourceAsStream(name);
			if (stream == null) throw new IOException("Missing bundled resource " + name);
			return stream;
		};
	}
}
