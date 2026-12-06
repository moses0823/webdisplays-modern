/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 *
 * Fabric port of the old DeferredRegisters.
 */

package net.montoyo.wd.registry;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.block.KeyboardBlockLeft;
import net.montoyo.wd.block.KeyboardBlockRight;
import net.montoyo.wd.block.PeripheralBlock;
import net.montoyo.wd.block.ScreenBlock;
import net.montoyo.wd.block.item.KeyboardItem;
import net.montoyo.wd.core.CraftComponent;
import net.montoyo.wd.core.DefaultPeripheral;
import net.montoyo.wd.core.DefaultUpgrade;
import net.montoyo.wd.entity.KeyboardBlockEntity;
import net.montoyo.wd.entity.RedstoneControlBlockEntity;
import net.montoyo.wd.entity.RemoteControlBlockEntity;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.entity.ServerBlockEntity;
import net.montoyo.wd.item.ItemCraftComponent;
import net.montoyo.wd.item.ItemLaserPointer;
import net.montoyo.wd.item.ItemLinker;
import net.montoyo.wd.item.ItemMinePad2;
import net.montoyo.wd.item.ItemOwnershipThief;
import net.montoyo.wd.item.ItemScreenConfigurator;
import net.montoyo.wd.item.ItemUpgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class WDRegistries {
	public static ScreenBlock SCREEN_BLOCK;
	public static KeyboardBlockLeft KEYBOARD_BLOCK;
	public static KeyboardBlockRight KEYBOARD_BLOCK_RIGHT;
	public static PeripheralBlock REDSTONE_CONTROL_BLOCK;
	public static PeripheralBlock REMOTE_CONTROLLER_BLOCK;
	public static PeripheralBlock SERVER_BLOCK;

	public static BlockEntityType<ScreenBlockEntity> SCREEN_BLOCK_ENTITY;
	public static BlockEntityType<KeyboardBlockEntity> KEYBOARD_BLOCK_ENTITY;
	public static BlockEntityType<RemoteControlBlockEntity> REMOTE_CONTROLLER_BLOCK_ENTITY;
	public static BlockEntityType<RedstoneControlBlockEntity> REDSTONE_CONTROL_BLOCK_ENTITY;
	public static BlockEntityType<ServerBlockEntity> SERVER_BLOCK_ENTITY;

	public static Item CONFIGURATOR;
	public static Item OWNERSHIP_THIEF;
	public static Item LINKER;
	public static Item MINEPAD;
	public static Item LASER_POINTER;
	public static Item SCREEN;
	public static Item KEYBOARD;
	public static Item REDSTONE_CONTROLLER;
	public static Item REMOTE_CONTROLLER;
	public static Item SERVER;

	public static final List<Item> CRAFT_ITEMS = new ArrayList<>();
	public static final List<Item> UPGRADE_ITEMS = new ArrayList<>();

	public static SoundEvent SOUND_TYPING;
	public static SoundEvent SOUND_UPGRADE_ADD;
	public static SoundEvent SOUND_UPGRADE_DEL;
	public static SoundEvent SOUND_SCREEN_CFG;
	public static SoundEvent SOUND_SERVER;
	public static SoundEvent SOUND_IRONIC;

	private static final List<Item> TAB_ITEMS = new ArrayList<>();

	private WDRegistries() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(WebDisplays.MODID, path);
	}

	private static BlockBehaviour.Properties blockProps(String path) {
		return BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
				.setId(ResourceKey.create(Registries.BLOCK, id(path)));
	}

	private static Item.Properties itemProps(String path) {
		return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(path)));
	}

	private static <T extends Block> T registerBlock(String path, T block) {
		return Registry.register(BuiltInRegistries.BLOCK, id(path), block);
	}

	private static <T extends Item> T registerItem(String path, T item) {
		Registry.register(BuiltInRegistries.ITEM, id(path), item);
		TAB_ITEMS.add(item);
		return item;
	}

	public static void init() {
		SCREEN_BLOCK = registerBlock("screen", new ScreenBlock(blockProps("screen").strength(1.5f, 10.f)));
		KEYBOARD_BLOCK = registerBlock("kb_left", new KeyboardBlockLeft(blockProps("kb_left")));
		KEYBOARD_BLOCK_RIGHT = registerBlock("kb_right", new KeyboardBlockRight(blockProps("kb_right")));
		REDSTONE_CONTROL_BLOCK = registerBlock("redctrl", new PeripheralBlock(blockProps("redctrl"), DefaultPeripheral.REDSTONE_CONTROLLER));
		REMOTE_CONTROLLER_BLOCK = registerBlock("rctrl", new PeripheralBlock(blockProps("rctrl"), DefaultPeripheral.REMOTE_CONTROLLER));
		SERVER_BLOCK = registerBlock("server", new PeripheralBlock(blockProps("server"), DefaultPeripheral.SERVER));

		SCREEN_BLOCK_ENTITY = registerBlockEntity("screen", ScreenBlockEntity::new, SCREEN_BLOCK);
		KEYBOARD_BLOCK_ENTITY = registerBlockEntity("kb_left", KeyboardBlockEntity::new, KEYBOARD_BLOCK);
		REMOTE_CONTROLLER_BLOCK_ENTITY = registerBlockEntity("rctrl", RemoteControlBlockEntity::new, REMOTE_CONTROLLER_BLOCK);
		REDSTONE_CONTROL_BLOCK_ENTITY = registerBlockEntity("redctrl", RedstoneControlBlockEntity::new, REDSTONE_CONTROL_BLOCK);
		SERVER_BLOCK_ENTITY = registerBlockEntity("server", ServerBlockEntity::new, SERVER_BLOCK);

		CONFIGURATOR = registerItem("screencfg", new ItemScreenConfigurator(itemProps("screencfg")));
		OWNERSHIP_THIEF = registerItem("ownerthief", new ItemOwnershipThief(itemProps("ownerthief")));
		LINKER = registerItem("linker", new ItemLinker(itemProps("linker")));
		MINEPAD = registerItem("minepad", new ItemMinePad2(itemProps("minepad")));
		LASER_POINTER = registerItem("laserpointer", new ItemLaserPointer(itemProps("laserpointer")));

		for (DefaultUpgrade upgrade : DefaultUpgrade.values()) {
			String path = "upgrade_" + upgrade.name.toLowerCase(Locale.ROOT);
			UPGRADE_ITEMS.add(registerItem(path, new ItemUpgrade(upgrade, itemProps(path))));
		}

		for (CraftComponent component : CraftComponent.values()) {
			String path = "craftcomp_" + component.toString().toLowerCase(Locale.ROOT);
			CRAFT_ITEMS.add(registerItem(path, new ItemCraftComponent(itemProps(path))));
		}

		SCREEN = registerItem("screen", new BlockItem(SCREEN_BLOCK, itemProps("screen").useBlockDescriptionPrefix()));
		KEYBOARD = registerItem("keyboard", new KeyboardItem(KEYBOARD_BLOCK, itemProps("keyboard").useBlockDescriptionPrefix()));
		REDSTONE_CONTROLLER = registerItem("redctrl", new BlockItem(REDSTONE_CONTROL_BLOCK, itemProps("redctrl").useBlockDescriptionPrefix()));
		REMOTE_CONTROLLER = registerItem("rctrl", new BlockItem(REMOTE_CONTROLLER_BLOCK, itemProps("rctrl").useBlockDescriptionPrefix()));
		SERVER = registerItem("server", new BlockItem(SERVER_BLOCK, itemProps("server").useBlockDescriptionPrefix()));

		SOUND_TYPING = registerSound("keyboard_type");
		SOUND_UPGRADE_ADD = registerSound("upgrade_add");
		SOUND_UPGRADE_DEL = registerSound("upgrade_del");
		SOUND_SCREEN_CFG = registerSound("screencfg_open");
		SOUND_SERVER = registerSound("server");
		SOUND_IRONIC = registerSound("ironic");

		registerCreativeTab();
	}

	private static <T extends BlockEntity> BlockEntityType<T> registerBlockEntity(String path, FabricBlockEntityTypeBuilder.Factory<T> factory, Block... blocks) {
		BlockEntityType<T> type = FabricBlockEntityTypeBuilder.create(factory, blocks).build();
		return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id(path), type);
	}

	private static SoundEvent registerSound(String name) {
		Identifier rid = id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, rid, SoundEvent.createVariableRangeEvent(rid));
	}

	private static void registerCreativeTab() {
		CreativeModeTab tab = FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.webdisplays"))
				.icon(() -> new ItemStack(SCREEN_BLOCK))
				.displayItems((params, output) -> {
					for (Item item : TAB_ITEMS) output.accept(item);
				})
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("webdisplays"), tab);
	}

	public static boolean isCraftItem(Item item) {
		return CRAFT_ITEMS.contains(item);
	}

	public static Item getCraftItem(int idx) {
		return CRAFT_ITEMS.get(idx);
	}

	public static Item getUpgradeItem(int idx) {
		return UPGRADE_ITEMS.get(idx);
	}
}
