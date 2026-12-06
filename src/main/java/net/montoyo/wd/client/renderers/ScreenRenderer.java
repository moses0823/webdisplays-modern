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
import net.montoyo.wd.client.ClientProxy;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.entity.ScreenData;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;

import java.util.ArrayList;
import java.util.List;

public class ScreenRenderer implements BlockEntityRenderer<ScreenBlockEntity, ScreenRenderer.ScreenRenderState> {

	private static final int FULL_BRIGHT = 0xF000F0;
	private static final long DIAG_INTERVAL_MS = 5000L;
	private long lastDiag;
	private String lastDiagKey = "";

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

			if (scr == null)
				continue;

			Identifier tex;

			if (scr.browser == null) {
				diagnose("nobrowser@" + be.getBlockPos() + "/" + scr.side, "screen at %s side %s has no browser yet (MCEF not ready or out of range)", be.getBlockPos().toString(), scr.side.toString());
				tex = ClientProxy.fallbackTexture();
			} else {
				tex = scr.browser.getTextureId();
				if (tex == null)
					continue;

				if (!scr.browser.hasTexture())
					diagnose("notex@" + be.getBlockPos() + "/" + scr.side, "browser for screen at %s side %s exists but CEF has not delivered a frame yet", be.getBlockPos().toString(), scr.side.toString());
			}

			ScreenInfo info = new ScreenInfo();
			info.texture = tex;
			info.side = scr.side;
			info.sizeX = scr.size.x;
			info.sizeY = scr.size.y;
			info.rotation = scr.rotation;
			// The original renderer disabled lighting and the lightmap for screens, so a
			// browser image is always drawn at full brightness instead of being darkened
			// by the light level of the block it is attached to.
			info.light = FULL_BRIGHT;
			state.screens.add(info);
		}
	}

	private void diagnose(String key, String fmt, Object... args) {
		long now = System.currentTimeMillis();
		if (now - lastDiag < DIAG_INTERVAL_MS && key.equals(lastDiagKey))
			return;

		lastDiag = now;
		lastDiagKey = key;
		net.montoyo.wd.utilities.Log.warning(fmt, args);
	}

	@Override
	public void submit(ScreenRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		for (ScreenInfo info : state.screens)
			submitScreen(info, poseStack, collector);
	}

	private void submitScreen(ScreenInfo info, PoseStack poseStack, SubmitNodeCollector collector) {
		// NOTE: RenderTypes.entityTranslucent uses the entity shader, whose vertex stage
		// computes lighting from the vertex NORMAL. A custom quad without normals gets a
		// zero normal, which makes the light mix output black. The text render type only
		// applies the lightmap, so the browser texture is drawn at full brightness.
		RenderType type = RenderTypes.text(info.texture);

		collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> {
			// Same geometry as the original renderer: the master block owns one corner of the
			// screen, and the quad is inset by 2/16 on every edge.
			final float inset = 2.0f / 16.0f;
			final float offset = 0.005f;

			float[] base = baseCorner(info.side);
			float bx = base[0] + info.side.right.x * inset + info.side.up.x * inset + info.side.forward.x * offset;
			float by = base[1] + info.side.right.y * inset + info.side.up.y * inset + info.side.forward.y * offset;
			float bz = base[2] + info.side.right.z * inset + info.side.up.z * inset + info.side.forward.z * offset;

			float spanX = info.sizeX - inset * 2.0f;
			float spanY = info.sizeY - inset * 2.0f;

			float rx = info.side.right.x * spanX;
			float ry = info.side.right.y * spanX;
			float rz = info.side.right.z * spanX;

			float ux = info.side.up.x * spanY;
			float uy = info.side.up.y * spanY;
			float uz = info.side.up.z * spanY;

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
			case BOTTOM -> new float[]{0.0f, 0.0f, 0.0f};
		};
	}
}
