/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the keyboard GUI: captures typing and forwards it to the screen.
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.montoyo.wd.data.KeyboardData;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.server_bound.C2SMessageScreenCtrl;
import net.montoyo.wd.utilities.data.BlockSide;

public class GuiKeyboard extends WDScreen {
	private static final Component TITLE = Component.translatable("gui.webdisplays.keyboard.title");

	private final KeyboardData data;

	public GuiKeyboard(KeyboardData data) {
		super(TITLE, null);
		this.data = data;
	}

	@Override
	protected void init() {
	}

	private void type(String text) {
		ScreenBlockEntity be = getScreenBE(data.pos.toBlock());
		if (be == null)
			return;

		WDPackets.sendToServer(C2SMessageScreenCtrl.type(be, data.side, text, data.keyboardPos()));
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (event.codepoint() == '\r' || event.codepoint() == '\n') {
			type("\n");
			return true;
		}

		type(event.codepointAsString());
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			onClose();
			return true;
		}

		switch (event.key()) {
			case 259 -> type("\b"); // backspace
			case 257, 335 -> type("\n"); // enter / keypad enter
			case 261 -> type("\u007F"); // delete
			case 258 -> type("\t"); // tab
			default -> {
			}
		}

		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(font, TITLE, width / 2, height / 2 - 10, 0xFFFFFF);
		graphics.centeredText(font, Component.translatable("gui.webdisplays.keyboard.hint"), width / 2, height / 2 + 6, 0xA0A0A0);
	}

	@Override
	public boolean isForBlock(BlockPos bp, BlockSide bs) {
		return data.pos.toBlock().equals(bp) && data.side == bs;
	}
}
