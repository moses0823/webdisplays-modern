/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.client_bound;

import net.montoyo.wd.net.BufferUtils;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.block.ScreenBlock;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.entity.ScreenData;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.registry.WDRegistries;
import net.montoyo.wd.utilities.Log;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;
import net.montoyo.wd.utilities.math.Vector2i;
import net.montoyo.wd.utilities.math.Vector3i;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;

import java.io.IOException;
import java.util.ArrayList;

import static net.montoyo.wd.block.ScreenBlock.hasTE;

public class S2CMessageAddScreen extends WDPacket {
	public static final CustomPacketPayload.Type<S2CMessageAddScreen> TYPE = WDPackets.type("add_screen");
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CMessageAddScreen> CODEC = codec(S2CMessageAddScreen::new);

	private boolean clear;
	private Vector3i pos;
	private ScreenData[] screens;

	public S2CMessageAddScreen(ScreenBlockEntity tes) {
		clear = true;
		pos = new Vector3i(tes.getBlockPos());
		screens = new ScreenData[tes.screenCount()];

		for (int i = 0; i < tes.screenCount(); i++)
			screens[i] = tes.getScreen(i);
	}

	public S2CMessageAddScreen(ScreenBlockEntity tes, ScreenData... toSend) {
		clear = false;
		pos = new Vector3i(tes.getBlockPos());
		screens = toSend;
	}

	public S2CMessageAddScreen(boolean clear, Vector3i pos, ScreenData[] screens) {
		this.clear = clear;
		this.pos = pos;
		this.screens = screens;
	}

	public S2CMessageAddScreen(FriendlyByteBuf buf) {
		super(buf);

		clear = buf.readBoolean();
		pos = new Vector3i(buf);

		int cnt = buf.readByte() & 7;

		screens = new ScreenData[cnt];
		for (int i = 0; i < cnt; i++) {
			screens[i] = new ScreenData();
			screens[i].side = BlockSide.values()[buf.readByte()];
			screens[i].size = new Vector2i(buf);
			screens[i].url = buf.readUtf();
			screens[i].resolution = new Vector2i(buf);
			screens[i].rotation = Rotation.values()[buf.readByte() & 3];
			screens[i].owner = new NameUUIDPair(buf);
			screens[i].upgrades = new ArrayList<>();

			int numUpgrades = buf.readByte();
			for (int j = 0; j < numUpgrades; j++)
				screens[i].upgrades.add(BufferUtils.readItemStack(buf));
		}
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeBoolean(clear);
		pos.writeTo(buf);
		buf.writeByte(screens.length);

		for (ScreenData scr : screens) {
			buf.writeByte(scr.side.ordinal());
			scr.size.writeTo(buf);
			buf.writeUtf(scr.url);
			scr.resolution.writeTo(buf);
			buf.writeByte(scr.rotation.ordinal());
			scr.owner.writeTo(buf);
			buf.writeByte(scr.upgrades.size());

			for (ItemStack is : scr.upgrades)
				BufferUtils.writeItemStack(buf, is);
		}
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		Level lvl = WebDisplays.PROXY.getWorld();
		if (lvl == null) return;

		BlockEntity te = lvl.getBlockEntity(pos.toBlock());
		if (!(te instanceof ScreenBlockEntity)) {
			// The block may still be air on this side (e.g. the chunk data has not arrived yet);
			// blindly calling setValue() would throw on a non-screen block.
			BlockState state = lvl.getBlockState(pos.toBlock());
			BlockState newState = state.getBlock() instanceof ScreenBlock
					? state.setValue(hasTE, true)
					: WDRegistries.SCREEN_BLOCK.defaultBlockState().setValue(hasTE, true);

			lvl.setBlockAndUpdate(pos.toBlock(), newState);
			te = lvl.getBlockEntity(pos.toBlock());

			if (!(te instanceof ScreenBlockEntity)) {
				if (clear)
					Log.error("S2CMessageAddScreen: Can't add screen to invalid tile entity at %s", pos.toString());
				return;
			}
		}

		ScreenBlockEntity tes = (ScreenBlockEntity) te;
		if (clear)
			tes.clear();

		for (ScreenData entry : screens) {
			ScreenData scr = tes.addScreen(entry.side, entry.size, entry.resolution, null, false);
			scr.rotation = entry.rotation;
			String webUrl;

			try {
				webUrl = ScreenBlockEntity.url(entry.url);
			} catch (IOException e) {
				throw new RuntimeException(e);
			}

			scr.url = webUrl;
			scr.owner = entry.owner;
			scr.upgrades = entry.upgrades;

			if (scr.browser != null)
				scr.browser.loadURL(webUrl);
		}
	}
}
