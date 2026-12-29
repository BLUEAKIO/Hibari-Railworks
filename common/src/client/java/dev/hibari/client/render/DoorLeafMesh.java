package dev.hibari.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
//? if <1.19 {
/*
import java.util.Random;
*/
//? } else {
import net.minecraft.util.RandomSource;
//? }
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
//? if <1.19 {
/*
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
*/
//? } else {
import org.joml.Vector3f;
//? }

import java.util.Arrays;
import java.util.List;

/** Render-thread data for one baked leaf. Only geometry survives between draws. */
final class DoorLeafMesh {
	private static final Direction[] DIRECTIONS = Direction.values();
	private final DoorLeafModel.Parts parts;
	private final Face[] frame;
	private final Face[] glass;
	//? if <1.19 {
	/*
	private final Random random = new Random();
	*/
	//? } else {
	private final RandomSource random = RandomSource.create();
	//? }
	private final int[] neighborLight = new int[DIRECTIONS.length];
	//? if <1.19 {
	/*
	private final Vector4f position = new Vector4f();
	*/
	//? } else {
	private final Vector3f position = new Vector3f();
	//? }
	private final Vector3f normal = new Vector3f();

	DoorLeafMesh(BakedModel source, boolean lanzhou, boolean upper) {
		parts = DoorLeafModel.split(source, lanzhou, upper);
		boolean simple = source.getClass() == SimpleBakedModel.class && !source.useAmbientOcclusion();
		if (simple) {
			for (Direction side : DIRECTIONS) {
				if (!source.getQuads(null, side, random).isEmpty()) simple = false;
			}
		}
		frame = simple ? bake(parts.frame().getQuads(null, null, random)) : null;
		glass = simple ? bake(parts.pane().getQuads(null, null, random)) : null;
	}

	BakedModel source() { return parts.source(); }

	private record Face(Direction direction, boolean shade, boolean boundary, float[] vertices) { }

	// The built-in leaves have flat, untinted, unculled faces. Keep vanilla's renderer
	// for resource packs that need AO, tinting, cull faces or a custom vertex format.
	private static Face[] bake(List<BakedQuad> quads) {
		Face[] faces = new Face[quads.size()];
		for (int i = 0; i < faces.length; i++) {
			BakedQuad quad = quads.get(i);
			int[] raw = quad.getVertices();
			if (quad.isTinted() || raw.length != 32) return null;
			Direction direction = quad.getDirection();
			float[] vertices = new float[20];
			float plane = 0;
			for (int v = 0; v < 4; v++) {
				int offset = v * 8;
				if (raw[offset + 3] != -1 || raw[offset + 6] != 0) return null;
				float x = Float.intBitsToFloat(raw[offset]);
				float y = Float.intBitsToFloat(raw[offset + 1]);
				float z = Float.intBitsToFloat(raw[offset + 2]);
				float coordinate = (float) direction.getAxis().choose(x, y, z);
				if (v > 0 && plane != coordinate) return null;
				plane = coordinate;
				vertices[v * 5] = x;
				vertices[v * 5 + 1] = y;
				vertices[v * 5 + 2] = z;
				vertices[v * 5 + 3] = Float.intBitsToFloat(raw[offset + 4]);
				vertices[v * 5 + 4] = Float.intBitsToFloat(raw[offset + 5]);
			}
			// Match ModelBlockRenderer.calculateShape for flat faces, including tall leaves.
			boolean boundary = direction.getAxisDirection() == Direction.AxisDirection.NEGATIVE
					? plane < 0.0001F : plane > 0.9999F;
			faces[i] = new Face(direction, quad.isShade(), boundary, vertices);
		}
		return faces;
	}

	void render(BlockEntity entity, Level level, PoseStack poses, MultiBufferSource buffers,
			int light, int overlay, boolean waist, Direction facing) {
		render(entity.getBlockPos(), entity.getBlockState(), level, poses, buffers, light, overlay, waist ? entity : null, facing);
	}

	void render(BlockPos pos, BlockState state, Level level, PoseStack poses, MultiBufferSource buffers,
			int light, int overlay, BlockEntity waistOwner, Direction facing) {
		//? if <1.19 {
		/*
		boolean fast = frame != null && glass != null && state.getOffset(level, pos).equals(net.minecraft.world.phys.Vec3.ZERO);
		*/
		//? } else {
		boolean fast = frame != null && glass != null && !state.hasOffsetFunction();
		//? }
		boolean full = fast && state.isCollisionShapeFullBlock(level, pos);
		Arrays.fill(neighborLight, -1);
		VertexConsumer frames = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
		if (fast) draw(frame, level, facing, pos, poses.last(), frames, light, overlay, full);
		else vanilla(parts.frame(), level, state, pos, poses, frames, overlay);
		if (waistOwner != null) GuangzhouDoorWaistRenderer.render(waistOwner, poses, buffers, light, overlay);
		// Leave the panes in the shared translucent atlas buffer until all block entities are drawn.
		VertexConsumer panes = buffers.getBuffer(Sheets.translucentCullBlockSheet());
		if (fast) draw(glass, level, facing, pos, poses.last(), panes, light, overlay, full);
		else vanilla(parts.pane(), level, state, pos, poses, panes, overlay);
	}

	private void vanilla(BakedModel model, Level level, BlockState state, BlockPos pos, PoseStack poses,
			VertexConsumer buffer, int overlay) {
		Minecraft.getInstance().getBlockRenderer().getModelRenderer().tesselateBlock(level, model, state,
				pos, poses, buffer, false, random, 42L, overlay);
	}

	// Models face south before the pose rotation. Light and shade use world space;
	// vertex normals below still use model space because the pose already rotates them.
	static Direction worldDirection(Direction local, Direction facing) {
		return switch (local) {
			case SOUTH -> facing;
			case NORTH -> facing.getOpposite();
			case EAST -> facing.getCounterClockWise();
			case WEST -> facing.getClockWise();
			case UP, DOWN -> local;
		};
	}

	private void draw(Face[] faces, Level level, Direction facing, BlockPos pos, PoseStack.Pose pose,
			VertexConsumer buffer, int light, int overlay, boolean full) {
		for (Face face : faces) {
			Direction dir = face.direction();
			Direction world = worldDirection(dir, facing);
			int packed = light; // The dispatcher already sampled the door cell.
			if (full || face.boundary()) {
				int index = world.ordinal();
				if (neighborLight[index] < 0) {
					neighborLight[index] = LevelRenderer.getLightColor(level, pos.relative(world));
				}
				packed = neighborLight[index];
			}
			float shade = level.getShade(world, face.shade());
			//? if <1.19 {
			/*
			normal.set(dir.getStepX(), dir.getStepY(), dir.getStepZ());
			normal.transform(pose.normal());
			*/
			//? } else {
			pose.normal().transform(dir.getStepX(), dir.getStepY(), dir.getStepZ(), normal);
			//? }
			float[] v = face.vertices();
			for (int i = 0; i < v.length; i += 5) {
				//? if <1.19 {
				/*
				position.set(v[i], v[i + 1], v[i + 2], 1);
				position.transform(pose.pose());
				buffer.vertex(position.x(), position.y(), position.z(), shade, shade, shade, 1,
						v[i + 3], v[i + 4], overlay, packed, normal.x(), normal.y(), normal.z());
				*/
				//? } else {
				pose.pose().transformPosition(v[i], v[i + 1], v[i + 2], position);
				buffer.vertex(position.x, position.y, position.z, shade, shade, shade, 1,
						v[i + 3], v[i + 4], overlay, packed, normal.x, normal.y, normal.z);
				//? }
			}
		}
	}
}
