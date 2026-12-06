/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.server_bound;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.client_bound.S2CMessageACResult;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;

import java.util.Arrays;

public class C2SMessageACQuery extends WDPacket {
	public static final CustomPacketPayload.Type<C2SMessageACQuery> TYPE = WDPackets.type("ac_query");
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SMessageACQuery> CODEC = codec(C2SMessageACQuery::new);

	private String beginning;
	private boolean matchExact;

	public C2SMessageACQuery(String beg, boolean exact) {
		beginning = beg;
		matchExact = exact;
	}

	public C2SMessageACQuery(FriendlyByteBuf buf) {
		super(buf);
		beginning = buf.readUtf();
		matchExact = buf.readBoolean();
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeUtf(beginning);
		buf.writeBoolean(matchExact);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		if (!(sender instanceof ServerPlayer player))
			return;

		GameProfile[] profiles = WebDisplays.PROXY.getOnlineGameProfiles();
		NameUUIDPair[] result;

		if (matchExact)
			result = Arrays.stream(profiles).filter(gp -> gp.name().equalsIgnoreCase(beginning)).map(NameUUIDPair::new).toArray(NameUUIDPair[]::new);
		else {
			final String lBeg = beginning.toLowerCase();
			result = Arrays.stream(profiles).filter(gp -> gp.name().toLowerCase().startsWith(lBeg)).map(NameUUIDPair::new).toArray(NameUUIDPair[]::new);
		}

		WDPackets.sendToPlayer(player, new S2CMessageACResult(result));
	}
}
