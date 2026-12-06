/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the screen configuration GUI (rotation, resolution, auto volume).
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.montoyo.wd.data.ScreenConfigData;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.server_bound.C2SMessageScreenCtrl;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;
import net.montoyo.wd.utilities.math.Vector2i;

public class GuiScreenConfig extends WDScreen {
	private static final Component TITLE = Component.translatable("gui.webdisplays.screencfg.title");

	private static final int[][] RESOLUTIONS = {
			{854, 480},
			{1280, 720},
			{1920, 1080},
			{2560, 1440}
	};

	private final ScreenConfigData data;
	private Vector2i resolution = new Vector2i(0, 0);
	private Rotation rotation = Rotation.ROT_0;
	private boolean autoVolume;

	public GuiScreenConfig(ScreenConfigData data) {
		super(TITLE, null);
		this.data = data;
	}

	@Override
	protected void init() {
		int cx = width / 2;
		int y = height / 2 - 40;

		Rotation[] rots = Rotation.values();
		for (int i = 0; i < rots.length; i++) {
			Rotation rot = rots[i];
			addRenderableWidget(Button.builder(Component.literal(rot.name()), b -> setRotation(rot))
					.bounds(cx - 200 + i * 100, y, 95, 20).build());
		}

		y += 24;

		for (int i = 0; i < RESOLUTIONS.length; i++) {
			int[] res = RESOLUTIONS[i];
			addRenderableWidget(Button.builder(Component.literal(res[0] + "x" + res[1]), b -> setResolution(new Vector2i(res[0], res[1])))
					.bounds(cx - 200 + i * 100, y, 95, 20).build());
		}

		y += 24;

		addRenderableWidget(Button.builder(Component.translatable("gui.webdisplays.screencfg.autovolume"), b -> setAutoVolume(!autoVolume))
				.bounds(cx - 100, y, 200, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(cx - 50, y + 30, 100, 20).build());
	}

	private void setRotation(Rotation rot) {
		rotation = rot;

		ScreenBlockEntity be = getScreenBE(data.pos.toBlock());
		if (be != null)
			WDPackets.sendToServer(new C2SMessageScreenCtrl(be, data.side, rot));
	}

	private void setResolution(Vector2i res) {
		resolution = res;

		ScreenBlockEntity be = getScreenBE(data.pos.toBlock());
		if (be != null)
			WDPackets.sendToServer(C2SMessageScreenCtrl.resolution(be, data.side, res));
	}

	private void setAutoVolume(boolean av) {
		autoVolume = av;

		ScreenBlockEntity be = getScreenBE(data.pos.toBlock());
		if (be != null)
			WDPackets.sendToServer(C2SMessageScreenCtrl.autoVol(be, data.side, av));
	}

	public void updateResolution(Vector2i res) {
		resolution = res;
	}

	public void updateRotation(Rotation rot) {
		rotation = rot;
	}

	public void updateAutoVolume(boolean av) {
		autoVolume = av;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);

		graphics.centeredText(font, TITLE, width / 2, height / 2 - 70, 0xFFFFFFFF);
		graphics.centeredText(font, Component.literal("Resolution: " + resolution.x + "x" + resolution.y), width / 2, height / 2 - 58, 0xFFA0A0A0);
		graphics.centeredText(font, Component.literal("Rotation: " + rotation.name() + " / Auto volume: " + (autoVolume ? "on" : "off")), width / 2, height / 2 - 46, 0xFFA0A0A0);
	}

	@Override
	public boolean isForBlock(BlockPos bp, BlockSide bs) {
		return data.pos.toBlock().equals(bp) && data.side == bs;
	}
}
