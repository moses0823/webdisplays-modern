/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.client_bound;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.data.GuiData;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.utilities.Log;

public class S2CMessageOpenGui extends WDPacket {
	public static final CustomPacketPayload.Type<S2CMessageOpenGui> TYPE = WDPackets.type("open_gui");
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CMessageOpenGui> CODEC = codec(S2CMessageOpenGui::new);

	private GuiData data;

	public S2CMessageOpenGui(GuiData data) {
		this.data = data;
	}

	public S2CMessageOpenGui(FriendlyByteBuf buf) {
		super(buf);

		String name = buf.readUtf();
		data = GuiData.read(name, buf);
		Class<? extends GuiData> cls = GuiData.classOf(name);

		if (cls == null) {
			Log.error("Could not create GuiData of type %s because it doesn't exist!", name);
		}
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeUtf(data.getName());
		data.serialize(buf);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		WebDisplays.PROXY.displayGui(data);
	}
}
