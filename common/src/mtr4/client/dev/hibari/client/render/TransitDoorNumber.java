package dev.hibari.client.render;

import dev.hibari.client.network.DoorNumberClient;
import dev.hibari.door.HibariRailworksFacilities.CoverEntity;
import dev.hibari.door.number.DoorNumbering;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.mtr.mod.InitClient;
import org.mtr.mod.client.MinecraftClientData;

import java.awt.Font;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.WeakHashMap;

final class TransitDoorNumber {
	private record Badge(String number, int color) { }
	private record Line(int color, long until) { }
	private static final Map<CoverEntity, Line> LINES = new WeakHashMap<>();
	private static final AsyncPsdTextureCache<Badge> BADGES = new AsyncPsdTextureCache<>(
			"guangzhou_door_number_", 128, 7, TransitDoorNumber::compose);
	private static Font regular;
	private static Font latin;

	private TransitDoorNumber() { }

	static void clear() {
		LINES.clear();
		BADGES.invalidate(false, () -> {
			regular = null;
			latin = null;
		});
	}

	private static BufferedImage compose(Badge badge) {
		if (regular == null) regular = font("noto_sans_sc_regular");
		if (latin == null) latin = font("inder_regular");
		return GuangzhouDoorBadge.compose(badge.number(), badge.color(), regular, latin, 2);
	}

	private static Font font(String name) {
		var id = new ResourceLocation("hibarirail", "font/" + name + ".ttf");
		try (var input = BADGES.resources().open(id)) {
			return Font.createFont(Font.TRUETYPE_FONT, input);
		} catch (java.io.IOException | java.awt.FontFormatException failure) {
			return new Font(Font.SANS_SERIF, Font.PLAIN, 20);
		}
	}

	private static int lineColor(CoverEntity cover, long time) {
		Line cached = LINES.get(cover);
		if (cached != null && cached.until() > time) return cached.color();
		LINES.put(cover, new Line(-1, time + 20));
		InitClient.findClosePlatform(new org.mtr.mapping.holder.BlockPos(cover.getBlockPos().below(3)), 5, platform -> {
			for (var route : MinecraftClientData.getInstance().simplifiedRouteIdMap.values()) {
				if (route.getPlatformIndex(platform.getId()) >= 0) {
					LINES.put(cover, new Line(route.getColor() & 0xFFFFFF, time + 20));
					break;
				}
			}
		});
		return LINES.get(cover).color();
	}

	static void render(CoverEntity cover, Direction facing, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		if (!(cover.getLevel() instanceof ClientLevel level)) return;
		AsyncPsdTextureCache.uploadOne();
		String label = DoorNumberClient.numberAt(level, cover.getBlockPos().below(2));
		if (label.isBlank()) return;
		int color = lineColor(cover, level.getGameTime());
		if (color < 0) return;
		var texture = BADGES.get(new Badge(DoorNumbering.guangzhouDisplayNumber(label), color));
		if (texture == null) return;
		poses.pushPose();
		poses.translate(0.5, 1, 0.5);
		poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		poses.mulPose(Axis.ZP.rotationDegrees(180));
		poses.translate(-0.5 + 722D / 640, 544D / 640, 2D / 16 - 0.011);
		var pose = poses.last();
		var vertices = buffers.getBuffer(RenderType.entityCutout(texture));
		for (int index = 0; index < 4; index++) {
			float horizontal = index >= 2 ? 1 : 0;
			float vertical = index == 1 || index == 2 ? 1 : 0;
			vertices.vertex(pose.pose(), horizontal * 56 / 640, vertical * 56 / 640, 0).color(255, 255, 255, 255)
					.uv(horizontal, vertical).overlayCoords(overlay).uv2(light).normal(pose.normal(), 0, 0, -1).endVertex();
		}
		poses.popPose();
	}
}
