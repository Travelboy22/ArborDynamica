package dev.travelboy.arbordynamica.mixin;

import com.dtteam.dynamictrees.api.worldgen.LevelContext;
import com.dtteam.dynamictrees.systems.poissondisc.PoissonDisc;
import com.dtteam.dynamictrees.tree.TreeHelper;
import com.dtteam.dynamictrees.worldgen.feature.DynamicTreeFeature;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.dries007.tfc.world.feature.tree.ForestConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import org.labellum.mc.dttfc.util.DFEFeature;
import org.labellum.mc.dttfc.util.DeadForestFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Function;

/**
 * Stops Dynamic Trees TFC's world-gen from planting trees into each other.
 *
 * <p>When a new Dynamic Trees tree touches another tree of its family, the two join into one branch network with two
 * roots. Dynamic Trees then clears that whole network away and tries the new tree once more. The old tree loses its
 * trunk or disappears, which leaves crowns floating, trunks without a base, bare branch pieces and loose leaves.
 * Two parts of Dynamic Trees TFC's forest cause this:
 * <ul>
 * <li>The dead-forest pass runs in every forest and drops dead trees at random spots, with nothing to keep them off the
 * trees the forest pass placed a moment before. A dead tree is now skipped where another tree's branches are within
 * its reach (the pass tries other spots, as it does when a spot fails).</li>
 * <li>Undergrowth bushes only check for branches two blocks around and two up, so they grow into the low branches of
 * their own kind of tree. The check now covers the whole space a bush can reach.</li>
 * </ul>
 */
@Mixin(value = org.labellum.mc.dttfc.util.DynamicForestFeature.class, remap = false)
public abstract class DynamicForestFeatureMixin {
    @Unique private static final int BUSH_REACH = 4;   // a bush spreads up to 3 blocks; one more so it can't touch
    @Unique private static final int BUSH_HEIGHT = 6;  // bushes stay low, tree branches above this can't be reached
    @Unique private static final int DEAD_REACH = 6;   // dead trees are drawn at radius 4; two more to keep a gap
    @Unique private static final int DEAD_HEIGHT = 16; // tall enough for the lower crowns of the trees around

    @Inject(method = "isAreaClear", at = @At("HEAD"), cancellable = true)
    private void arbordynamica$keepBushesOffTrees(WorldGenLevel level, BlockPos.MutableBlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (arbordynamica$branchNear(level, pos, BUSH_REACH, -1, BUSH_HEIGHT)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "generateTree", at = @At("HEAD"), cancellable = true)
    private void arbordynamica$keepDeadTreesOffTrees(LevelContext levelContext, WorldGenLevel level, PoissonDisc circle, BlockPos originPos,
                                                     BlockPos groundPos, ChunkData data, RandomSource random, ForestConfig config,
                                                     Function<DFEFeature.Entry, ResourceLocation> speciesFinder,
                                                     CallbackInfoReturnable<DynamicTreeFeature.GeneratorResult> cir) {
        if ((Object) this instanceof DeadForestFeature && arbordynamica$branchNear(level, groundPos, DEAD_REACH, 1, DEAD_HEIGHT)) {
            cir.setReturnValue(DynamicTreeFeature.GeneratorResult.FAIL_GENERATION);
        }
    }

    @Unique
    private static boolean arbordynamica$branchNear(WorldGenLevel level, BlockPos centre, int reach, int fromY, int toY) {
        BlockPos.MutableBlockPos check = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = fromY; dy <= toY; dy++) {
                    check.setWithOffset(centre, dx, dy, dz);
                    if (TreeHelper.isBranch(level.getBlockState(check))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
