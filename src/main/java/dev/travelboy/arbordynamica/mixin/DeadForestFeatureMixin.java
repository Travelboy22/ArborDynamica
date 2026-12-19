package dev.travelboy.arbordynamica.mixin;

import net.dries007.tfc.world.chunkdata.ChunkData;
import net.dries007.tfc.world.feature.tree.ForestConfig;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps Dynamic Trees TFC's dead-forest pass to TFC's dead forests.
 *
 * <p>The pass runs in every forest chunk and adds as many dead trees as the forest has living ones. TFC's own dead
 * trees are small snags, but Dynamic Trees TFC's are full-size bare trees, so ordinary forests came out about a
 * quarter dead. The pass now only runs where TFC's chunk data says the forest is a dead one. Living forests still get
 * the odd dead tree from the forest pass itself (one in 75 by default), as Dynamic Trees TFC intends.
 */
@Mixin(value = org.labellum.mc.dttfc.util.DeadForestFeature.class, remap = false)
public abstract class DeadForestFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void arbordynamica$onlyInDeadForests(FeaturePlaceContext<ForestConfig> context, CallbackInfoReturnable<Boolean> cir) {
        if (!ChunkData.get(context.level(), context.origin()).getForestType().isDead()) {
            cir.setReturnValue(false);
        }
    }
}
