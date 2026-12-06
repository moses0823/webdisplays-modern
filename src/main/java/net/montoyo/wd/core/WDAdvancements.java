/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Custom advancement triggers are awarded directly now: the advancement JSONs use
 * minecraft:impossible, and the mod awards the matching criterion when the event happens.
 */

package net.montoyo.wd.core;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class WDAdvancements {
	public static final Identifier PAD_BREAK = Identifier.fromNamespaceAndPath("webdisplays", "pad_break");
	public static final Identifier UPGRADE_SCREEN = Identifier.fromNamespaceAndPath("webdisplays", "upgrade");
	public static final Identifier LINK_PERIPHERAL = Identifier.fromNamespaceAndPath("webdisplays", "link_peripheral");
	public static final Identifier KEYBOARD_CAT = Identifier.fromNamespaceAndPath("webdisplays", "keyboard_cat");

	private WDAdvancements() {
	}

	public static boolean has(ServerPlayer player, Identifier id) {
		AdvancementHolder holder = get(player.level().getServer(), id);
		return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
	}

	public static void award(ServerPlayer player, Identifier id) {
		AdvancementHolder holder = get(player.level().getServer(), id);
		if (holder == null) return;
		for (String criterion : holder.value().criteria().keySet())
			player.getAdvancements().award(holder, criterion);
	}

	private static AdvancementHolder get(MinecraftServer server, Identifier id) {
		return server == null ? null : server.getAdvancements().get(id);
	}
}
