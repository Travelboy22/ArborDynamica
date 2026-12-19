"""Generates Arbor Dynamica's tree pack, data and assets.

Usage (from the project folder):
    python tools/gen_resources.py <extracted afc jar> <extracted dttfc jar>

Everything under src/main/resources/{trees,data,assets}/... that this script writes is generated: edit the tables
here and run it again instead of editing the output. Seed textures are made separately by tools/SeedTextures.java.

Inputs read from the two jars (both MIT):
- ArborFirmaCraft: its forest entries (climates, groundcover, logs), its tree list (conifer, flower offset) and
  English names.
- Dynamic Trees TFC: the growth settings and JoCodes (tree shapes for world generation) of the TFC tree each AFC
  tree is modelled on, and its forest entries for TFC's own trees (which get AFC's climates).
"""
import json
import os
import re
import shutil
import sys

MOD = "arbordynamica"
AFC, DTTFC = sys.argv[1], sys.argv[2]
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ROOT = os.path.normpath(ROOT)

# AFC tree -> the Dynamic Trees TFC tree it is modelled on (shape, growth settings and JoCodes), chosen by the
# real tree's form. Optional extra species settings follow.
TEMPLATE = {
    "gum_arabic": "acacia",
    "acacia_koa": "acacia",
    "mpingo_blackwood": "blackwood",
    "mountain_fir": "douglas_fir",
    "balsam_fir": "spruce",
    "scrub_hickory": "hickory",
    "red_silk_cotton": "kapok",
    "bigleaf_maple": "maple",
    "weeping_maple": "willow",
    "live_oak": "oak",
    "black_oak": "oak",
    "jaggery_palm": "palm",
    "stone_pine": "acacia",
    "red_pine": "pine",
    "tamarack": "spruce",
    "giant_rosewood": "rosewood",
    "coast_redwood": "sequoia",
    "coast_spruce": "spruce",
    "sitka_spruce": "spruce",
    "black_spruce": "spruce",
    "atlas_cedar": "douglas_fir",
    "weeping_willow": "willow",
    "rainbow_eucalyptus": "birch",
    "eucalyptus": "birch",
    "mountain_ash": "birch",
    "baobab": "chestnut",
    "hevea": "hevea",
    "mahogany": "kapok",
    "small_leaf_mahogany": "oak",
    "sapele_mahogany": "kapok",
    "tualang": "kapok",
    "teak": "sycamore",
    "cypress": "spruce",
    "weeping_cypress": "willow",
    "redcedar": "sequoia",  # AFC marks it a conifer
    "bald_cypress": "douglas_fir",
    "fig": "oak",
    "rubber_fig": "chestnut",
    "ipe": "ash",
    "ironwood": "hickory",
    "lebombo_ironwood": "acacia",
    "horsetail_ironwood": "pine",
    "iroko_teak": "kapok",
    "flame_of_the_forest": "acacia",
    "poplar": "aspen",
    "araucaria": "pine",
    "kauri": "sequoia",
    "columnar_araucaria": "spruce",
    "parana": "pine",
    "huangshan_pine": "pine",
    "dawn_redwood": "sequoia",
    "hardy_chestnut": "chestnut",
    "ginkgo": "maple",
    "mahoe": "oak",
    "beech": "chestnut",
    "rauli_beech": "ash",
    "black_beech": "hickory",
    "chinquapin": "chestnut",
    "juniper": "white_cedar",
}

# AFC trees much taller than the TFC tree they borrow from (AFC's own tree structures, median height vs the
# template's JoCodes). They get their own JoCodes, grown in a dev world to this height range with
# `/arbordev makecodes` (tools/jocodes/<tree>.txt), and enough signal energy to grow that tall.
GIANTS = {
    "coast_redwood": (18, 20),
    "redcedar": (18, 20),
    "teak": (17, 23),
    "ipe": (16, 23),
    "ironwood": (17, 21),
    "columnar_araucaria": (14, 21),
    "eucalyptus": (12, 17),
    "ginkgo": (13, 16),
    "kauri": (13, 16),
    "rauli_beech": (13, 16),
    "acacia_koa": (12, 16),
}

# Growth settings for giants whose template branches out too early to reach AFC's height (tuned by growing them
# with /arbordev makecodes): more upward growth and a higher first branch.
GIANT_TUNING = {
    "teak": {"up_probability": 4, "lowest_branch_height": 5},
    "ipe": {"up_probability": 4, "lowest_branch_height": 5},
    "ironwood": {"up_probability": 4, "lowest_branch_height": 5},
    "ginkgo": {"up_probability": 3, "lowest_branch_height": 4},
    "rauli_beech": {"up_probability": 3, "lowest_branch_height": 4},
    "acacia_koa": {"up_probability": 2, "lowest_branch_height": 5},
    # conifer giants: weaker side branches keep them narrow (as Dynamic Trees' own mega spruce does)
    "coast_redwood": {"growth_logic_kit": {"name": "conifer", "properties": {"energy_divisor": 5}}},
    "redcedar": {"growth_logic_kit": {"name": "conifer", "properties": {"energy_divisor": 5}}},
    "columnar_araucaria": {"growth_logic_kit": {"name": "conifer", "properties": {"energy_divisor": 5}}},
    "kauri": {"growth_logic_kit": {"name": "conifer", "properties": {"energy_divisor": 5}}},
}

# hevea has JoCodes in Dynamic Trees TFC but no species there: these are its growth settings (oak-like).
EXTRA_TEMPLATE_SPECIES = {"hevea": {"can_bone_meal_tree": False}}
EXTRA_TEMPLATE_LEAVES = {"hevea": {}}
EXTRA_TEMPLATE_FAMILY = {"hevea": {}}
# Templates with an undergrowth species in DT TFC get one here too. hevea follows oak.
UNDERGROWTH_LIKE = {"hevea": "oak"}

# AFC unique logs: own bark, stripped into the parent wood's stripped log.
UNIQUE_LOG_PARENT = {
    "rainbow_eucalyptus": "afc:eucalyptus",
    "black_oak": "tfc:oak",
    "gum_arabic": "tfc:acacia",
    "redcedar": "afc:cypress",
    "rubber_fig": "afc:fig",
    "poplar": "tfc:aspen",
    "kauri": "afc:araucaria",
}


def read_json(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def write_json(rel, obj):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def copy_file(src, rel):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    shutil.copyfile(src, path)


def write_text(rel, text):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def strip_comment(obj):
    return {k: v for k, v in obj.items() if k != "__comment__"}


def afc_enums():
    """conifer and flower offset for every AFC tree, read from its TreeSpecies and AFCWood enums."""
    out = {}
    pat = re.compile(r"^\s+([A-Z_]+)\((true|false),\s*([0-9.]+)F")
    for cls in ("TreeSpecies", "AFCWood"):
        src = os.path.join(AFC, "_src", cls + ".java")
        with open(src, encoding="utf-8") as f:
            for line in f:
                m = pat.match(line)
                if m:
                    out[m.group(1).lower()] = (m.group(2) == "true", float(m.group(3)))
    return out


def structure_log(name):
    """The log AFC builds this tree from, read from its structure files (what a felled AFC tree drops)."""
    import collections, gzip
    folder = os.path.join(AFC, "data/afc/structure", name)
    counts = collections.Counter()
    if os.path.isdir(folder):
        for fn in os.listdir(folder):
            if fn.endswith(".nbt"):
                with gzip.open(os.path.join(folder, fn)) as f:
                    data = f.read()
                for m in re.finditer(rb"(afc|tfc):wood/log/([a-z_]+)", data):
                    counts[m.group(0).decode()] += 1
    return counts.most_common(1)[0][0] if counts else None


def log_id(entry, name=None):
    if name:
        log = structure_log(name)
        if log:
            return log
    log = entry.get("fallen_log")
    if log:
        return log
    name = entry["bush_log"]["Name"]
    return name.replace("wood/wood/", "wood/log/")


def tex(block_id, kind):
    ns, path = block_id.split(":")
    wood = path.split("/")[-1]
    return f"{ns}:block/wood/{kind}/{wood}"


def stripped_log(log):
    ns, path = log.split(":")
    wood = path.split("/")[-1]
    if ns == "afc" and wood in UNIQUE_LOG_PARENT:
        pns, pwood = UNIQUE_LOG_PARENT[wood].split(":")
        return f"{pns}:wood/stripped_log/{pwood}"
    return f"{ns}:wood/stripped_log/{wood}"


def check_texture(tex_id):
    ns, path = tex_id.split(":")
    base = {"afc": AFC, "tfc": None, "dttfc": DTTFC}[ns]
    if base is None:
        return True
    return os.path.exists(os.path.join(base, "assets", ns, "textures", path + ".png"))


def main():
    for sub in ("trees", "data", f"assets/{MOD}/models", f"assets/{MOD}/blockstates", f"assets/{MOD}/lang", f"assets/{MOD}/textures/block"):
        shutil.rmtree(os.path.join(ROOT, sub), ignore_errors=True)

    enums = afc_enums()
    lang_src = read_json(os.path.join(AFC, "assets/afc/lang/en_us.json"))
    tag = read_json(os.path.join(AFC, "data/tfc/tags/worldgen/configured_feature/forest_trees.json"))["values"]
    dt = os.path.join(DTTFC, "trees/dttfc")

    trees = []
    for value in tag:
        ns, path = value.split(":")
        name = path.removeprefix("tree/").removesuffix("_entry")
        if ns == "afc" and name not in [t["name"] for t in trees]:
            entry = read_json(os.path.join(AFC, "data/afc/worldgen/configured_feature", path + ".json"))["config"]
            trees.append({"name": name, "entry": entry})
    missing = [t["name"] for t in trees if t["name"] not in TEMPLATE]
    assert not missing, f"no template for {missing}"

    lang = {}
    thick = set()
    forest, dead_forest = [], []
    branches, leaves_blocks, saplings = [], [], []

    for t in trees:
        name, entry = t["name"], t["entry"]
        tpl = TEMPLATE[name]
        conifer, flower = enums[name]
        log = log_id(entry, name)
        slog = stripped_log(log)
        leaves = f"afc:wood/leaves/{name}"
        title = lang_src[f"block.afc.wood.leaves.{name}"].removesuffix(" Leaves")
        palm = tpl == "palm"

        # ---- tree pack: family, leaves, species, JoCodes ----
        if tpl in EXTRA_TEMPLATE_FAMILY:
            tfam, tleaves, tspecies = EXTRA_TEMPLATE_FAMILY[tpl], EXTRA_TEMPLATE_LEAVES[tpl], EXTRA_TEMPLATE_SPECIES[tpl]
        else:
            tfam = strip_comment(read_json(f"{dt}/families/{tpl}.json"))
            tleaves = strip_comment(read_json(f"{dt}/leaves_properties/{tpl}.json"))
            tspecies = strip_comment(read_json(f"{dt}/species/{tpl}.json"))

        fam = {k: v for k, v in tfam.items() if k not in ("common_species", "common_leaves", "primitive_log", "primitive_stripped_log")}
        write_json(f"trees/{MOD}/families/{name}.json", {
            **({"type": fam.pop("type")} if "type" in fam else {}),
            "common_species": f"{MOD}:{name}",
            "common_leaves": f"{MOD}:{name}",
            "primitive_log": log,
            "primitive_stripped_log": slog,
            **fam,
        })
        lp = {k: v for k, v in tleaves.items() if k != "primitive_leaves"}
        write_json(f"trees/{MOD}/leaves_properties/{name}.json", {"primitive_leaves": leaves, **lp})
        sp = {k: v for k, v in tspecies.items() if k not in ("family", "leaves_properties")}
        species = {**({"type": sp.pop("type")} if "type" in sp else {}), "family": f"{MOD}:{name}"}
        if palm:
            species["leaves_properties"] = f"{MOD}:{name}"
        species.update(sp)
        if name in GIANTS:
            # A DT tree tops out at roughly two thirds of its signal energy (measured with /arbordev makecodes).
            species["signal_energy"] = max(species.get("signal_energy", 16), round(GIANTS[name][1] * 1.5))
            species.update(GIANT_TUNING.get(name, {}))
        write_json(f"trees/{MOD}/species/{name}.json", species)
        if palm:
            dead = {**species, "type": "dttfc:dead_palm"}
            dead.pop("leaves_properties", None)
        else:
            dead = {"type": "dttfc:dead", "family": f"{MOD}:{name}", "can_bone_meal_tree": False}
        write_json(f"trees/{MOD}/species/{name}_dead.json", dead)
        own = os.path.join(os.path.dirname(os.path.abspath(__file__)), "jocodes", name + ".txt")
        if name in GIANTS and os.path.exists(own):
            text = giant_jo_codes(own, f"{dt}/jo_codes/{tpl}.txt")
            write_text(f"trees/{MOD}/jo_codes/{name}.txt", text)
            write_text(f"trees/{MOD}/jo_codes/{name}_dead.txt", text)
        else:
            copy_file(f"{dt}/jo_codes/{tpl}.txt", f"trees/{MOD}/jo_codes/{name}.txt")
            copy_file(f"{dt}/jo_codes/{tpl}.txt", f"trees/{MOD}/jo_codes/{name}_dead.txt")

        ug_tpl = UNDERGROWTH_LIKE.get(tpl, tpl)
        has_ug = os.path.exists(f"{dt}/species/{ug_tpl}_undergrowth.json")
        if has_ug:
            ugl = strip_comment(read_json(f"{dt}/leaves_properties/{ug_tpl}_undergrowth.json"))
            ugl["primitive_leaves"] = leaves
            write_json(f"trees/{MOD}/leaves_properties/{name}_undergrowth.json", ugl)
            ugs = strip_comment(read_json(f"{dt}/species/{ug_tpl}_undergrowth.json"))
            ugs["family"] = f"{MOD}:{name}"
            ugs["leaves_properties"] = f"{MOD}:{name}_undergrowth"
            write_json(f"trees/{MOD}/species/{name}_undergrowth.json", ugs)
            copy_file(f"{dt}/jo_codes/{ug_tpl}_undergrowth.txt", f"trees/{MOD}/jo_codes/{name}_undergrowth.txt")

        # ---- world generation: a Dynamic Trees TFC forest entry with AFC's own climate and groundcover ----
        e = dict(entry)
        e["normal_tree"] = "dttfc:noop"
        e["dead_tree"] = "dttfc:noop"
        e.pop("old_growth_tree", None)
        e.pop("krummholz", None)
        feature = {"type": "dttfc:forest_entry", "config": {
            "entry": e,
            "species": f"{MOD}:{name}",
            "dead_species": f"{MOD}:{name}_dead",
        }}
        if has_ug:
            feature["config"]["undergrowth_species"] = f"{MOD}:{name}_undergrowth"
        write_json(f"data/{MOD}/worldgen/configured_feature/{name}.json", feature)
        forest.append(f"{MOD}:{name}")
        dead_forest.append(f"{MOD}:{name}")

        # ---- loot ----
        write_branch_loot(name, log)
        write_branch_loot("stripped_" + name, slog)
        write_json(f"data/{MOD}/loot_table/trees/voluntary/{name}.json", {"type": "dynamictrees:voluntary", "pools": [
            {"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}_seed", "conditions": [
                {"condition": "dynamictrees:voluntary_seed_drop_chance", "rarity": 1.0}]}]}]})
        leaf_sets = [name] + ([name + "_undergrowth"] if has_ug else [])
        for ls in leaf_sets:
            write_json(f"data/{MOD}/loot_table/trees/leaves/{ls}.json", TREE_LEAVES_LOOT)
            write_json(f"data/{MOD}/loot_table/blocks/{ls}_leaves.json", leaves_block_loot(leaves))
        for b in (f"{name}_branch", f"stripped_{name}_branch", f"{name}_sapling"):
            write_json(f"data/{MOD}/loot_table/blocks/{b}.json", {"type": "minecraft:block", "pools": []})

        branches += [f"{MOD}:{name}_branch", f"{MOD}:stripped_{name}_branch"]
        leaves_blocks += [f"{MOD}:{ls}_leaves" for ls in leaf_sets]
        saplings.append(f"{MOD}:{name}_sapling")

        # ---- assets ----
        bark, rings = tex(log, "log"), tex(log, "log_top")
        sbark, srings = tex(slog, "stripped_log"), tex(slog, "stripped_log_top")
        for t_ in (bark, rings, sbark, srings):
            assert check_texture(t_), f"{name}: missing texture {t_}"
        if fam.get("max_branch_radius", 8) > 8:
            thick.update((rings, srings))
        if fam.get("generate_surface_root"):
            write_json(f"assets/{MOD}/models/block/{name}_root.json", {"loader": "dynamictrees:surface_root", "textures": {"bark": bark}})
            write_json(f"assets/{MOD}/blockstates/{name}_root.json", {"variants": {"": {"model": f"{MOD}:block/{name}_root"}}})
            write_json(f"data/{MOD}/loot_table/blocks/{name}_root.json", {"type": "minecraft:block", "pools": []})
            lang[f"block.{MOD}.{name}_root"] = f"{title} Root"
        write_json(f"assets/{MOD}/models/block/{name}_branch.json", {"loader": "dynamictrees:branch", "textures": {"bark": bark, "rings": rings}})
        write_json(f"assets/{MOD}/models/block/stripped_{name}_branch.json", {"loader": "dynamictrees:branch", "textures": {"bark": sbark, "rings": srings}})
        dense = f"afc:block/wood/leaves/dense_leaves/{name}"
        write_json(f"assets/{MOD}/models/block/{name}_sapling.json", {"parent": "dynamictrees:block/smartmodel/sapling", "textures": {
            "particle": dense, "log": bark, "leaves": dense}})
        # Most AFC leaves have one blossom model; a few (hardy chestnut, mahoe) pick between weighted blossom
        # variants in their blockstate. Mirror whichever AFC does.
        leaf_variants = afc_leaf_variants(name)
        for suffix, blooming, _ in leaf_variants:
            write_json(f"assets/{MOD}/models/block/seasonal_leaves/{name}{suffix}.json", {
                "loader": f"{MOD}:seasonal_leaves",
                "conifer": conifer,
                "flower_offset": flower,
                **{k: {"parent": f"afc:block/wood/leaves/{k}/{name}"} for k in ("dense_leaves", "sparse_leaves", "bare")},
                "blooming": {"parent": blooming},
            })
        if len(leaf_variants) == 1:
            leaves_state = {"variants": {"": {"model": f"{MOD}:block/seasonal_leaves/{name}"}}}
        else:
            leaves_state = {"variants": {"": [{"model": f"{MOD}:block/seasonal_leaves/{name}{sfx}", "weight": w}
                                              for sfx, _, w in leaf_variants]}}
        write_json(f"assets/{MOD}/models/item/{name}_branch.json", {"parent": "dynamictrees:item/branch", "textures": {"bark": bark, "rings": rings}})
        write_json(f"assets/{MOD}/models/item/{name}_seed.json", {"parent": "dynamictrees:item/standard_seed", "textures": {"layer0": f"{MOD}:item/seed/{name}"}})
        for b in (f"{name}_branch", f"stripped_{name}_branch", f"{name}_sapling"):
            write_json(f"assets/{MOD}/blockstates/{b}.json", {"variants": {"": {"model": f"{MOD}:block/{b}"}}})
        if palm:
            write_palm_assets(name, log, conifer, flower)
        else:
            write_json(f"assets/{MOD}/blockstates/{name}_leaves.json", leaves_state)
        if has_ug:
            write_json(f"assets/{MOD}/blockstates/{name}_undergrowth_leaves.json", leaves_state)

        lang[f"block.{MOD}.{name}_branch"] = f"{title} Branch"
        lang[f"block.{MOD}.stripped_{name}_branch"] = f"Stripped {title} Branch"
        lang[f"block.{MOD}.{name}_sapling"] = f"{title} Sapling"
        lang[f"block.{MOD}.{name}_leaves"] = f"{title} Leaves"
        lang[f"species.{MOD}.{name}"] = title
        lang[f"species.{MOD}.{name}_dead"] = f"Dead {title}"
        lang[f"item.{MOD}.{name}_seed"] = f"{title} Seed"
        if has_ug:
            lang[f"block.{MOD}.{name}_undergrowth_leaves"] = f"{title} Undergrowth Leaves"
            lang[f"species.{MOD}.{name}_undergrowth"] = f"{title} Undergrowth"

    # ---- tags ----
    for folder in ("block", "blocks"):
        write_json(f"data/dynamictrees/tags/{folder}/branches.json", {"replace": False, "values": branches})
        write_json(f"data/dynamictrees/tags/{folder}/branches_that_burn.json", {"replace": False, "values": branches})
        write_json(f"data/dynamictrees/tags/{folder}/leaves.json", {"replace": False, "values": leaves_blocks})
        write_json(f"data/dynamictrees/tags/{folder}/saplings.json", {"replace": False, "values": saplings})
    write_json("data/dttfc/tags/worldgen/configured_feature/dynamic_forest_trees.json", {"replace": False, "values": forest})
    write_json("data/dttfc/tags/worldgen/configured_feature/dynamic_dead_forest_trees.json", {"replace": False, "values": dead_forest})

    # ---- TFC's own trees: AFC's climates (AFC narrows them to make room for its trees) ----
    overridden = []
    for value in tag:
        ns, path = value.split(":")
        if ns != "tfc":
            continue
        wood = path.removeprefix("tree/").removesuffix("_entry")
        afc_entry = os.path.join(AFC, "data/tfc/worldgen/configured_feature", path + ".json")
        dt_feature = os.path.join(DTTFC, "data/dttfc/worldgen/configured_feature", wood + ".json")
        if not (os.path.exists(afc_entry) and os.path.exists(dt_feature)):
            continue
        feature = strip_comment(read_json(dt_feature))
        feature["config"]["entry"]["climate"] = read_json(afc_entry)["config"]["climate"]
        write_json(f"data/dttfc/worldgen/configured_feature/{wood}.json", feature)
        overridden.append(wood)

    fixed = fix_dttfc_leaves_loot()
    climates = fix_dttfc_old_climates(overridden)

    write_json(f"assets/{MOD}/lang/en_us.json", dict(sorted(lang.items())))
    # Thick trunks (radius over 8) use a 48x48 "<rings>_thick" texture; tools/ThickRings.java makes the missing ones.
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "thick.txt"), "w", encoding="utf-8", newline="\n") as f:
        for t_ in sorted(thick):
            f.write(t_ + "\n")
    print(f"{fixed} DT TFC leaves loot tables fixed")
    print(f"{len(climates)} DT TFC climates moved from rainfall to groundwater: {', '.join(climates)}")
    print(f"{len(trees)} AFC trees, {len(overridden)} TFC climates: {', '.join(overridden)}")
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "trees.txt"), "w", encoding="utf-8", newline="\n") as f:
        for t in trees:
            f.write(f"{t['name']} {TEMPLATE[t['name']]} {log_id(t['entry'], t['name'])} (entry: {log_id(t['entry'])})\n")


def fix_dttfc_leaves_loot():
    """Dynamic Trees TFC 3.0.1's leaves loot tables still use 1.20's match_tool predicate ("tag": "forge:shears" and
    "enchantments": [...]). 1.21 ignores those fields, so the condition passes for any tool and bare hands get the
    leaves block. Override each table with only those predicates rewritten in the 1.21 form; everything else is
    copied unchanged. Tables already in the 1.21 form are left alone (not written), so a fixed DT TFC wins again."""
    folder = os.path.join(DTTFC, "data/dttfc/loot_table/blocks")
    count = 0
    for fn in sorted(os.listdir(folder)):
        if not fn.endswith("_leaves.json"):
            continue
        table = strip_comment(read_json(os.path.join(folder, fn)))
        changed = [False]

        def walk(node):
            if isinstance(node, dict):
                if node.get("condition") == "minecraft:match_tool" and isinstance(node.get("predicate"), dict):
                    new = modern_tool_predicate(node["predicate"])
                    if new != node["predicate"]:
                        node["predicate"] = new
                        changed[0] = True
                for v in node.values():
                    walk(v)
            elif isinstance(node, list):
                for v in node:
                    walk(v)

        walk(table)
        if changed[0]:
            write_json(f"data/dttfc/loot_table/blocks/{fn}", table)
            count += 1
    return count


def fix_dttfc_old_climates(skip):
    """Dynamic Trees TFC 3.0.1's cactus entries still give their climate as min/max_rainfall, which TFC 4 no longer reads.
    Their groundwater range then defaults to minus to plus infinity, and TFC's closest-climate maths (which adds up the
    signed distance from each range's half-width) puts such an entry first everywhere from 0 to 22 C. The cactus then
    fails on grass, so whole forests in that band get no trees. Override each such entry with the same numbers as
    groundwater, which is TFC 4's measure of how wet a place is. Entries already in the new form are left alone."""
    folder = os.path.join(DTTFC, "data/dttfc/worldgen/configured_feature")
    fixed = []
    for fn in sorted(os.listdir(folder)):
        name = fn.removesuffix(".json")
        if not fn.endswith(".json") or name in skip:
            continue
        feature = strip_comment(read_json(os.path.join(folder, fn)))
        climate = feature.get("config", {}).get("entry", {}).get("climate")
        if not climate or not any(k in climate for k in ("min_rainfall", "max_rainfall")):
            continue
        for old, new in (("min_rainfall", "min_groundwater"), ("max_rainfall", "max_groundwater")):
            if old in climate:
                climate.setdefault(new, climate.pop(old))
        write_json(f"data/dttfc/worldgen/configured_feature/{fn}", feature)
        fixed.append(name)
    return fixed


def modern_tool_predicate(pred):
    """1.20 item predicate fields -> 1.21: "tag" -> "items": "#tag" (forge:shears -> c:tools/shear, NeoForge 1.21's common shears tag),
    "enchantments" -> "predicates": {"minecraft:enchantments": [...]}."""
    out = {k: v for k, v in pred.items() if k not in ("tag", "enchantments")}
    if "tag" in pred:
        tag = {"forge:shears": "c:tools/shear"}.get(pred["tag"], pred["tag"].replace("forge:", "c:"))
        out["items"] = "#" + tag
    if "enchantments" in pred:
        out.setdefault("predicates", {})["minecraft:enchantments"] = [
            {"enchantments": e["enchantment"], **({"levels": e["levels"]} if "levels" in e else {})}
            for e in pred["enchantments"]]
    return out


def jo_height(code):
    """Height of the branches a JoCode places (decoded the way Dynamic Trees' JoCode does)."""
    b64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    ins = []
    for ch in code:
        v = b64.index(ch)
        ins += [v & 7, (v >> 3) & 7]
    top, stack, y, i = 0, [], 0, 0
    while i < len(ins):
        c = ins[i]
        if c == 6:
            stack.append(y)
        elif c == 7:
            if not stack:
                break
            y = stack.pop()
        else:
            y += 1 if c == 1 else -1 if c == 0 else 0
            top = max(top, y)
        i += 1
    return top


def giant_jo_codes(own_path, template_path, minimum=4):
    """A giant's own grown JoCodes ("extent:code", extent = how far its branches reach sideways) filed under every
    world-gen radius 2..8 they fit in. A radius with fewer than `minimum` of them is topped up with the template's
    codes for that radius, so narrow gaps still get (smaller) trees."""
    own = []
    with open(own_path, encoding="utf-8") as f:
        for line in f:
            if ":" in line:
                ext, code = line.strip().split(":", 1)
                if jo_height(code) >= 8:  # skip trees that died young in the grower
                    own.append((int(ext), code))
    template = {}
    with open(template_path, encoding="utf-8") as f:
        for line in f:
            if ":" in line:
                r, code = line.strip().split(":", 1)
                template.setdefault(int(r.lstrip("*")), []).append(code)
    lines = []
    for r in range(2, 9):
        fit = [code for ext, code in own if ext <= r]
        if len(fit) < minimum:
            fit += template.get(r, [])[: minimum - len(fit)]
        lines += [f"{r}:{code}" for code in fit]
    return "\n".join(lines) + "\n"


def afc_leaf_variants(name):
    """(model suffix, blossom model, weight) for each leaves look AFC gives this tree."""
    state = read_json(os.path.join(AFC, f"assets/afc/blockstates/wood/leaves/{name}.json"))
    if "multipart" not in state:
        return [("", f"afc:block/wood/leaves/blooming/{name}", 1)]
    out = []
    for part in state["multipart"]:
        applies = part["apply"] if isinstance(part["apply"], list) else [part["apply"]]
        for a in applies:
            model = a["model"]
            if "_dynamic_" not in model:
                continue
            path = model.split(":")[1]
            m = read_json(os.path.join(AFC, "assets/afc/models", path + ".json"))
            out.append(("_" + path.rsplit("_", 1)[1], m["blooming"]["parent"], a.get("weight", 1)))
    return out


def write_branch_loot(name, log):
    write_json(f"data/{MOD}/loot_table/trees/branches/{name}.json", {"type": "dynamictrees:branches", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": log, "functions": [{"function": "dynamictrees:multiply_logs_count"}]}]},
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:stick", "functions": [{"function": "dynamictrees:multiply_sticks_count"}]}]},
    ]})


TREE_LEAVES_LOOT = {"type": "dynamictrees:leaves", "pools": [
    {"rolls": 1, "entries": [{"type": "dynamictrees:seed_item", "conditions": [{"condition": "dynamictrees:seasonal_seed_drop_chance"}]}]},
    {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:stick",
                              "conditions": [{"condition": "minecraft:random_chance", "chance": 0.05}],
                              "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]}]},
]}


def leaves_block_loot(primitive):
    return {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "name": primitive, "conditions": [{"condition": "minecraft:any_of", "terms": [
            {"condition": "minecraft:match_tool", "predicate": {"items": "#c:tools/shear"}},
            {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
                {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}},
        ]}]},
        {"type": "dynamictrees:seed_item", "conditions": [{"condition": "dynamictrees:seasonal_seed_drop_chance"}]},
        {"type": "minecraft:item", "name": "minecraft:stick", "conditions": [{"condition": "dynamictrees:seasonal_seed_drop_chance"}]},
    ]}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]}


def write_palm_assets(name, log, conifer, flower):
    """Palm crowns, laid out like Dynamic Trees TFC's palm, with AFC's leaves and a frond texture for this palm."""
    bark = tex(log, "log")
    frond_models = {
        "frond": {"loader": "dynamictrees:large_palm_fronds", "textures": {"frond": f"{MOD}:block/{name}_frond"}},
    }
    write_json(f"assets/{MOD}/models/block/{name}_frond.json", frond_models["frond"])
    # Dynamic Trees TFC's frond texture (MIT) is grey and tinted by the leaves colour, so it suits any palm.
    copy_file(os.path.join(DTTFC, "assets/dttfc/textures/block/palm_frond.png"), f"assets/{MOD}/textures/block/{name}_frond.png")
    core_top = read_json(os.path.join(DTTFC, "assets/dttfc/models/block/palm_core_top.json"))
    core_top["textures"] = {"particle": bark, "frond": f"{MOD}:block/{name}_frond"}
    write_json(f"assets/{MOD}/models/block/{name}_core_top.json", core_top)
    core_bottom = read_json(os.path.join(DTTFC, "assets/dttfc/models/block/palm_core_bottom.json"))
    core_bottom["textures"] = {"particle": bark, "texture": bark}
    write_json(f"assets/{MOD}/models/block/{name}_core_bottom.json", core_bottom)
    write_json(f"assets/{MOD}/blockstates/{name}_leaves.json", {"multipart": [
        {"when": {"distance": "1|2"}, "apply": {"model": f"{MOD}:block/{name}_frond"}},
        {"when": {"distance": "3"}, "apply": {"model": f"{MOD}:block/{name}_core_top"}},
        {"when": {"distance": "4"}, "apply": {"model": f"{MOD}:block/{name}_core_bottom"}},
        {"when": {"OR": [{"direction": "0", "distance": "1|2"}, {"distance": "5|6|7"}]},
         "apply": {"model": f"{MOD}:block/seasonal_leaves/{name}"}},
    ]})


if __name__ == "__main__":
    main()
