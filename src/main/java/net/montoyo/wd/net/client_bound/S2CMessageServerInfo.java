/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.client_bound;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.miniserv.client.Client;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.server_bound.C2SMessageMiniservConnect;

public class S2CMessageServerInfo extends WDPacket {
	public static final CustomPacketPayload.Type<S2CMessageServerInfo> TYPE = WDPackets.type("server_info");
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CMessageServerInfo> CODEC = codec(S2CMessageServerInfo::new);

	private int miniservPort;

	public S2CMessageServerInfo(int msPort) {
		miniservPort = msPort;
	}

	public S2CMessageServerInfo(FriendlyByteBuf buf) {
		super(buf);
		miniservPort = buf.readShort();
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeShort(miniservPort);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		try {
			WebDisplays.PROXY.setMiniservClientPort(miniservPort);
			C2SMessageMiniservConnect message = Client.getInstance().beginConnection();
			if (message != null) WDPackets.sendToServer(message);
		} catch (Throwable err) {
			err.printStackTrace();
			throw new RuntimeException(err);
		}
	}
}
