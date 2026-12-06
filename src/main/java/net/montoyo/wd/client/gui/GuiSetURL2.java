/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the "set URL" GUI, used both for screens and MinePads.
 */

package net.montoyo.wd.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.data.SetURLData;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.server_bound.C2SMessageMinepadUrl;
import net.montoyo.wd.net.server_bound.C2SMessageScreenCtrl;
import net.montoyo.wd.utilities.data.BlockSide;

import java.util.UUID;

public class GuiSetURL2 extends WDScreen {
	private static final Component TITLE = Component.translatable("gui.webdisplays.set_url.title");

	private final SetURLData data;
	private final ItemStack pad;
	private EditBox urlBox;
	private String lastUrl;

	public GuiSetURL2(SetURLData data) {
		super(TITLE, null);
		this.data = data;
		this.pad = null;
		this.lastUrl = data.url;
	}

	public GuiSetURL2(ItemStack pad, String padURL) {
		super(TITLE, null);
		this.data = null;
		this.pad = pad;
		this.lastUrl = padURL;
	}

	@Override
	protected void init() {
		int cx = width / 2;

		urlBox = new EditBox(font, cx - 150, height / 2 - 20, 300, 20, Component.translatable("gui.webdisplays.set_url.url"));
		urlBox.setMaxLength(4096);
		urlBox.setValue(lastUrl == null ? "" : lastUrl);
		addRenderableWidget(urlBox);
		setFocused(urlBox);

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> apply()).bounds(cx - 100, height / 2 + 10, 90, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx + 10, height / 2 + 10, 90, 20).build());
	}

	private void apply() {
		String url = urlBox.getValue().trim();

		if (pad != null)
			applyToPad(url);
		else
			applyToScreen(url);

		onClose();
	}

	private void applyToScreen(String url) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null)
			return;

		ScreenBlockEntity be = getScreenBE(data.pos.toBlock());
		if (be == null)
			return;

		WDPackets.sendToServer(C2SMessageScreenCtrl.setURL(be, data.side, url, data.isRemote ? data.remoteLocation : null));
	}

	private void applyToPad(String url) {
		CompoundTag tag = pad.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		UUID id = tag.read("PadID", UUIDUtil.CODEC).orElse(null);

		if (id == null) {
			id = UUID.randomUUID();
			tag.store("PadID", UUIDUtil.CODEC, id);
		}

		tag.putString("PadURL", url);
		pad.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

		WDPackets.sendToServer(new C2SMessageMinepadUrl(id, url));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(font, TITLE, width / 2, height / 2 - 40, 0xFFFFFFFF);
	}

	@Override
	public boolean isForBlock(BlockPos bp, BlockSide bs) {
		return data != null && data.pos.toBlock().equals(bp) && data.side == bs;
	}
}
