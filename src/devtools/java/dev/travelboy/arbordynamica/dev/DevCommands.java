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
            .then(Commands.literal("makecodes")
                .then(Commands.argument("species", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                    .then(Commands.argument("minHeight", IntegerArgumentType.integer(4, 40))
                        .then(Commands.argument("maxHeight", IntegerArgumentType.integer(4, 40))
                            .then(Commands.argument("perRadius", IntegerArgumentType.integer(1, 32))
                                .executes(c -> makeCodes(c.getSource(),
                                    net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "species"),
                                    IntegerArgumentType.getInteger(c, "minHeight"), IntegerArgumentType.getInteger(c, "maxHeight"),
                                    IntegerArgumentType.getInteger(c, "perRadius"))))))))
            .then(Commands.literal("check").executes(c -> check(c.getSource())))
            .then(Commands.literal("health")
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 12))
                    .executes(c -> health(c.getSource(), IntegerArgumentType.getInteger(c, "radius")))))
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

    /**
     * Looks for broken trees in the chunks around the player (the outer ring is loaded but not judged): branch networks
     * with no rooty soil under them, rooty soil with no branch on top, and DT leaves with no branch within 4 blocks.
     */
    private static int health(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        BlockPos centre = BlockPos.containing(src.getPosition());
        int ccx = centre.getX() >> 4, ccz = centre.getZ() >> 4;
        java.util.Map<Long, String> branches = new java.util.HashMap<>();
        java.util.Set<Long> rooty = new java.util.HashSet<>();
        java.util.Map<Long, String> leaves = new java.util.HashMap<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            LevelChunk chunk = level.getChunk(ccx + dx, ccz + dz);
            int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y >= top - 48 && y > level.getMinBuildHeight(); y--) {
                    m.set(x0 + x, y, z0 + z);
                    BlockState st = chunk.getBlockState(m);
                    if (st.getBlock() instanceof com.dtteam.dynamictrees.block.branch.BranchBlock b)
                        branches.put(m.asLong(), b.getFamily().getRegistryName().toString());
                    else if (st.getBlock() instanceof SoilBlock) rooty.add(m.asLong());
                    else if (st.getBlock() instanceof com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock)
                        leaves.put(m.asLong(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString());
                }
            }
        }
        int inner = radius - 1;
        java.util.function.LongPredicate judged = p -> {
            BlockPos q = BlockPos.of(p);
            return Math.abs((q.getX() >> 4) - ccx) <= inner && Math.abs((q.getZ() >> 4) - ccz) <= inner;
        };
        Map<String, int[]> fam = new TreeMap<>(); // networks, unrooted
        List<String> examples = new java.util.ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (long start : branches.keySet()) {
            if (seen.contains(start)) continue;
            java.util.ArrayDeque<Long> todo = new java.util.ArrayDeque<>(List.of(start));
            seen.add(start);
            long lowest = start; boolean rooted = false; int size = 0;
            while (!todo.isEmpty()) {
                long p = todo.pop(); size++;
                BlockPos q = BlockPos.of(p);
                if (q.getY() < BlockPos.of(lowest).getY()) lowest = p;
                if (rooty.contains(q.below().asLong())) rooted = true;
                for (Direction d : Direction.values()) {
                    long n = q.relative(d).asLong();
                    if (branches.containsKey(n) && seen.add(n)) todo.push(n);
                }
            }
            if (!judged.test(lowest)) continue;
            int[] c = fam.computeIfAbsent(branches.get(start), k -> new int[4]);
            c[0]++;
            if (!rooted) {
                c[1]++;
                if (examples.size() < 6) examples.add(branches.get(start) + "@" + BlockPos.of(lowest).toShortString() + "x" + size);
            }
        }
        int emptyRooty = 0;
        for (long r : rooty) if (judged.test(r) && !branches.containsKey(BlockPos.of(r).above().asLong())) emptyRooty++;
        Map<String, Integer> orphan = new TreeMap<>();
        int leafTotal = 0;
        for (var e : leaves.entrySet()) {
            if (!judged.test(e.getKey())) continue;
            leafTotal++;
            BlockPos q = BlockPos.of(e.getKey());
            boolean near = false;
            for (int dx = -4; dx <= 4 && !near; dx++) for (int dy = -4; dy <= 4 && !near; dy++) for (int dz = -4; dz <= 4 && !near; dz++)
                if (branches.containsKey(q.offset(dx, dy, dz).asLong())) near = true;
            if (!near) {
                orphan.merge(e.getValue(), 1, Integer::sum);
                if (examples.size() < 10) examples.add("leaf " + e.getValue() + "@" + q.toShortString());
            }
        }
        ChunkData data = ChunkData.get(level, centre);
        StringBuilder sb = new StringBuilder("health ").append(centre.getX()).append(' ').append(centre.getZ())
            .append(" forest=").append(data.getForestType())
            .append(String.format(" T=%.1f GW=%.0f RV=%.2f", EnvironmentHelpers.adjustAvgTempForElev(centre.getY(), data.getAverageSeaLevelTemp(centre)),
                data.getAverageGroundwater(centre), data.getRainVariance(centre)))
            .append(" | ");
        int nets = 0, bad = 0;
        for (var e : fam.entrySet()) {
            nets += e.getValue()[0]; bad += e.getValue()[1];
            sb.append(e.getKey().replace("arbordynamica:", "").replace("dttfc:", "t:")).append(' ')
                .append(e.getValue()[0]).append(e.getValue()[1] > 0 ? "(" + e.getValue()[1] + " broken)" : "").append(", ");
        }
        sb.append("| trees ").append(nets).append(" broken ").append(bad).append(" emptyRooty ").append(emptyRooty)
            .append(" leaves ").append(leafTotal).append(" loose ").append(orphan.values().stream().mapToInt(Integer::intValue).sum());
        say(src, sb.toString());
        if (!orphan.isEmpty()) say(src, "loose leaves: " + orphan);
        if (!examples.isEmpty()) say(src, "examples: " + String.join("; ", examples));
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

    /**
     * Grows the species from a sapling in open air, count times, each until it reaches a random height between
     * minHeight and maxHeight, and writes "extent:code" lines (extent = how far its branches reach sideways) to
     * run/arbordev-jocodes/<species path>.txt. tools/gen_resources.py files each code under every radius it fits.
     */
    private static int makeCodes(CommandSourceStack src, net.minecraft.resources.ResourceLocation id, int minH, int maxH, int count) {
        ServerLevel level = src.getLevel();
        Species species = Species.REGISTRY.get(id);
        if (!species.isValid()) { say(src, "no species " + id); return 0; }
        BlockPos base = BlockPos.containing(src.getPosition());
        StringBuilder out = new StringBuilder();
        net.minecraft.util.RandomSource rand = net.minecraft.util.RandomSource.create(id.hashCode());
        int made = 0, short_ = 0, box = 12;
        StringBuilder heights = new StringBuilder();
        for (int k = 0; k < count; k++) {
            // a fresh plot per tree, on a grid around the command position
            BlockPos c = base.offset((k % 4) * 28, 0, (k / 4) * 28);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-box, -1, -box), c.offset(box, 50, box))) {
                int dy = p.getY() - c.getY();
                level.setBlock(p, dy == -1 ? Blocks.DIRT.defaultBlockState() : dy == 0 ? Blocks.GRASS_BLOCK.defaultBlockState()
                    : Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            BlockPos sapling = c.above();
            species.getSapling().ifPresent(b -> level.setBlock(sapling, b.defaultBlockState(), 2 | 16));
            if (!species.transitionToTree(level, sapling)) { say(src, "transition failed " + id); return 0; }
            int target = minH + rand.nextInt(maxH - minH + 1);
            int[] hx = measure(level, c, box);
            String code = "";
            int[] kept = hx;
            int lastGain = 0, lastH = 0;
            for (int pulse = 0; pulse < 6000 && hx[0] < target && pulse - lastGain < 1500; pulse++) {
                if (pulse % 10 == 0 && level.getBlockState(c).getBlock() instanceof SoilBlock soil) soil.setFertility(level, c, 15);
                com.dtteam.dynamictrees.tree.TreeHelper.growPulse(level, c);
                if (pulse % 3 == 0) hx = measure(level, c, box);
                if (!(level.getBlockState(c).getBlock() instanceof SoilBlock)) break;
                if (hx[0] > lastH) { lastH = hx[0]; lastGain = pulse; }
                if (pulse % 50 == 49) {
                    String now = new com.dtteam.dynamictrees.worldgen.JoCode(level, c).toString();
                    if (!now.isEmpty()) { code = now; kept = hx; }
                }
            }
            if (level.getBlockState(c).getBlock() instanceof SoilBlock) {
                String now = new com.dtteam.dynamictrees.worldgen.JoCode(level, c).toString();
                if (!now.isEmpty()) { code = now; kept = measure(level, c, box); }
            }
            hx = kept;
            if (code.isEmpty()) continue;
            if (hx[0] < minH) short_++;
            out.append(hx[1]).append(':').append(code).append('\n');
            heights.append(hx[0]).append('/').append(hx[1]).append(' ');
            made++;
        }
        try {
            java.nio.file.Path dir = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("arbordev-jocodes");
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Files.writeString(dir.resolve(id.getPath() + ".txt"), out.toString());
        } catch (java.io.IOException e) { say(src, "write failed: " + e); return 0; }
        LOG.info("[arbordev] height/extent {}: {}", id, heights);
        say(src, "makecodes " + id + ": " + made + " codes, " + short_ + " below " + minH);
        return 1;
    }

    /** {height, sideways extent} of the branches above root. */
    private static int[] measure(ServerLevel level, BlockPos root, int box) {
        int top = 0, ext = 0;
        for (BlockPos p : BlockPos.betweenClosed(root.offset(-box, 1, -box), root.offset(box, 50, box))) {
            if (level.getBlockState(p).getBlock() instanceof com.dtteam.dynamictrees.block.branch.BranchBlock) {
                top = Math.max(top, p.getY() - root.getY());
                ext = Math.max(ext, Math.max(Math.abs(p.getX() - root.getX()), Math.abs(p.getZ() - root.getZ())));
            }
        }
        return new int[]{top, ext};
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
