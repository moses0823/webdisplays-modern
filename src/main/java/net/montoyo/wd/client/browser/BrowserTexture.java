/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port: bridges a MCEF Modern GPU texture into the vanilla texture manager so
 * that it can be bound by a RenderType.
 */

package net.montoyo.wd.client.browser;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.montoyo.wd.utilities.Log;

import java.util.function.Supplier;

public class BrowserTexture extends AbstractTexture {
    private static DynamicTexture fallback;
    private static boolean fallbackWarned;

    private final Supplier<GpuTextureView> viewSupplier;

    public BrowserTexture(Supplier<GpuTextureView> viewSupplier) {
        this.viewSupplier = viewSupplier;
        this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    /**
     * Placeholder shown while CEF has not delivered a frame yet. It is intentionally a
     * bright magenta/dark checkerboard: an almost black placeholder is indistinguishable
     * from a broken screen, which made debugging much harder.
     */
    public static DynamicTexture fallback() {
        if (fallback == null) {
            NativeImage image = new NativeImage(16, 16, false);

            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    boolean light = ((x / 4) + (y / 4)) % 2 == 0;
                    image.setPixelABGR(x, y, light ? 0xFF00FFFF : 0xFF101010);
                }
            }

            fallback = new DynamicTexture(() -> "webdisplays-browser-fallback", image);
        }

        return fallback;
    }

    public static void resetFallback() {
        fallback = null;
        fallbackWarned = false;
    }

    @Override
    public GpuTextureView getTextureView() {
        GpuTextureView view = viewSupplier.get();

        if (view == null) {
            if (!fallbackWarned) {
                fallbackWarned = true;
                Log.warning("A browser has no frame yet; showing the placeholder checkerboard until CEF paints");
            }

            return fallback().getTextureView();
        }

        return view;
    }

    @Override
    public GpuTexture getTexture() {
        GpuTextureView view = viewSupplier.get();
        return view != null ? view.texture() : fallback().getTexture();
    }

    @Override
    public void close() {
        // The GPU texture is owned by the browser, never close it here.
    }
}
