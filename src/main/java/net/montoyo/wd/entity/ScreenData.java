/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of ScreenData.
 */

package net.montoyo.wd.entity;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.config.CommonConfig;
import net.montoyo.wd.core.ScreenRights;
import net.montoyo.wd.utilities.Log;
import net.montoyo.wd.utilities.NibbleArray;
import net.montoyo.wd.utilities.ScreenIterator;
import net.montoyo.wd.utilities.VideoType;
import net.montoyo.wd.utilities.browser.WDBrowser;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;
import net.montoyo.wd.utilities.math.Vector2i;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;

import java.util.ArrayList;
import java.util.UUID;

public class ScreenData {
    public BlockSide side;
    public Vector2i size;
    public Vector2i resolution;
    public Rotation rotation = Rotation.ROT_0;
    public String url;
    public VideoType videoType;
    public NameUUIDPair owner;
    public ArrayList<NameUUIDPair> friends;
    public int friendRights;
    public int otherRights;
    public WDBrowser browser;
    public ArrayList<ItemStack> upgrades;
    public boolean doTurnOnAnim;
    public long turnOnTime;
    public Player laserUser;
    public final Vector2i lastMousePos = new Vector2i();
    public NibbleArray redstoneStatus; //null on client
    public boolean autoVolume = true;

    public int mouseType;

    private long lastCreateAttempt;
    private boolean creatingBrowser;

    public static ScreenData deserialize(CompoundTag tag) {
        ScreenData ret = new ScreenData();
        ret.side = BlockSide.values()[tag.getByteOr("Side", (byte) 0)];
        ret.size = new Vector2i(tag.getIntOr("Width", 1), tag.getIntOr("Height", 1));
        ret.resolution = new Vector2i(tag.getIntOr("ResolutionX", 0), tag.getIntOr("ResolutionY", 0));
        ret.rotation = Rotation.values()[tag.getByteOr("Rotation", (byte) 0)];
        ret.url = tag.getStringOr("URL", "");
        ret.videoType = VideoType.getTypeFromURL(ret.url);

        if (ret.resolution.x <= 0 || ret.resolution.y <= 0) {
            float psx = ((float) ret.size.x) * 16.f - 4.f;
            float psy = ((float) ret.size.y) * 16.f - 4.f;
            psx *= 8.f;
            psy *= 8.f;

            ret.resolution.x = (int) psx;
            ret.resolution.y = (int) psy;
        }

        if (tag.contains("OwnerName")) {
            String name = tag.getStringOr("OwnerName", "");
            UUID uuid = new UUID(tag.getLongOr("OwnerMSB", 0L), tag.getLongOr("OwnerLSB", 0L));
            ret.owner = new NameUUIDPair(name, uuid);
        }

        ListTag friends = tag.getListOrEmpty("Friends");
        ret.friends = new ArrayList<>(friends.size());

        for (int i = 0; i < friends.size(); i++) {
            CompoundTag nf = friends.getCompoundOrEmpty(i);
            NameUUIDPair pair = new NameUUIDPair(nf.getStringOr("Name", ""),
                    new UUID(nf.getLongOr("UUID_MSB", 0L), nf.getLongOr("UUID_LSB", 0L)));
            ret.friends.add(pair);
        }

        ret.friendRights = tag.getByteOr("FriendRights", (byte) 0);
        ret.otherRights = tag.getByteOr("OtherRights", (byte) 0);

        ListTag upgrades = tag.getListOrEmpty("Upgrades");
        ret.upgrades = new ArrayList<>();

        for (int i = 0; i < upgrades.size(); i++) {
            CompoundTag ut = upgrades.getCompoundOrEmpty(i);
            Identifier itemId = Identifier.tryParse(ut.getStringOr("id", "minecraft:air"));

            if (itemId == null)
                continue;

            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(itemId);
            if (item != null)
                ret.upgrades.add(new ItemStack(item, Math.max(1, ut.getIntOr("Count", 1))));
        }

        if (tag.contains("AutoVolume"))
            ret.autoVolume = tag.getBooleanOr("AutoVolume", true);

        return ret;
    }

    public CompoundTag serialize() {
        CompoundTag tag = new CompoundTag();
        tag.putByte("Side", (byte) side.ordinal());
        tag.putInt("Width", size.x);
        tag.putInt("Height", size.y);
        tag.putInt("ResolutionX", resolution.x);
        tag.putInt("ResolutionY", resolution.y);
        tag.putByte("Rotation", (byte) rotation.ordinal());
        tag.putString("URL", url);

        if (owner == null)
            Log.warning("Found TES with NO OWNER!!");
        else {
            tag.putString("OwnerName", owner.name);
            tag.putLong("OwnerMSB", owner.uuid.getMostSignificantBits());
            tag.putLong("OwnerLSB", owner.uuid.getLeastSignificantBits());
        }

        ListTag list = new ListTag();
        for (NameUUIDPair f : friends) {
            CompoundTag nf = new CompoundTag();
            nf.putString("Name", f.name);
            nf.putLong("UUID_MSB", f.uuid.getMostSignificantBits());
            nf.putLong("UUID_LSB", f.uuid.getLeastSignificantBits());

            list.add(nf);
        }

        tag.put("Friends", list);
        tag.putByte("FriendRights", (byte) friendRights);
        tag.putByte("OtherRights", (byte) otherRights);

        list = new ListTag();
        for (ItemStack is : upgrades) {
            CompoundTag ct = new CompoundTag();
            ct.putString("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(is.getItem()).toString());
            ct.putInt("Count", is.getCount());
            list.add(ct);
        }

        tag.put("Upgrades", list);
        tag.putBoolean("AutoVolume", autoVolume);
        return tag;
    }

    public int rightsFor(Player ply) {
        return rightsFor(ply.getGameProfile().id());
    }

    public int rightsFor(UUID uuid) {
        if (owner != null && owner.uuid.equals(uuid))
            return ScreenRights.ALL;

        return friends.stream().anyMatch(f -> f.uuid.equals(uuid)) ? friendRights : otherRights;
    }

    public void setupRedstoneStatus(Level world, BlockPos start) {
        if (world.isClientSide()) {
            Log.warning("Called Screen.setupRedstoneStatus() on client.");
            return;
        }

        if (redstoneStatus != null) {
            Log.warning("Called Screen.setupRedstoneStatus() on server, but redstone status is non-null");
            return;
        }

        Direction[] VALUES = Direction.values();
        redstoneStatus = new NibbleArray(size.x * size.y);
        final Direction facing = VALUES[side.reverse().ordinal()];
        final ScreenIterator it = new ScreenIterator(start, side, size);

        while (it.hasNext()) {
            int idx = it.getIndex();
            redstoneStatus.set(idx, world.getSignal(it.next(), facing));
        }
    }

    public void clampResolution() {
        if (resolution.x > CommonConfig.Screen.maxResolutionX) {
            float newY = ((float) resolution.y) * ((float) CommonConfig.Screen.maxResolutionX) / ((float) resolution.x);
            resolution.x = CommonConfig.Screen.maxResolutionX;
            resolution.y = (int) newY;
        }

        if (resolution.y > CommonConfig.Screen.maxResolutionY) {
            float newX = ((float) resolution.x) * ((float) CommonConfig.Screen.maxResolutionY) / ((float) resolution.y);
            resolution.x = (int) newX;
            resolution.y = CommonConfig.Screen.maxResolutionY;
        }
    }

    public void createBrowser(ScreenBlockEntity be, boolean doAnim) {
        // Called from the client tick loop while the screen is in range; retry at most once
        // per second so a failing/not-ready CEF does not spam warnings every tick.
        long now = System.currentTimeMillis();

        // A screen that already has a browser must never get a second one: the old browser would
        // keep running (and rendering) without anybody ever closing it.
        if (browser != null || creatingBrowser)
            return;

        if (now - lastCreateAttempt < 1000L)
            return;

        lastCreateAttempt = now;
        creatingBrowser = true;

        int w = rotation.isVertical ? resolution.y : resolution.x;
        int h = rotation.isVertical ? resolution.x : resolution.y;

        String target = WebDisplays.applyBlacklist(WebDisplays.translateUrl(url != null ? url : CommonConfig.Browser.homepage));
        try {
            browser = WebDisplays.PROXY.createBrowser(target, w, h, be, side);
        } finally {
            creatingBrowser = false;
        }

        doTurnOnAnim = doAnim;
        turnOnTime = System.currentTimeMillis();
    }

    public void closeBrowser() {
        if (browser != null) {
            browser.close();
            browser = null;
        }
    }
}
