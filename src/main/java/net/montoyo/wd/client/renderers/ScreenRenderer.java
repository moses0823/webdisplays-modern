/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the screen renderer: draws each side's browser texture as a quad
 * using the new SubmitNodeCollector based block entity render pipeline.
 */

package net.montoyo.wd.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.entity.ScreenData;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;

import java.util.ArrayList;
import java.util.List;

public class ScreenRenderer implements BlockEntityRenderer<ScreenBlockEntity, ScreenRenderer.ScreenRenderState> {

	public static class ScreenInfo {
		public Identifier texture;
		public BlockSide side;
		public int sizeX;
		public int sizeY;
		public Rotation rotation;
		public int light;
	}

	public static class ScreenRenderState extends BlockEntityRenderState {
		public final List<ScreenInfo> screens = new ArrayList<>();
	}

	public ScreenRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context ctx) {
	}

	@Override
	public ScreenRenderState createRenderState() {
		return new ScreenRenderState();
	}

	@Override
	public void extractRenderState(ScreenBlockEntity be, ScreenRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
		BlockEntityRenderState.extractBase(be, state, breakProgress);
		state.screens.clear();

		int count = be.screenCount();

		for (int i = 0; i < count; i++) {
			ScreenData scr = be.getScreen(i);

			if (scr == null || scr.browser == null || scr.browser.getTextureId() == null)
				continue;

			ScreenInfo info = new ScreenInfo();
			info.texture = scr.browser.getTextureId();
			info.side = scr.side;
			info.sizeX = scr.size.x;
			info.sizeY = scr.size.y;
			info.rotation = scr.rotation;
			info.light = state.lightCoords;
			state.screens.add(info);
		}
	}

	@Override
	public void submit(ScreenRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		for (ScreenInfo info : state.screens)
			submitScreen(info, poseStack, collector);
	}

	private void submitScreen(ScreenInfo info, PoseStack poseStack, SubmitNodeCollector collector) {
		RenderType type = RenderTypes.entityTranslucent(info.texture);

		collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> {
			float[] base = baseCorner(info.side);
			float bx = base[0] + info.side.forward.x * 0.01f;
			float by = base[1] + info.side.forward.y * 0.01f;
			float bz = base[2] + info.side.forward.z * 0.01f;

			float rx = info.side.right.x * info.sizeX;
			float ry = info.side.right.y * info.sizeX;
			float rz = info.side.right.z * info.sizeX;

			float ux = info.side.up.x * info.sizeY;
			float uy = info.side.up.y * info.sizeY;
			float uz = info.side.up.z * info.sizeY;

			// Front face
			vertex(buffer, pose, bx, by, bz, uv(info.rotation, 0.0f, 1.0f), info.light);
			vertex(buffer, pose, bx + rx, by + ry, bz + rz, uv(info.rotation, 1.0f, 1.0f), info.light);
			vertex(buffer, pose, bx + rx + ux, by + ry + uy, bz + rz + uz, uv(info.rotation, 1.0f, 0.0f), info.light);
			vertex(buffer, pose, bx + ux, by + uy, bz + uz, uv(info.rotation, 0.0f, 0.0f), info.light);

			// Back face (in case culling is enabled for this render type)
			vertex(buffer, pose, bx + ux, by + uy, bz + uz, uv(info.rotation, 0.0f, 0.0f), info.light);
			vertex(buffer, pose, bx + rx + ux, by + ry + uy, bz + rz + uz, uv(info.rotation, 1.0f, 0.0f), info.light);
			vertex(buffer, pose, bx + rx, by + ry, bz + rz, uv(info.rotation, 1.0f, 1.0f), info.light);
			vertex(buffer, pose, bx, by, bz, uv(info.rotation, 0.0f, 1.0f), info.light);
		});
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float[] uv, int light) {
		buffer.addVertex(pose, x, y, z).setColor(0xFFFFFFFF).setUv(uv[0], uv[1]).setLight(light);
	}

	private static float[] uv(Rotation rot, float u, float v) {
		return switch (rot) {
			case ROT_90 -> new float[]{v, 1.0f - u};
			case ROT_180 -> new float[]{1.0f - u, 1.0f - v};
			case ROT_270 -> new float[]{1.0f - v, u};
			default -> new float[]{u, v};
		};
	}

	private static float[] baseCorner(BlockSide side) {
		return switch (side) {
			case NORTH -> new float[]{1.0f, 0.0f, 0.0f};
			case SOUTH -> new float[]{0.0f, 0.0f, 1.0f};
			case WEST -> new float[]{0.0f, 0.0f, 0.0f};
			case EAST -> new float[]{1.0f, 0.0f, 1.0f};
			case TOP -> new float[]{0.0f, 1.0f, 1.0f};
			case BOTTOM -> new float[]{0.0f, 0.0f, 1.0f};
		};
	}
}
