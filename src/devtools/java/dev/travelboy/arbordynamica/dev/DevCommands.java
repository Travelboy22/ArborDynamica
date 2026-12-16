package dev.travelboy.arbordynamica.dev;

import com.dtteam.dynamictrees.api.worldgen.LevelContext;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.tree.species.Species;
import com.dtteam.dynamictrees.worldgen.DynamicTreeGenerationContext;
import com.dtteam.dynamictrees.worldgen.JoCodeRegistry;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.logging.LogUtils;
import dev.travelboy.arbordynamica.ArborDynamica;
import net.dries007.tfc.util.EnvironmentHelpers;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Dev-only test commands (devtools source set, never in the mod jar). */
@EventBusSubscriber(modid = ArborDynamica.MOD_ID)
public final class DevCommands {
    private static final Logger LOG = LogUtils.getLogger();

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("arbordev").requires(s -> s.hasPermission(2))
            .then(Commands.literal("spot")
                .then(Commands.argument("x", IntegerArgumentType.integer())
                    .then(Commands.argument("z", IntegerArgumentType.integer())
                        .then(Commands.argument("radius", IntegerArgumentType.integer(0, 8))
                            .executes(c -> spot(c.getSource(), IntegerArgumentType.getInteger(c, "x"),
                                IntegerArgumentType.getInteger(c, "z"), IntegerArgumentType.getInteger(c, "radius")))))))
            .then(Commands.literal("tree")
                .then(Commands.argument("species", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("radius", IntegerArgumentType.integer(2, 8))
                            .executes(c -> tree(c.getSource(), net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "species"),
                                BlockPosArgument.getLoadedBlockPos(c, "pos"), IntegerArgumentType.getInteger(c, "radius")))))))
            .then(Commands.literal("breakleaves")
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 200))
                    .executes(c -> breakLeaves(c.getSource(), IntegerArgumentType.getInteger(c, "count")))))
            .then(Commands.literal("check").executes(c -> check(c.getSource())))
            .then(Commands.literal("scan")
                .then(Commands.argument("step", IntegerArgumentType.integer(64))
                    .then(Commands.argument("points", IntegerArgumentType.integer(1, 15))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(0, 8))
                            .executes(c -> scan(c.getSource(), IntegerArgumentType.getInteger(c, "step"),
                                IntegerArgumentType.getInteger(c, "points"), IntegerArgumentType.getInteger(c, "radius")))))))
            .then(Commands.literal("plant")
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                    .then(Commands.argument("radius", IntegerArgumentType.integer(2, 8))
                        .executes(c -> plant(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"), IntegerArgumentType.getInteger(c, "radius")))))));
    }

    private static List<Species> ours() {
        return Species.REGISTRY.getAll().stream()
            .filter(s -> s.getRegistryName().getNamespace().equals(ArborDynamica.MOD_ID))
            .sorted(Comparator.comparing(s -> s.getRegistryName().toString())).toList();
    }

    private static void say(CommandSourceStack src, String msg) {
        LOG.info("[arbordev] {}", msg);
        src.sendSuccess(() -> Component.literal(msg), false);
    }

    private static int check(CommandSourceStack src) {
        int problems = 0, common = 0;
        for (Species s : ours()) {
            String name = s.getRegistryName().toString();
            StringBuilder bad = new StringBuilder();
            if (!s.isValid()) bad.append(" invalid");
            Map<Integer, ?> codes = JoCodeRegistry.getCodes(s.getRegistryName(), false);
            for (int r = 2; r <= 8; r++) if (!codes.containsKey(r)) bad.append(" no-codes-r").append(r);
            if (s.getFamily().getCommonSpecies() == s) {
                common++;
                if (s.getSeed().isEmpty()) bad.append(" no-seed");
                if (s.getSapling().isEmpty()) bad.append(" no-sapling");
                if (s.getFamily().getBranch().isEmpty()) bad.append(" no-branch");
                if (s.getFamily().getPrimitiveLog().isEmpty()) bad.append(" no-log");
            }
            if (s.getLeavesProperties().getDynamicLeavesState().isAir() && !name.endsWith("_dead")) bad.append(" no-leaves");
            if (!bad.isEmpty()) {
                problems++;
                say(src, "PROBLEM " + name + ":" + bad);
            } else {
                LOG.info("[arbordev] ok {} log={} leaves={} seed={}", name,
                    s.getFamily().getPrimitiveLog().map(Object::toString).orElse("-"),
                    s.getLeavesProperties().getRegistryName(), s.getSeed().map(Object::toString).orElse("-"));
            }
        }
        say(src, "check: " + ours().size() + " species, " + common + " families, " + problems + " problems");
        return 1;
    }

    /** Generates a grid of spots (step blocks apart, points x points, centred on 0,0) and counts the DT trees there. */
    private static int scan(CommandSourceStack src, int step, int points, int radius) {
        ServerLevel level = src.getLevel();
        Map<String, Integer> total = new TreeMap<>();
        Map<String, String> where = new TreeMap<>();
        int half = points / 2;
        for (int gx = -half; gx <= half; gx++) {
            for (int gz = -half; gz <= half; gz++) {
                int cx = (gx * step) >> 4, cz = (gz * step) >> 4;
                Map<String, Integer> here = new TreeMap<>();
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        LevelChunk chunk = level.getChunk(cx + dx, cz + dz);
                        countChunk(level, chunk, here);
                    }
                }
                BlockPos centre = new BlockPos(gx * step, 0, gz * step);
                BlockPos surface = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, centre);
                ChunkData data = ChunkData.get(level, surface);
                float temp = EnvironmentHelpers.adjustAvgTempForElev(surface.getY(), data.getAverageSeaLevelTemp(surface));
                String climate = String.format("T=%.1f GW=%.0f RV=%.2f y=%d forest=%s", temp, data.getAverageGroundwater(surface),
                    data.getRainVariance(surface), surface.getY(), data.getForestType().getSerializedName());
                LOG.info("[arbordev] spot {} {} {}: {}", centre.getX(), centre.getZ(), climate, here);
                here.forEach((k, v) -> {
                    total.merge(k, v, Integer::sum);
                    where.putIfAbsent(k, centre.getX() + " " + centre.getZ());
                });
            }
        }
        long afc = total.entrySet().stream().filter(e -> e.getKey().startsWith(ArborDynamica.MOD_ID)).count();
        int afcTrees = total.entrySet().stream().filter(e -> e.getKey().startsWith(ArborDynamica.MOD_ID)).mapToInt(Map.Entry::getValue).sum();
        int other = total.entrySet().stream().filter(e -> !e.getKey().startsWith(ArborDynamica.MOD_ID)).mapToInt(Map.Entry::getValue).sum();
        total.forEach((k, v) -> LOG.info("[arbordev] total {} = {} (first at {})", k, v, where.get(k)));
        say(src, "scan: " + afcTrees + " AFC trees of " + afc + " kinds, " + other + " other DT trees");
        return 1;
    }

    /** Places one tree on the ground column at pos (worldgen style) and counts its branches and leaves. */
    private static int tree(CommandSourceStack src, net.minecraft.resources.ResourceLocation id, BlockPos pos, int radius) {
        ServerLevel level = src.getLevel();
        Species s = Species.REGISTRY.get(id);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, pos).below();
        boolean ok = s.generate(new DynamicTreeGenerationContext(LevelContext.create(level), s, ground, ground.mutable(),
            level.getBiome(ground), Direction.SOUTH, radius, true));
        int branches = 0, leaves = 0;
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-10, 0, -10), ground.offset(10, 40, 10))) {
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof com.dtteam.dynamictrees.block.branch.BranchBlock) branches++;
            if (st.getBlock() instanceof com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock) leaves++;
        }
        say(src, id + " at " + ground.toShortString() + " on " + level.getBlockState(ground).getBlock() + ": generated=" + ok
            + " branches=" + branches + " leaves=" + leaves);
        return 1;
    }

    /** The player breaks up to count Dynamic Trees leaves near them through the normal survival break path. */
    private static int breakLeaves(CommandSourceStack src, int count) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer player = src.getPlayerOrException();
        ServerLevel level = src.getLevel();
        BlockPos at = player.blockPosition();
        int broken = 0;
        Map<String, Integer> kinds = new TreeMap<>();
        for (BlockPos p : BlockPos.withinManhattan(at, 12, 20, 12)) {
            if (broken >= count) break;
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock) {
                String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
                if (player.gameMode.destroyBlock(p.immutable())) {
                    broken++;
                    kinds.merge(id, 1, Integer::sum);
                }
            }
        }
        say(src, "broke " + broken + " leaves with " + player.getMainHandItem() + ": " + kinds);
        return 1;
    }

    private static int spot(CommandSourceStack src, int x, int z, int radius) {
        ServerLevel level = src.getLevel();
        Map<String, Integer> here = new TreeMap<>();
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++)
                countChunk(level, level.getChunk((x >> 4) + dx, (z >> 4) + dz), here);
        say(src, "spot " + x + " " + z + ": " + here);
        return 1;
    }

    private static void countChunk(ServerLevel level, LevelChunk chunk, Map<String, Integer> counts) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y > top - 48 && y > level.getMinBuildHeight(); y--) {
                    pos.set(x0 + x, y, z0 + z);
                    BlockState state = chunk.getBlockState(pos);
                    if (state.getBlock() instanceof SoilBlock soil) {
                        Species s = soil.getSpecies(state, level, pos.immutable());
                        counts.merge(s.getRegistryName().toString(), 1, Integer::sum);
                        if (s == Species.NULL_SPECIES || s.getRegistryName().getPath().endsWith("_dead")) {
                            LOG.info("[arbordev] {} at {}: soil {} above {} / {}", s.getRegistryName(), pos.toShortString(),
                                state, chunk.getBlockState(pos.above()), level.getBlockState(pos.above(2)));
                        }
                        break;
                    }
                }
            }
        }
    }

    /** Places every Arbor Dynamica tree (no undergrowth) in rows east of pos, on a fresh grass floor. */
    private static int plant(CommandSourceStack src, BlockPos origin, int radius) {
        ServerLevel level = src.getLevel();
        List<Species> list = ours().stream().filter(s -> !s.getRegistryName().getPath().endsWith("_undergrowth")).toList();
        int spacing = 2 * radius + 4, perRow = 10, placed = 0;
        LevelContext ctx = LevelContext.create(level);
        for (int i = 0; i < list.size(); i++) {
            Species s = list.get(i);
            BlockPos ground = origin.offset((i % perRow) * spacing, 0, (i / perRow) * spacing);
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    for (int dy = 1; dy <= 40; dy++) level.setBlock(ground.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(ground.offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    level.setBlock(ground.offset(dx, -1, dz), Blocks.DIRT.defaultBlockState(), 2);
                }
            }
            boolean ok = s.generate(new DynamicTreeGenerationContext(ctx, s, ground, ground.mutable(),
                level.getBiome(ground), Direction.SOUTH, radius, false));
            if (ok) placed++;
            else say(src, "plant failed: " + s.getRegistryName());
            LOG.info("[arbordev] planted {} at {}", s.getRegistryName(), ground.toShortString());
        }
        say(src, "plant: " + placed + "/" + list.size() + " trees");
        return 1;
    }
}
