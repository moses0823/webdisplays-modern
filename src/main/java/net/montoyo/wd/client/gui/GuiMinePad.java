/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the MinePad GUI: shows the browser texture and forwards input.
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.client.ClientProxy;
import net.montoyo.wd.utilities.data.BlockSide;

public class GuiMinePad extends WDScreen {
	private static final Component TITLE = Component.translatable("gui.webdisplays.minepad.title");

	private final ClientProxy.PadData pad;
	private int padX;
	private int padY;
	private int padW;
	private int padH;

	public GuiMinePad(ClientProxy.PadData pad) {
		super(TITLE, null);
		this.pad = pad;
	}

	@Override
	protected void init() {
		padH = Math.min(height - 40, (int) (width * 0.9 * 30.0 / 59.0));
		padW = (int) (padH * 59.0 / 30.0);
		padX = (width - padW) / 2;
		padY = (height - padH) / 2;

		pad.view.resize(Math.max(1, padW), Math.max(1, padH));
		pad.view.setFocus(true);
	}

	private int browserX(double guiX) {
		return (int) ((guiX - padX) * 1000.0 / Math.max(1, padW));
	}

	private int browserY(double guiY) {
		return (int) ((guiY - padY) * 1000.0 / Math.max(1, padH));
	}

	private boolean inside(double x, double y) {
		return x >= padX && y >= padY && x < padX + padW && y < padY + padH;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (inside(event.x(), event.y())) {
			pad.view.onMouseMoved(browserX(event.x()), browserY(event.y()));
			pad.view.onMouseClicked(event, doubled);
			return true;
		}

		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (inside(event.x(), event.y())) {
			pad.view.onMouseReleased(event);
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (inside(x, y))
			pad.view.onMouseMoved(browserX(x), browserY(y));

		super.mouseMoved(x, y);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (inside(x, y)) {
			pad.view.onMouseScrolled(browserX(x), browserY(y), scrollY);
			return true;
		}

		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		pad.view.onCharTyped(event);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			onClose();
			return true;
		}

		pad.view.onKeyPressed(event);
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		pad.view.onKeyReleased(event);
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);

		Identifier tex = pad.textureId;
		graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, padX, padY, 0, 0, padW, padH, padW, padH);

		if (pad.view.getCefBrowser().isLoading())
			graphics.centeredText(font, Component.literal("Loading..."), padX + padW / 2, padY + padH / 2, 0xFFFFFFFF);
	}

	@Override
	public boolean isForBlock(BlockPos bp, BlockSide bs) {
		return false;
	}

	@Override
	public void onClose() {
		pad.view.setFocus(false);
		super.onClose();
	}
}
