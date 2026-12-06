/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the miniserv server GUI.
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.data.ServerData;
import net.montoyo.wd.utilities.data.BlockSide;

public class GuiServer extends WDScreen {
	private static final Component TITLE = Component.translatable("gui.webdisplays.server.title");

	private final ServerData data;

	public GuiServer(ServerData data) {
		super(TITLE, null);
		this.data = data;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(width / 2 - 50, height / 2 + 30, 100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);

		int cx = width / 2;
		int y = height / 2 - 40;

		graphics.centeredText(font, TITLE, cx, y, 0xFFFFFFFF);

		if (data.owner != null)
			graphics.centeredText(font, Component.literal("Owner: " + data.owner.name), cx, y + 16, 0xFFA0A0A0);

		graphics.centeredText(font, Component.literal("Miniserv: " + (WebDisplays.PROXY.isMiniservDisabled() ? "disabled" : "enabled")), cx, y + 32, 0xFFA0A0A0);
	}

	@Override
	public boolean isForBlock(BlockPos bp, BlockSide bs) {
		return data.pos.toBlock().equals(bp);
	}
}
