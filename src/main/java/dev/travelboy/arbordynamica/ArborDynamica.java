package dev.travelboy.arbordynamica;

import com.dtteam.dynamictrees.registry.NeoForgeRegistryHandler;
import net.dries007.tfc.common.TFCCreativeTabs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * Arbor Dynamica: ArborFirmaCraft's trees as Dynamic Trees, next to Dynamic Trees TFC.
 *
 * Almost everything is data in the jar's tree pack ({@code trees/arbordynamica}) and data pack. This class only
 * lets Dynamic Trees create the branch, leaves, sapling and seed blocks and items for that tree pack under this
 * mod's id, puts the seeds in TFC's creative tab, and (on the client) registers the seasonal leaves model.
 */
@Mod(ArborDynamica.MOD_ID)
public final class ArborDynamica {
    public static final String MOD_ID = "arbordynamica";

    public ArborDynamica(IEventBus modBus, ModContainer container) {
        NeoForgeRegistryHandler.setup(MOD_ID, modBus);
        modBus.addListener(ArborDynamica::onCreativeTabs);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            dev.travelboy.arbordynamica.client.ClientSetup.init(modBus);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == TFCCreativeTabs.TFC_NATURAL_BLOCKS.tab().get()) {
            BuiltInRegistries.ITEM.entrySet().forEach(entry -> {
                if (entry.getKey().location().getNamespace().equals(MOD_ID)) {
                    event.accept(entry.getValue());
                }
            });
        }
    }
}
