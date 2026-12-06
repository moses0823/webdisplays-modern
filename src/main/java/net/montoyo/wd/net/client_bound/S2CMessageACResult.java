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
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;

public class S2CMessageACResult extends WDPacket {
	public static final CustomPacketPayload.Type<S2CMessageACResult> TYPE = WDPackets.type("ac_result");
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CMessageACResult> CODEC = codec(S2CMessageACResult::new);

	private NameUUIDPair[] result;

	public S2CMessageACResult(NameUUIDPair[] pairs) {
		result = pairs;
	}

	public S2CMessageACResult(FriendlyByteBuf buf) {
		super(buf);

		int cnt = buf.readByte();
		result = new NameUUIDPair[cnt];

		for (int i = 0; i < cnt; i++)
			result[i] = new NameUUIDPair(buf);
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeByte(result.length);

		for (NameUUIDPair pair : result)
			pair.writeTo(buf);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		WebDisplays.PROXY.onAutocompleteResult(result);
	}
}
