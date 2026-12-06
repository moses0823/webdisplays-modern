/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.data;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.montoyo.wd.net.BufferUtils;
import net.montoyo.wd.utilities.math.Vector3i;

public class RedstoneCtrlData extends GuiData {
    public Identifier dimension;
    public Vector3i pos;
    public String risingEdgeURL;
    public String fallingEdgeURL;

    public RedstoneCtrlData() {
        super();
    }

    public RedstoneCtrlData(Identifier d, BlockPos p, String r, String f) {
        dimension = d;
        pos = new Vector3i(p);
        risingEdgeURL = r;
        fallingEdgeURL = f;
    }

    @Override
    public String getName() {
        return "RedstoneCtrl";
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        buf.writeUtf(dimension.toString());
        BufferUtils.writeVec3i(buf, pos);
        buf.writeUtf(risingEdgeURL);
        buf.writeUtf(fallingEdgeURL);
    }

    @Override
    public void deserialize(FriendlyByteBuf buf) {
        dimension = Identifier.parse(buf.readUtf());
        pos = BufferUtils.readVec3i(buf);
        risingEdgeURL = buf.readUtf();
        fallingEdgeURL = buf.readUtf();
    }
}
