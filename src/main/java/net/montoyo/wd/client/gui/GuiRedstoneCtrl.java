/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the redstone controller GUI.
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.montoyo.wd.data.RedstoneCtrlData;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.server_bound.C2SMessageRedstoneCtrl;
import net.montoyo.wd.utilities.data.BlockSide;

public class GuiRedstoneCtrl extends WDScreen {
	private static final Component TITLE = Component.translatable("gui.webdisplays.redstone.title");

	private final RedstoneCtrlData data;
	private EditBox risingBox;
	private EditBox fallingBox;

	public GuiRedstoneCtrl(RedstoneCtrlData data) {
		super(TITLE, null);
		this.data = data;
	}

	@Override
	protected void init() {
		int cx = width / 2;
		int y = height / 2 - 30;

		risingBox = new EditBox(font, cx - 150, y, 300, 20, Component.translatable("gui.webdisplays.redstone.rising"));
		risingBox.setMaxLength(4096);
		risingBox.setValue(data.risingEdgeURL == null ? "" : data.risingEdgeURL);
		addRenderableWidget(risingBox);

		fallingBox = new EditBox(font, cx - 150, y + 40, 300, 20, Component.translatable("gui.webdisplays.redstone.falling"));
		fallingBox.setMaxLength(4096);
		fallingBox.setValue(data.fallingEdgeURL == null ? "" : data.fallingEdgeURL);
		addRenderableWidget(fallingBox);

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> apply()).bounds(cx - 100, y + 75, 90, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx + 10, y + 75, 90, 20).build());
	}

	private void apply() {
		WDPackets.sendToServer(new C2SMessageRedstoneCtrl(data.pos, risingBox.getValue().trim(), fallingBox.getValue().trim()));
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(font, TITLE, width / 2, height / 2 - 50, 0xFFFFFFFF);
		graphics.text(font, Component.translatable("gui.webdisplays.redstone.rising"), width / 2 - 150, height / 2 - 42, 0xFFA0A0A0);
		graphics.text(font, Component.translatable("gui.webdisplays.redstone.falling"), width / 2 - 150, height / 2 + 2, 0xFFA0A0A0);
	}

	@Override
	public boolean isForBlock(BlockPos bp, BlockSide bs) {
		return data.pos.toBlock().equals(bp);
	}
}
