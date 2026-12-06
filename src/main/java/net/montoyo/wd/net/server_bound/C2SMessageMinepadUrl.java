/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.server_bound;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.montoyo.wd.item.ItemMinePad2;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;

import java.util.UUID;

public class C2SMessageMinepadUrl extends WDPacket {
	public static final CustomPacketPayload.Type<C2SMessageMinepadUrl> TYPE = WDPackets.type("minepad_url");
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SMessageMinepadUrl> CODEC = codec(C2SMessageMinepadUrl::new);

	UUID id;
	String url;

	public C2SMessageMinepadUrl(UUID id, String url) {
		this.id = id;
		this.url = url;
	}

	public C2SMessageMinepadUrl(FriendlyByteBuf buf) {
		super(buf);
		this.id = buf.readUUID();
		this.url = buf.readUtf();
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeUUID(id);
		buf.writeUtf(url);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	protected void merge(ItemStack stack) {
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();

		if (url.equals("")) {
			tag.remove("PadID");
		} else {
			tag.putLong("PadID_MSB", id.getMostSignificantBits());
			tag.putLong("PadID_LSB", id.getLeastSignificantBits());
			tag.putString("PadURL", url);
		}

		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
	}

	@Override
	public void handle(Player sender) {
		if (!(sender instanceof ServerPlayer player))
			return;

		// check if the player is holding a minePad with the requested id
		for (InteractionHand value : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(value);
			CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();

			if (stack.getItem() instanceof ItemMinePad2 && tag.contains("PadID_MSB")) {
				UUID padId = new UUID(tag.getLongOr("PadID_MSB", 0L), tag.getLongOr("PadID_LSB", 0L));
				if (padId.equals(id)) {
					merge(stack);
					return;
				}
			}
		}

		// otherwise update the first one that does not already have an ID
		for (InteractionHand value : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(value);
			CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();

			if (stack.getItem() instanceof ItemMinePad2 && !tag.contains("PadID_MSB")) {
				merge(stack);
				return;
			}
		}
	}
}
