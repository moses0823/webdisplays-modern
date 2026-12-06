/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the common WebDisplays screen base.
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;

public abstract class WDScreen extends Screen {
	protected final Screen parent;

	protected WDScreen(Component title, Screen parent) {
		super(title);
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	public abstract boolean isForBlock(BlockPos bp, BlockSide bs);

	public void onAutocompleteResult(NameUUIDPair[] pairs) {
	}

	public void onAutocompleteFailure() {
	}

	public String getWikiPageName() {
		return null;
	}

	protected ScreenBlockEntity getScreenBE(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null)
			return null;

		return mc.level.getBlockEntity(pos) instanceof ScreenBlockEntity be ? be : null;
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
