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

import java.util.function.Supplier;

public class BrowserTexture extends AbstractTexture {
    private static DynamicTexture fallback;

    private final Supplier<GpuTextureView> viewSupplier;

    public BrowserTexture(Supplier<GpuTextureView> viewSupplier) {
        this.viewSupplier = viewSupplier;
        this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    public static DynamicTexture fallback() {
        if (fallback == null) {
            NativeImage image = new NativeImage(1, 1, false);
            image.setPixelABGR(0, 0, 0xFF202020);
            fallback = new DynamicTexture(() -> "webdisplays-browser-fallback", image);
        }

        return fallback;
    }

    public static void resetFallback() {
        fallback = null;
    }

    @Override
    public GpuTextureView getTextureView() {
        GpuTextureView view = viewSupplier.get();
        return view != null ? view : fallback().getTextureView();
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
