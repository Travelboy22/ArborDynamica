package dev.travelboy.arbordevtools;

import dev.travelboy.arbordynamica.dev.DevCommands;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

/** Wraps the dev-only /arbordev commands as a separate test jar for pack clones. Never shipped. */
@Mod("arbordevtools")
public final class ArborDevTools {
    public ArborDevTools() {
        NeoForge.EVENT_BUS.addListener(DevCommands::register);
    }
}
