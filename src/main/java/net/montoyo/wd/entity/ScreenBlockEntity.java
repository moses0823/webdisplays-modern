/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 *
 * Fabric port of ScreenBlockEntity.
 */

package net.montoyo.wd.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.block.ScreenBlock;
import net.montoyo.wd.config.CommonConfig;
import net.montoyo.wd.controls.builtin.ClickControl;
import net.montoyo.wd.core.DefaultUpgrade;
import net.montoyo.wd.core.IUpgrade;
import net.montoyo.wd.core.ScreenRights;
import net.montoyo.wd.data.ScreenConfigData;
import net.montoyo.wd.miniserv.SyncPlugin;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.server_bound.C2SMessageScreenDataRequest;
import net.montoyo.wd.net.client_bound.S2CMessageAddScreen;
import net.montoyo.wd.net.client_bound.S2CMessageScreenUpdate;
import net.montoyo.wd.registry.WDRegistries;
import net.montoyo.wd.utilities.Log;
import net.montoyo.wd.utilities.Multiblock;
import net.montoyo.wd.utilities.ScreenIterator;
import net.montoyo.wd.utilities.VideoType;
import net.montoyo.wd.utilities.browser.WDBrowser;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;
import net.montoyo.wd.utilities.math.MutableAABB;
import net.montoyo.wd.utilities.math.Vector2i;
import net.montoyo.wd.utilities.math.Vector3f;
import net.montoyo.wd.utilities.math.Vector3i;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;
import net.montoyo.wd.utilities.serialization.TypeData;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

public class ScreenBlockEntity extends BlockEntity {
    public ScreenBlockEntity(BlockPos arg2, BlockState arg3) {
        super(WDRegistries.SCREEN_BLOCK_ENTITY, arg2, arg3);
    }

    public void forEachScreenBlocks(BlockSide side, Consumer<BlockPos> func) {
        ScreenData scr = getScreen(side);

        if (scr != null) {
            ScreenIterator it = new ScreenIterator(getBlockPos(), side, scr.size);

            while (it.hasNext())
                func.accept(it.next());
        }
    }

    private final ArrayList<ScreenData> screens = new ArrayList<>();
    private AABB renderBB = new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);
    private boolean loaded = true;
    public float ytVolume = Float.POSITIVE_INFINITY;

    public boolean isLoaded() {
        return loaded;
    }

    public void load() {
        loaded = true;
    }

    public void unload() {
        for (ScreenData scr : screens)
            scr.closeBrowser();
        screens.clear();

        loaded = false;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);

        // The screens are stored as a plain list (the same shape getUpdateTag uses); reading a
        // compound here made every saved screen lose its data when the chunk was loaded again.
        ArrayList<CompoundTag> entries = new ArrayList<>();
        for (CompoundTag entry : input.listOrEmpty("WDScreens", CompoundTag.CODEC))
            entries.add(entry);

        if (entries.isEmpty()) {
            // Worlds saved by an earlier build wrapped the list inside a compound tag.
            CompoundTag legacy = input.read("WDScreens", CompoundTag.CODEC).orElse(null);

            if (legacy != null) {
                ListTag list = legacy.getListOrEmpty("WDScreens");
                for (int i = 0; i < list.size(); i++)
                    entries.add(list.getCompoundOrEmpty(i));
            }
        }

        if (entries.isEmpty())
            return;

        // very important to close these
        for (ScreenData screen : screens)
            screen.closeBrowser();

        screens.clear();
        for (CompoundTag entry : entries)
            screens.add(ScreenData.deserialize(entry));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);

        ValueOutput.TypedOutputList<CompoundTag> list = output.list("WDScreens", CompoundTag.CODEC);
        for (ScreenData scr : screens)
            list.add(scr.serialize());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (ScreenData scr : screens)
            list.add(scr.serialize());

        tag.put("WDScreens", list);
        return tag;
    }

    public ScreenData addScreen(BlockSide side, Vector2i size, Vector2i resolution, Player owner, boolean sendUpdate) {
        for (ScreenData scr : screens) {
            if (scr.side == side)
                return scr;
        }

        ScreenData ret = new ScreenData();
        ret.side = side;
        ret.size = size;
        ret.url = CommonConfig.Browser.homepage;
        ret.friends = new ArrayList<>();
        ret.friendRights = ScreenRights.DEFAULTS;
        ret.otherRights = ScreenRights.DEFAULTS;
        ret.upgrades = new ArrayList<>();

        if (owner != null) {
            ret.owner = new NameUUIDPair(owner.getGameProfile());

            if (side == BlockSide.TOP || side == BlockSide.BOTTOM) {
                int rot = (int) Math.floor(((double) (owner.getYRot() * 4.0f / 360.0f)) + 2.5) & 3;

                if (side == BlockSide.TOP) {
                    if (rot == 1)
                        rot = 3;
                    else if (rot == 3)
                        rot = 1;
                }

                ret.rotation = Rotation.values()[rot];
            }
        }

        if (resolution == null || resolution.x < 1 || resolution.y < 1) {
            float psx = ((float) size.x) * 16.f - 4.f;
            float psy = ((float) size.y) * 16.f - 4.f;
            psx *= 8.f;
            psy *= 8.f;

            ret.resolution = new Vector2i((int) psx, (int) psy);
        } else
            ret.resolution = resolution;

        ret.clampResolution();

        if (!level.isClientSide()) {
            ret.setupRedstoneStatus(level, getBlockPos());

            if (sendUpdate)
                WDPackets.sendToTracking(level, getBlockPos(), new S2CMessageAddScreen(this, ret));
        }

        screens.add(ret);

        if (level.isClientSide())
            updateAABB();
        else
            setChanged();

        return ret;
    }

    public ScreenData getScreen(BlockSide side) {
        for (ScreenData scr : screens) {
            if (scr.side == side)
                return scr;
        }

        return null;
    }

    public int screenCount() {
        return screens.size();
    }

    public ScreenData getScreen(int idx) {
        return screens.get(idx);
    }

    public List<ScreenData> getScreens() {
        return screens;
    }

    public void clear() {
        for (ScreenData screen : screens)
            screen.closeBrowser();
        screens.clear();

        if (!level.isClientSide())
            setChanged();
    }

    public static String url(String url) throws IOException {
        Log.info("URL received: " + url);
        if (!(WebDisplays.isClient())) {
            List<ServerPlayer> serverPlayers = WebDisplays.PROXY.getServer().getPlayerList().getPlayers();
            SyncPlugin.syncPlayers(serverPlayers);
            for (ServerPlayer serverPlayer : serverPlayers)
                SyncPlugin.setPlayerString(serverPlayer, url);
            return url;
        } else {
            return url;
        }
    }

    public void setScreenURL(BlockSide side, String url) throws IOException {
        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Attempt to change URL of non-existing screen on side %s", side.toString());
            return;
        }

        String weburl = url(url);

        weburl = WebDisplays.applyBlacklist(weburl);
        scr.url = weburl;
        scr.videoType = VideoType.getTypeFromURL(weburl);

        if (level.isClientSide()) {
            if (scr.browser != null)
                scr.browser.loadURL(WebDisplays.translateUrl(weburl));
        } else {
            WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.setURL(this, side, weburl));
            setChanged();
        }
    }

    public void removeScreen(BlockSide side) {
        int idx = -1;
        for (int i = 0; i < screens.size(); i++) {
            if (screens.get(i).side == side) {
                idx = i;
                break;
            }
        }

        if (idx < 0) {
            Log.error("Tried to delete non-existing screen on side %s", side.toString());
            return;
        }

        if (level.isClientSide()) {
            screens.get(idx).closeBrowser();
        } else
            WDPackets.sendToTracking(level, getBlockPos(), new S2CMessageScreenUpdate(this.getBlockPos(), side));

        screens.remove(idx);

        if (!level.isClientSide()) {
            if (screens.isEmpty())
                level.setBlockAndUpdate(getBlockPos(), WDRegistries.SCREEN_BLOCK.defaultBlockState().setValue(ScreenBlock.hasTE, false));
            else
                setChanged();
        }
    }

    public void setResolution(BlockSide side, Vector2i res) {
        if (res.x < 1 || res.y < 1) {
            Log.warning("Call to ScreenBlockEntity.setResolution(%s) with suspicious values X=%d and Y=%d", side.toString(), res.x, res.y);
            return;
        }

        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Tried to change resolution of non-existing screen on side %s", side.toString());
            return;
        }

        scr.resolution = res;
        scr.clampResolution();

        if (level.isClientSide()) {
            WebDisplays.PROXY.screenUpdateResolutionInGui(new Vector3i(getBlockPos()), side, res);
            scr.closeBrowser(); //Will be re-created by renderer
        } else {
            WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.setResolution(this, side, res));
            setChanged();
        }
    }

    private static Player getLaserUser(ScreenData scr) {
        if (scr.laserUser != null) {
            if (scr.laserUser.isRemoved() || !scr.laserUser.getItemInHand(InteractionHand.MAIN_HAND).getItem().equals(WDRegistries.LASER_POINTER))
                scr.laserUser = null;
        }

        return scr.laserUser;
    }

    private static void checkLaserUserRights(ScreenData scr) {
        if (scr.laserUser != null && (scr.rightsFor(scr.laserUser) & ScreenRights.INTERACT) == 0)
            scr.laserUser = null;
    }

    public void clearLaserUser(BlockSide side) {
        ScreenData scr = getScreen(side);

        if (scr != null)
            scr.laserUser = null;
    }

    public void click(BlockSide side, Vector2i vec) {
        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Attempt click non-existing screen of side %s", side.toString());
            return;
        }

        if (level.isClientSide())
            Log.warning("ScreenBlockEntity.click() from client side is useless...");
        else if (getLaserUser(scr) == null)
            WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.click(this, side, ClickControl.ControlType.CLICK, vec));
    }

    public void handleMouseEvent(BlockSide side, ClickControl.ControlType event, Vector2i vec, int button) {
        if (button > 1) return;

        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Attempt inject mouse events on non-existing screen of side %s", side.toString());
            return;
        }

        if (scr.browser != null) {
            // Mouse-up packets carry no coordinates (the cursor may even have left the screen),
            // so fall back to the last known position instead of dereferencing null.
            WebDisplays.PROXY.browserMouse(scr.browser, event, vec != null ? vec : scr.lastMousePos, button);

            if (vec != null) {
                scr.lastMousePos.x = vec.x;
                scr.lastMousePos.y = vec.y;
            }
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && level.isClientSide()) {
            WebDisplays.PROXY.trackScreen(this, false);

            for (ScreenData scr : screens)
                scr.closeBrowser();
        }

        super.setRemoved();
    }

    @Override
    public void clearRemoved() {
		super.clearRemoved();

		if (level != null && level.isClientSide()) {
			WebDisplays.PROXY.trackScreen(this, true);

            // After a join or a chunk reload the client knows nothing about this screen yet.
            WDPackets.sendToServer(new C2SMessageScreenDataRequest(getBlockPos()));
        }
    }

    private void updateAABB() {
        Vector3i origin = new Vector3i(getBlockPos());
        MutableAABB box = null;

        for (ScreenData scr : screens) {
            Vector3i f = scr.side.forward;

            int fx = Math.max(f.x, 0);
            int fy = Math.max(f.y, 0);
            int fz = Math.max(f.z, 0);
            int ox = 0;
            if (scr.side.equals(BlockSide.NORTH)) ox = 1;
            int oz = 0;
            if (scr.side.equals(BlockSide.EAST) || scr.side.equals(BlockSide.TOP) || scr.side.equals(BlockSide.BOTTOM))
                oz = 1;

            if (box == null) {
                box = new MutableAABB(
                        origin.x + fx + ox,
                        origin.y + fy,
                        origin.z + fz + oz,

                        origin.x + ox + scr.side.right.x * scr.size.x + fx + scr.side.up.x * scr.size.y,
                        origin.y + scr.side.right.y * scr.size.x + fy + scr.side.up.y * scr.size.y,
                        origin.z + oz + scr.side.right.z * scr.size.x + fz + scr.side.up.z * scr.size.y
                );
            } else {
                box.expand(
                        origin.x + fx + ox,
                        origin.y + fy,
                        origin.z + fz + oz,

                        origin.x + ox + scr.side.right.x * scr.size.x + fx + scr.side.up.x * scr.size.y,
                        origin.y + scr.side.right.y * scr.size.x + fy + scr.side.up.y * scr.size.y,
                        origin.z + oz + scr.side.right.z * scr.size.x + fz + scr.side.up.z * scr.size.y
                );
            }
        }

        if (box == null) renderBB = new AABB(worldPosition);
        else renderBB = box.toMc();
    }

    public AABB getRenderBoundingBox() {
        return renderBB;
    }

    public void updateClientSideURL(WDBrowser target, String url) {
        for (ScreenData scr : screens) {
            if (scr.browser == target) {
                String webUrl;
                try {
                    webUrl = ScreenBlockEntity.url(url);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
                boolean blacklisted = WebDisplays.isSiteBlacklisted(url);
                scr.url = blacklisted ? WebDisplays.BLACKLIST_URL : url;
                scr.videoType = VideoType.getTypeFromURL(scr.url);
                ytVolume = Float.POSITIVE_INFINITY;

                if (blacklisted && scr.browser != null)
                    scr.browser.loadURL(WebDisplays.BLACKLIST_URL);

                break;
            }
        }
    }

    public void addFriend(ServerPlayer ply, BlockSide side, NameUUIDPair pair) {
        if (!level.isClientSide()) {
            ScreenData scr = getScreen(side);
            if (scr == null) {
                Log.error("Tried to add friend to invalid screen side %s", side.toString());
                return;
            }

            if (!scr.friends.contains(pair)) {
                scr.friends.add(pair);
                WDPackets.sendToTracking(level, getBlockPos(), new net.montoyo.wd.net.client_bound.S2CMessageOpenGui(
                        new ScreenConfigData(new Vector3i(getBlockPos()), side, scr).updateOnly()));
                setChanged();
            }
        }
    }

    public void removeFriend(ServerPlayer ply, BlockSide side, NameUUIDPair pair) {
        if (!level.isClientSide()) {
            ScreenData scr = getScreen(side);
            if (scr == null) {
                Log.error("Tried to remove friend from invalid screen side %s", side.toString());
                return;
            }

            if (scr.friends.remove(pair)) {
                checkLaserUserRights(scr);
                WDPackets.sendToTracking(level, getBlockPos(), new net.montoyo.wd.net.client_bound.S2CMessageOpenGui(
                        new ScreenConfigData(new Vector3i(getBlockPos()), side, scr).updateOnly()));
                setChanged();
            }
        }
    }

    public void setRights(ServerPlayer ply, BlockSide side, int fr, int or) {
        if (!level.isClientSide()) {
            ScreenData scr = getScreen(side);
            if (scr == null) {
                Log.error("Tried to change rights of invalid screen on side %s", side.toString());
                return;
            }

            scr.friendRights = fr;
            scr.otherRights = or;

            checkLaserUserRights(scr);
            WDPackets.sendToTracking(level, getBlockPos(), new net.montoyo.wd.net.client_bound.S2CMessageOpenGui(
                    new ScreenConfigData(new Vector3i(getBlockPos()), side, scr).updateOnly()));
            setChanged();
        }
    }

    public void type(BlockSide side, String text, BlockPos soundPos) {
        type(side, text, soundPos, null);
    }

    public void type(BlockSide side, String text, BlockPos soundPos, ServerPlayer sender) {
        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Tried to type on invalid screen on side %s", side.toString());
            return;
        }

        if (level.isClientSide()) {
            if (scr.browser != null) {
                try {
                    WebDisplays.PROXY.browserType(scr.browser, text);
                } catch (Throwable t) {
                    Log.warningEx("Suspicious keyboard type packet received...", t);
                }
            }
        } else {
            WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.type(this, side, text));

            if (soundPos != null)
                playSoundAt(WebDisplays.INSTANCE.soundTyping, soundPos, 0.25f, 1.f);
        }
    }

    private void playSoundAt(SoundEvent snd, BlockPos at, float vol, float pitch) {
        double x = at.getX();
        double y = at.getY();
        double z = at.getZ();

        level.playSound(null, x + 0.5, y + 0.5, z + 0.5, snd, SoundSource.BLOCKS, vol, pitch);
    }

    private static String safeName(ItemStack is) {
        return is.getItem().getName(is).getString();
    }

    public boolean addUpgrade(BlockSide side, ItemStack is, Player player, boolean abortIfExisting) {
        if (level.isClientSide()) {
            IUpgrade itemAsUpgrade = (IUpgrade) is.getItem();
            ScreenData scr = getScreen(side);
            ItemStack isCopy = is.copy();
            scr.upgrades.add(isCopy);
            itemAsUpgrade.onInstall(this, side, player, isCopy);
            return false;
        }

        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Tried to add an upgrade on invalid screen on side %s", side.toString());
            return false;
        }

        if (!(is.getItem() instanceof IUpgrade)) {
            Log.error("Tried to add a non-upgrade item %s to screen (%s does not implement IUpgrade)", safeName(is), is.getItem().getClass().getCanonicalName());
            return false;
        }

        if (scr.upgrades.size() >= 16) {
            Log.error("Can't insert upgrade %s in screen %s at %s: too many upgrades already!", safeName(is), side.toString(), getBlockPos().toString());
            return false;
        }

        IUpgrade itemAsUpgrade = (IUpgrade) is.getItem();
        if (abortIfExisting && scr.upgrades.stream().anyMatch(otherStack -> itemAsUpgrade.isSameUpgrade(is, otherStack)))
            return false;

        ItemStack isCopy = is.copy();
        isCopy.setCount(1);

        scr.upgrades.add(isCopy);
        if (player != null && !player.level().isClientSide()) {
            WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.upgrade(this, side, true, is));
            itemAsUpgrade.onInstall(this, side, player, isCopy);
            playSoundAt(WebDisplays.INSTANCE.soundUpgradeAdd, getBlockPos(), 1.0f, 1.0f);
        }
        setChanged();
        return true;
    }

    public boolean hasUpgrade(BlockSide side, ItemStack is) {
        ScreenData scr = getScreen(side);
        if (scr == null)
            return false;

        if (!(is.getItem() instanceof IUpgrade))
            return false;

        IUpgrade itemAsUpgrade = (IUpgrade) is.getItem();
        return scr.upgrades.stream().anyMatch(otherStack -> itemAsUpgrade.isSameUpgrade(is, otherStack));
    }

    public boolean hasUpgrade(BlockSide side, DefaultUpgrade du) {
        ScreenData scr = getScreen(side);
        if (du == DefaultUpgrade.LASERMOUSE) {
            return scr != null && scr.upgrades.stream().anyMatch(du::matchesLaserMouse);
        } else if (du == DefaultUpgrade.REDINPUT) {
            return scr != null && scr.upgrades.stream().anyMatch(du::matchesRedInput);
        } else if (du == DefaultUpgrade.GPS) {
            return scr != null && scr.upgrades.stream().anyMatch(du::matchesGps);
        } else if (du == DefaultUpgrade.REDOUTPUT) {
            return scr != null && scr.upgrades.stream().anyMatch(du::matchesRedOutput);
        } else {
            return false;
        }
    }

    public void removeUpgrade(BlockSide side, ItemStack is, Player player) {
        if (level.isClientSide())
            return;

        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Tried to remove an upgrade on invalid screen on side %s", side.toString());
            return;
        }

        if (!(is.getItem() instanceof IUpgrade)) {
            Log.error("Tried to remove a non-upgrade item %s to screen (%s does not implement IUpgrade)", safeName(is), is.getItem().getClass().getCanonicalName());
            return;
        }

        int idxToRemove = -1;
        IUpgrade itemAsUpgrade = (IUpgrade) is.getItem();

        for (int i = 0; i < scr.upgrades.size(); i++) {
            if (itemAsUpgrade.isSameUpgrade(is, scr.upgrades.get(i))) {
                idxToRemove = i;
                break;
            }
        }

        if (idxToRemove >= 0) {
            dropUpgrade(scr.upgrades.get(idxToRemove), side, player);
            scr.upgrades.remove(idxToRemove);
            if (player != null && !player.level().isClientSide()) {
                WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.upgrade(this, side, false, is));
                playSoundAt(WebDisplays.INSTANCE.soundUpgradeDel, getBlockPos(), 1.0f, 1.0f);
            }
            setChanged();
        } else
            Log.warning("Tried to remove non-existing upgrade %s to screen %s at %s", safeName(is), side.toString(), getBlockPos().toString());
    }

    private void dropUpgrade(ItemStack is, BlockSide side, Player ply) {
        if (!((IUpgrade) is.getItem()).onRemove(this, side, ply, is)) {
            boolean spawnDrop = true;

            if (ply != null) {
                if (ply.isCreative() || ply.addItem(is))
                    spawnDrop = false;
            }

            if (spawnDrop) {
                Vector3f pos = new Vector3f((float) this.getBlockPos().getX(), (float) this.getBlockPos().getY(), (float) this.getBlockPos().getZ());
                pos.addMul(side.backward.toFloat(), 1.5f);

                if (level != null)
                    level.addFreshEntity(new ItemEntity(level, pos.x, pos.y, pos.z, is));
            }
        }
    }

    private ScreenData getScreenForLaserOp(BlockSide side, Player ply) {
        if (level.isClientSide())
            return null;

        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Called laser operation on invalid screen on side %s", side.toString());
            return null;
        }

        if ((scr.rightsFor(ply) & ScreenRights.INTERACT) == 0)
            return null;

        if (scr.upgrades.stream().noneMatch(DefaultUpgrade.LASERMOUSE::matchesLaserMouse)) {
            Log.error("Called laser operation on side %s, but it's missing the laser sensor upgrade", side.toString());
            return null;
        }

        return scr;
    }

    public void laserDownMove(BlockSide side, Player ply, Vector2i pos, boolean down, int button) {
        ScreenData scr = getScreenForLaserOp(side, ply);

        if (scr != null) {
            if (button == -1)
                WDPackets.sendToTrackingExcept(level, getBlockPos(), S2CMessageScreenUpdate.click(this, side, ClickControl.ControlType.MOVE, pos, -1), ply);
            else if (down) {
                // Remember who is holding the button, otherwise laserUp() has nobody to release.
                scr.laserUser = ply;
                WDPackets.sendToTrackingExcept(level, getBlockPos(), S2CMessageScreenUpdate.click(this, side, ClickControl.ControlType.DOWN, pos, button), ply);
            } else
                WDPackets.sendToTrackingExcept(level, getBlockPos(), S2CMessageScreenUpdate.click(this, side, ClickControl.ControlType.UP, pos, button), ply);
        }
    }

    public void laserUp(BlockSide side, Player ply, int button) {
        ScreenData scr = getScreenForLaserOp(side, ply);

        if (scr != null) {
            if (getLaserUser(scr) == null || getLaserUser(scr) == ply) {
                scr.laserUser = null;
                WDPackets.sendToTrackingExcept(level, getBlockPos(), S2CMessageScreenUpdate.click(this, side, ClickControl.ControlType.UP, null, button), ply);
            }
        }
    }

    public void onDestroy(Player ply) {
        for (ScreenData scr : screens) {
            scr.upgrades.forEach(is -> dropUpgrade(is, scr.side, ply));
            scr.upgrades.clear();
        }

        WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.turnOff(getBlockPos(), null));
    }

    public void disableScreen(BlockSide side) {
        ScreenData remove = null;
        for (ScreenData screen : screens) {
            if (screen.side == side) {
                remove = screen;
                break;
            }
        }

        if (remove == null) return;

        if (level != null && !level.isClientSide()) {
            final ScreenData scrn = remove;
            remove.upgrades.forEach(is -> dropUpgrade(is, scrn.side, null));
        }

        remove.upgrades.clear();
        remove.closeBrowser();
        screens.remove(remove);
    }

    public void setOwner(BlockSide side, Player newOwner) {
        if (level.isClientSide()) {
            Log.error("Called ScreenBlockEntity.setOwner() on client...");
            return;
        }

        if (newOwner == null) {
            Log.error("Called ScreenBlockEntity.setOwner() with null owner");
            return;
        }

        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Called ScreenBlockEntity.setOwner() on invalid screen on side %s", side.toString());
            return;
        }

        scr.owner = new NameUUIDPair(newOwner.getGameProfile());
        WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.owner(this, side, scr.owner));
        checkLaserUserRights(scr);
        setChanged();
    }

    public void setRotation(BlockSide side, Rotation rot) {
        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Trying to change rotation of invalid screen on side %s", side.toString());
            return;
        }

        if (level.isClientSide()) {
            boolean oldWasVertical = scr.rotation.isVertical;
            scr.rotation = rot;

            WebDisplays.PROXY.screenUpdateRotationInGui(new Vector3i(getBlockPos()), side, rot);

            if (scr.browser != null && oldWasVertical != rot.isVertical)
                scr.closeBrowser(); //Will be re-created by renderer
        } else {
            scr.rotation = rot;
            WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.rotation(this, side, rot));
            setChanged();
        }
    }

    public void setAutoVolume(BlockSide side, boolean av) {
        ScreenData scr = getScreen(side);
        if (scr == null) {
            Log.error("Trying to toggle auto-volume on invalid screen (side %s)", side.toString());
            return;
        }

        scr.autoVolume = av;

        if (level.isClientSide())
            WebDisplays.PROXY.screenUpdateAutoVolumeInGui(new Vector3i(getBlockPos()), side, av);
        else {
            WDPackets.sendToTracking(level, getBlockPos(), S2CMessageScreenUpdate.autoVolume(this, side, av));
            setChanged();
        }
    }

    public void deactivate() {
        for (ScreenData screen : screens)
            screen.closeBrowser();

        loaded = false;
    }

    public void activate() {
        loaded = true;

        for (ScreenData screen : screens) {
            if (screen.browser == null)
                screen.createBrowser(this, false);
        }
    }

    public void interact(BlockHitResult result, Consumer<Vector2i> func) {
        WebDisplays.PROXY.browserInteract(this, result, func);
    }

    public BlockHitResult trace(BlockSide side, Vec3 start, Vec3 look) {
        AABB box = getRenderBoundingBox();
        double pHitDistance = box.distanceToSqr(start) + 2;

        Vec3 vec32 = start.add(look.x * pHitDistance, look.y * pHitDistance, look.z * pHitDistance);

        box = box.move(-getBlockPos().getX(), -getBlockPos().getY(), -getBlockPos().getZ());

        BlockHitResult bhr = AABB.clip(Arrays.asList(box), start, vec32, getBlockPos());
        if (bhr == null || bhr.getType() != HitResult.Type.BLOCK || bhr.getDirection().ordinal() != side.ordinal()) {
            bhr = AABB.clip(Arrays.asList(box), vec32, start, getBlockPos());
            if (bhr == null || bhr.getType() != HitResult.Type.BLOCK || bhr.getDirection().ordinal() != side.ordinal()) {
                return BlockHitResult.miss(
                        vec32,
                        bhr == null ? Direction.getNearest(net.minecraft.util.Mth.floor(look.x), net.minecraft.util.Mth.floor(look.y), net.minecraft.util.Mth.floor(look.z), null).getOpposite() : bhr.getDirection(),
                        getBlockPos()
                );
            }
        }

        return bhr;
    }
}
