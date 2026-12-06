/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the keyboard GUI: captures typing and forwards it to the screen.
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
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
	private static final Component HINT = Component.translatable("gui.webdisplays.keyboard.hint");

	private final KeyboardData data;

	public GuiKeyboard(KeyboardData data) {
		super(TITLE, null);
		this.data = data;
	}

	@Override
	protected void init() {
		// 26.3 only delivers charTyped() while text input is explicitly started for an owner
		// (vanilla does this from EditBox#setFocused). Without this call the keyboard GUI received
		// key presses but never any characters, so nothing was ever sent to the web page.
		Minecraft.getInstance().textInputManager().startTextInput(this);
	}

	@Override
	public void removed() {
		Minecraft.getInstance().textInputManager().stopTextInput(this);
		super.removed();
	}

	private void type(String text) {
		ScreenBlockEntity be = getScreenBE(data.pos.toBlock());
		if (be == null)
			return;

		WDPackets.sendToServer(C2SMessageScreenCtrl.type(be, data.side, text, data.keyboardPos()));
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		int cp = event.codepoint();

		if (cp < 32)
			return true; // control characters (enter, tab, backspace...) are handled in keyPressed()

		type(event.codepointAsString());
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			onClose();
			return true;
		}

		// 26.3 uses SDL scancodes (InputConstants.KEY_*) instead of the old GLFW key codes
		switch (event.key()) {
			case InputConstants.KEY_BACKSPACE -> type("\b");
			case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> type("\n");
			case InputConstants.KEY_DELETE -> type("\u007F");
			case InputConstants.KEY_TAB -> type("\t");
			case InputConstants.KEY_LEFT -> type("\u001B[D");
			case InputConstants.KEY_RIGHT -> type("\u001B[C");
			case InputConstants.KEY_UP -> type("\u001B[A");
			case InputConstants.KEY_DOWN -> type("\u001B[B");
			case InputConstants.KEY_HOME -> type("\u001B[H");
			case InputConstants.KEY_END -> type("\u001B[F");
			case InputConstants.KEY_PAGEUP -> type("\u001B[5~");
			case InputConstants.KEY_PAGEDOWN -> type("\u001B[6~");
			default -> {
			}
		}

		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);

		// Keep the panel at the top: the screen the player is typing on is usually right in the
		// middle of the view and must stay visible while typing.
		int w = Math.min(Math.max(font.width(TITLE), font.width(HINT)) + 24, width - 20);
		int x0 = width / 2 - w / 2;
		int y0 = 8;

		graphics.fill(x0, y0, x0 + w, y0 + 44, 0x90101010);
		graphics.centeredText(font, TITLE, width / 2, y0 + 7, 0xFFFFFFFF);
		graphics.centeredText(font, HINT, width / 2, y0 + 25, 0xFFA0A0A0);
	}

	@Override
	public boolean isForBlock(BlockPos bp, BlockSide bs) {
		return data.pos.toBlock().equals(bp) && data.side == bs;
	}
}
