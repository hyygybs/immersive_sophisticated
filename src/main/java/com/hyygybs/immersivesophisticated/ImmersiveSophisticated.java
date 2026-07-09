package com.hyygybs.immersivesophisticated;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(ImmersiveSophisticated.MOD_ID)
public final class ImmersiveSophisticated {
    public static final String MOD_ID = "immersive_sophisticated";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ImmersiveSophisticated() {
        LOGGER.info("Initialized {}", MOD_ID);
    }
}
