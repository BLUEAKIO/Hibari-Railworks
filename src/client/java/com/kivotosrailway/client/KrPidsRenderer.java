package com.kivotosrailway.client;

import com.kivotosrailway.KrPidsBlock;
import com.kivotosrailway.KrPidsBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import mtr.client.ClientData;
import mtr.data.PIDSType;
import mtr.data.Route;
import mtr.data.ScheduleEntry;
import mtr.render.RenderPIDS;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;

/** Physical double-screen PIDS with two live YMTR schedule rows on each face. */
public final class KrPidsRenderer implements BlockEntityRenderer<KrPidsBlockEntity> {
    private static final int WHITE = 0xF5F9FA;
    private static final int CYAN = 0x66DCE2;
    private static final int YELLOW = 0xFFE17B;
    private static final float SCREEN_SCALE = 1F / 150F;
    private static final ResourceLocation SCREEN_BACKGROUND = new ResourceLocation("minecraft",
            "textures/block/black_concrete.png");
    private final RenderPIDS<KrPidsBlockEntity> schedules;

    public KrPidsRenderer(BlockEntityRendererProvider.Context context) {
        // Reuse YMTR's station/platform selection and schedule filtering. Its flat renderer is not drawn.
        schedules = new RenderPIDS<>(context.getBlockEntityRenderDispatcher(), 2, 1,
                0, 0, 0, 16, 28, false, false, PIDSType.PIDS, WHITE, YELLOW);
    }

    @Override
    public void render(KrPidsBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        final BlockState state = entity.getBlockState();
        if (!(state.getBlock() instanceof KrPidsBlock)) return;
        final Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        // YMTR's two-block placement gives the halves opposing facings. Draw the full model only once.
        if (facing != Direction.NORTH && facing != Direction.EAST) return;
        if (entity.getLevel() == null || !(entity.getLevel().getBlockState(entity.getBlockPos().relative(facing))
                .getBlock() instanceof KrPidsBlock)) return;

        final List<ScheduleEntry> entries = schedules.getSchedules(entity, entity.getBlockPos(), new HashMap<>());
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        if (facing == Direction.NORTH) {
            pose.translate(0, 0, -0.5);
        } else {
            pose.translate(0.5, 0, 0);
            pose.mulPose(Axis.YP.rotationDegrees(90));
        }
        KrPidsGeometry.render(pose, buffers, light, overlay);
        renderScreen(pose, buffers, entity, entries, true);
        renderScreen(pose, buffers, entity, entries, false);
        pose.popPose();
    }

    private static void renderScreen(PoseStack pose, MultiBufferSource buffers, KrPidsBlockEntity entity,
            List<ScheduleEntry> entries, boolean right) {
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(right ? 15 : -15));
        pose.translate((right ? 4.02 : -4.02) / 16D, 15.4 / 16D, (right ? 13.8 : -13.8) / 16D);
        pose.mulPose(Axis.YP.rotationDegrees(right ? 90 : -90));
        pose.scale(SCREEN_SCALE, -SCREEN_SCALE, SCREEN_SCALE);
        drawBackground(pose, buffers);
        final Font font = Minecraft.getInstance().font;
        draw(pose, buffers, font, Component.translatable("pids.hibarirail.next_trains").getString(),
                10, 8, 1.55F, 235, CYAN);
        final int pageOffset = Math.max(0, entity.getDisplayPage()) * 2;
        if (pageOffset >= entries.size() && entity.getMessage(0).isBlank() && entity.getMessage(1).isBlank()) {
            draw(pose, buffers, font, Component.translatable("pids.hibarirail.no_arrivals").getString(),
                    10, 66, 1.6F, 235, WHITE);
        } else {
            for (int i = 0; i < 2; i++) {
                final ScheduleEntry entry = !entity.getHideArrival(i) && pageOffset + i < entries.size()
                        ? entries.get(pageOffset + i) : null;
                final Route route = entry == null ? null : ClientData.DATA_CACHE.routeIdMap.get(entry.routeId);
                final String message = entity.getMessage(i);
                final int y = 37 + i * 57;
                if (route == null) {
                    if (!message.isBlank()) draw(pose, buffers, font, firstName(message), 10, y + 13, 1.55F, 228, WHITE);
                    continue;
                }
                final String routeName = KrLineIdentity.displayName(route);
                final String destination = message.isBlank()
                        ? firstName(ClientData.DATA_CACHE.getFormattedRouteDestination(
                                route, entry.currentStationIndex, "")) : firstName(message);
                final long seconds = Math.max(0, (entry.arrivalMillis - System.currentTimeMillis()) / 1000);
                final String arrival = seconds == 0
                        ? Component.translatable("pids.hibarirail.arriving").getString()
                        : Component.translatable("pids.hibarirail.minutes", Math.max(1, (seconds + 59) / 60)).getString();
                draw(pose, buffers, font, routeName, 10, y, 1.25F, 225, CYAN);
                draw(pose, buffers, font, destination, 10, y + 15, 1.7F, 228, WHITE);
                draw(pose, buffers, font, arrival, 10, y + 35, 1.25F, 225, YELLOW);
            }
        }
        pose.popPose();
    }

    private static void drawBackground(PoseStack pose, MultiBufferSource buffers) {
        final VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(SCREEN_BACKGROUND));
        final PoseStack.Pose matrix = pose.last();
        backgroundVertex(vertices, matrix, 2, 1, 0, 0);
        backgroundVertex(vertices, matrix, 252, 1, 1, 0);
        backgroundVertex(vertices, matrix, 252, 140, 1, 1);
        backgroundVertex(vertices, matrix, 2, 140, 0, 1);
    }

    private static void backgroundVertex(VertexConsumer vertices, PoseStack.Pose pose,
            float x, float y, float u, float v) {
        vertices.vertex(pose.pose(), x, y, 0).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(0).uv2(0xF000F0).normal(pose.normal(), 0, 0, 1).endVertex();
    }

    private static String firstName(String name) {
        if (name == null || name.isBlank()) return "—";
        final String first = name.split("\\|", 2)[0].trim();
        return first.isEmpty() ? "—" : first;
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, Font font, String text,
            float x, float y, float preferredScale, float availableWidth, int color) {
        if (text.isEmpty()) return;
        final float scale = Math.min(preferredScale, availableWidth / Math.max(1, font.width(text)));
        pose.pushPose();
        pose.translate(x, y, 0.25);
        pose.scale(scale, scale, scale);
        font.drawInBatch(text, 0, 0, color, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, 0xF000F0);
        pose.popPose();
    }
}
