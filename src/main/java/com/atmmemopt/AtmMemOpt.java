package com.atmmemopt;

import com.atmmemopt.config.AtmMemOptConfig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Minimal 26.1.2 scaffold entry point.
 *
 * <p>All optimization modules are gated off in this scaffold step. The original
 * full initialization body is retained in git history (base d828439) and will be
 * restored module-by-module in later port steps; it cannot compile against 26.1.2
 * as-is (removed NeoForge event and gated helper APIs). See PROGRESS.md.
 */
@Mod(AtmMemOpt.MOD_ID)
public final class AtmMemOpt {
    public static final String MOD_ID = "atmmemopt";
    public static final Logger LOGGER = LoggerFactory.getLogger("AtmMemOpt");

    public AtmMemOpt(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, AtmMemOptConfig.SPEC, "atmmemopt-common.toml");
        LOGGER.info("[AtmMemOpt] 26.1.2 scaffold initialized; optimization modules are gated off.");
    }
}
