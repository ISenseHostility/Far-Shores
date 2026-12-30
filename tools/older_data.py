#!/usr/bin/env python3
"""Writes the data and models of the older versions from those of 26.x, which are the ones to edit.

Usage: python3 tools/older_data.py            (from anywhere; writes 1.21.1/common and 1.20.1/common, where they exist)
"""
import json
import pathlib
import shutil

ROOT = pathlib.Path(__file__).resolve().parent.parent
FROM = ROOT / "26.x/common/src/main/resources"
SHARED = ROOT / "shared/src/main/resources"
MOD = "farshores"


def full(name):
    return name if ":" in name else "minecraft:" + name


# ---- Loot


def condition(c):
    c = dict(c)
    kind = c.pop("type")
    if kind == "minecraft:match_block":
        return {"condition": "minecraft:block_state_property", "block": c["blocks"], "properties": c["state"]}
    return {"condition": kind, **c}


def text(value, old):
    """Where newer versions write text plainly, older ones want it as a string of its own."""
    return json.dumps(value, separators=(",", ":"))


def modifier(m, old):
    m = dict(m)
    kind = m.pop("type")
    out = {"function": kind}
    if "condition" in m:
        out["conditions"] = [condition(m.pop("condition"))]
    if kind == "minecraft:set_components":
        parts = m["components"]
        name = text(parts["minecraft:custom_name"], old)
        book = parts["minecraft:written_book_content"]
        pages = [text(page, old) for page in book["pages"]]
        if old:
            out["function"] = "minecraft:set_nbt"
            tag = {"title": book["title"], "author": book["author"], "generation": book["generation"], "pages": pages, "display": {"Name": name}}
            out["tag"] = json.dumps(tag, ensure_ascii=False)
        else:
            out["components"] = {"minecraft:custom_name": name, "minecraft:written_book_content": {**book, "pages": pages}}
        return out
    out.update(m)
    return out


def many(value):
    return value if isinstance(value, list) else [value]


def loot(node, old):
    if isinstance(node, list):
        return [loot(n, old) for n in node]
    if not isinstance(node, dict):
        return node
    out = {}
    for key, value in node.items():
        if key == "modifier":
            out["functions"] = [modifier(m, old) for m in many(value)]
        elif key == "condition":
            out["conditions"] = [condition(c) for c in many(value)]
        else:
            out[key] = loot(value, old)
    return out


# ---- The rest of the data


def ingredient(i):
    return {"tag": i[1:]} if i.startswith("#") else {"item": i}


def recipe(r, old):
    r = dict(r)
    if "key" in r:
        r["key"] = {k: ingredient(v) for k, v in r["key"].items()}
    if "ingredients" in r:
        r["ingredients"] = [ingredient(i) for i in r["ingredients"]]
    if old:
        result = dict(r["result"])
        r["result"] = {"item": result.pop("id"), **result}
        r["category"] = {"equipment": "equipment", "building": "building"}[r["category"]]
    return r


def advancement(a, old):
    a = json.loads(json.dumps(a))
    for criterion in a["criteria"].values():
        if "loot_tables" in criterion.get("conditions", {}):
            criterion["conditions"]["loot_table"] = criterion["conditions"].pop("loot_tables")
    show = a["display"]
    if old:
        show["icon"] = {"item": show["icon"]["id"]}
    if "background" in show:
        space, path = show["background"].split(":")
        show["background"] = f"{space}:textures/{path}.png"
    return a


def structure(s):
    s = json.loads(json.dumps(s))
    for category in s["spawn_overrides"].values():
        for spawn in category["spawns"]:
            count = spawn.pop("count")
            spawn["minCount"] = spawn["maxCount"] = count
    return s


PLURAL = {"advancement": "advancements", "loot_table": "loot_tables", "recipe": "recipes"}
PLURAL_TAGS = {"block": "blocks", "item": "items", "entity_type": "entity_types"}
# Tags the old version has no use for.
UNKNOWN = {("minecraft", "entity_type", "can_breathe_under_water.json"), ("minecraft", "item", "head_armor.json")}


def data(path, old):
    """Where a file goes, and what it says there; None if it has no place."""
    space, kind, *rest = path.relative_to(FROM / "data").parts
    content = json.loads(path.read_text())
    if kind == "loot_table":
        content = loot(content, old)
    elif kind == "recipe":
        content = recipe(content, old)
    elif kind == "advancement":
        content = advancement(content, old)
    elif kind == "worldgen" and rest[0] == "structure":
        content = structure(content)
    elif kind == "tags" and old and (space, rest[0], rest[-1]) in UNKNOWN:
        return None
    if old:
        kind = PLURAL.get(kind, kind)
        if kind == "tags":
            rest[0] = PLURAL_TAGS.get(rest[0], rest[0])
    return pathlib.Path("data", space, kind, *rest), content


# ---- What items look like


def item_models(out):
    """Older versions look for models/item/<name>, and pick between several looks inside it."""
    for path in sorted((FROM / f"assets/{MOD}/items").glob("*.json")):
        name = path.stem
        model = json.loads(path.read_text())["model"]
        to = out / f"assets/{MOD}/models/item/{name}.json"
        if name == "heart_compass":
            looks = model["on_true"]["entries"]
            scale = model["on_true"]["scale"]
            still = json.loads((FROM / f"assets/{MOD}/models/item/heart_compass_still.json").read_text())
            still["overrides"] = [
                {"predicate": {f"{MOD}:bound": 1, "angle": look["threshold"] / scale}, "model": look["model"]["model"]} for look in looks
            ]
            write(to, still)
        elif model["type"] == "minecraft:range_dispatch":
            plain = json.loads((FROM / "assets" / MOD / "models" / (model["fallback"]["model"].split(":")[1] + ".json")).read_text())
            plain["overrides"] = [{"predicate": {"custom_model_data": look["threshold"]}, "model": look["model"]["model"]} for look in model["entries"]]
            write(to, plain)
        elif model["model"] != f"{MOD}:item/{name}":
            write(to, {"parent": model["model"]})


def write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=2, ensure_ascii=False) + "\n")


def line(version, old):
    out = ROOT / version / "common/src/main/resources"
    if not out.exists():
        return
    for folder in ("assets", "data"):
        shutil.rmtree(out / folder, ignore_errors=True)
    for path in sorted((FROM / "data").rglob("*.json")):
        placed = data(path, old)
        if placed:
            write(out / placed[0], placed[1])
    for folder in ("blockstates", "models"):
        shutil.copytree(FROM / "assets" / MOD / folder, out / "assets" / MOD / folder)
    # The glow inside the open flower needs a newer game.
    bell = out / f"assets/{MOD}/models/block/moonbell_open.json"
    look = json.loads(bell.read_text())
    write(bell, {"parent": "minecraft:block/cross", "textures": {"cross": look["textures"]["cross"]}})
    item_models(out)
    # What is worn on the head is looked for under another name.
    # The oldest version only looks among the game's own.
    armor = out / ("assets/minecraft/textures/models/armor/farshores_divers_layer_1.png" if old else f"assets/{MOD}/textures/models/armor/divers_layer_1.png")
    armor.parent.mkdir(parents=True)
    shutil.copy(SHARED / f"assets/{MOD}/textures/entity/equipment/humanoid/divers.png", armor)
    print(version, "written")


line("1.21.1", False)
line("1.20.1", True)
