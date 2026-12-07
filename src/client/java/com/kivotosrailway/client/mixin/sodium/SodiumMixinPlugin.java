package com.kivotosrailway.client.mixin.sodium;

import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Keeps the Sodium-only mixin optional for clients that do not have Sodium. */
public final class SodiumMixinPlugin implements IMixinConfigPlugin {
	private boolean enabled;

	@Override
	public void onLoad(String mixinPackage) {
		enabled = FabricLoader.getInstance().isModLoaded("sodium");
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		return enabled;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, org.objectweb.asm.tree.ClassNode targetClass,
			String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, org.objectweb.asm.tree.ClassNode targetClass,
			String mixinClassName, IMixinInfo mixinInfo) {
	}
}
