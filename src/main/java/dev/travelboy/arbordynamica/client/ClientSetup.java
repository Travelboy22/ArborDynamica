package dev.travelboy.arbordynamica.client;

import dev.travelboy.arbordynamica.ArborDynamica;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class ClientSetup {
    private ClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientSetup::onRegisterGeometryLoaders);
    }

    private static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ArborDynamica.id("seasonal_leaves"), new SeasonalLeavesModelLoader());
    }
}
