#!/usr/bin/env python3
"""Генератор шаблонов руин четырёх сект (.nbt для Minecraft 1.16.5).

Запуск:  python3 tools/build_ruins.py            - пересобрать шаблоны
         python3 tools/build_ruins.py --preview DIR - ещё и картинки (нужен Pillow)

Координаты: (0,0,0) - центр владения, y=0 - первый блок над полом, +z - юг (вход).
"""
import gzip, io, math, random, struct, sys, pathlib

R = 50                      # половина ширины площадки (101x101)
BOTTOM = -4
MOD = "pathofimmortality:"
OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data/pathofimmortality/structures"
NAMES = ["azure_sword", "jade_lotus", "heaven_thunder", "void_keepers"]


def bid(name):
    return name if ":" in name else "minecraft:" + name


class Build:
    def __init__(self, seed):
        self.b = {}
        self.nbt = {}
        self.r = random.Random(seed)
        self.floating = set()

    def set(self, x, y, z, name, **props):
        if abs(x) > R or abs(z) > R:
            return
        self.b[(x, y, z)] = (bid(name), tuple(sorted((k, str(v)) for k, v in props.items())))

    def get(self, x, y, z):
        v = self.b.get((x, y, z))
        return v[0] if v else None

    def air(self, x, y, z):
        if y < 0:
            self.set(x, y, z, "air")
        else:
            self.b.pop((x, y, z), None)

    def box(self, x1, y1, z1, x2, y2, z2, name, **p):
        for x in range(x1, x2 + 1):
            for y in range(y1, y2 + 1):
                for z in range(z1, z2 + 1):
                    self.set(x, y, z, name, **p)

    def mix(self, choices):
        return self.r.choices([c for c, _ in choices], [w for _, w in choices])[0]

    def disc(self, cx, cz, y, radius, choices, inner=-1.0):
        for x in range(cx - int(radius) - 1, cx + int(radius) + 2):
            for z in range(cz - int(radius) - 1, cz + int(radius) + 2):
                d = math.hypot(x - cx, z - cz)
                if inner < d <= radius + 0.3:
                    self.set(x, y, z, self.mix(choices))

    def chest(self, x, y, z, facing, items):
        self.set(x, y, z, "chest", facing=facing, type="single", waterlogged="false")
        self.nbt[(x, y, z)] = ("minecraft:chest", items)


# ---------- общие элементы ----------

def platform(s, floor, edge, under, radius=R, cut=10):
    """Восьмиугольная терраса. Воздух над ней расчищает деревья и склоны."""
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            corner = (radius - abs(x)) + (radius - abs(z))
            if abs(x) > radius or abs(z) > radius or corner < cut:
                continue
            border = abs(x) == radius or abs(z) == radius or corner <= cut + 1
            s.set(x, -1, z, s.mix(edge if border else floor))
            for y in range(BOTTOM, -1):
                s.set(x, y, z, s.mix(under))


def lamp(s, x, z, post, light="lantern", h=2):
    for y in range(h):
        s.set(x, y, z, post)
    s.set(x, h, z, light, hanging="false", waterlogged="false")


def pillar(s, x, z, h, shaft, cap, broken=False, **p):
    top = s.r.randint(2, max(2, h - 2)) if broken else h
    for y in range(top):
        s.set(x, y, z, shaft, **p)
    if not broken:
        s.set(x, top, z, cap)


def roof(s, cx, y, cz, hx, hz, stairs, slab, ridge, hole=0.0, side=None):
    """Изогнутая китайская крыша: широкий свес из плит, загнутые углы, конёк."""
    def keep():
        return s.r.random() >= hole
    for x in range(-hx - 2, hx + 3):
        for z in range(-hz - 2, hz + 3):
            if (abs(x) == hx + 2 or abs(z) == hz + 2) and keep():
                s.set(cx + x, y, cz + z, slab, type="bottom", waterlogged="false")
    for sx in (-1, 1):
        for sz in (-1, 1):
            s.set(cx + sx * (hx + 2), y, cz + sz * (hz + 2), slab, type="top", waterlogged="false")
            s.set(cx + sx * (hx + 3), y + 1, cz + sz * (hz + 3), slab, type="bottom", waterlogged="false")
    layer, a, b = 0, hx + 1, hz + 1
    while a >= 0 and b >= 0:
        yy = y + layer
        if a == 0 or b == 0:
            for x in range(-a, a + 1):
                for z in range(-b, b + 1):
                    if keep():
                        s.set(cx + x, yy, cz + z, ridge)
            break
        for x in range(-a, a + 1):
            for sz, face in ((-1, "south"), (1, "north")):
                if keep():
                    s.set(cx + x, yy, cz + sz * b, stairs, facing=face, half="bottom", shape="straight", waterlogged="false")
        for z in range(-b + 1, b):
            for sx, face in ((-1, "east"), (1, "west")):
                if keep():
                    s.set(cx + sx * a, yy, cz + z, stairs, facing=face, half="bottom", shape="straight", waterlogged="false")
        layer, a, b = layer + 1, a - 1, b - 1


def hall(s, cx, cz, hx, hz, h, post, wall, roofset, base=0, door="south", ruin=0.0, floor=None):
    """Зал с колоннами, оконными проёмами и крышей. ruin - доля разрушения."""
    stairs, slab, ridge = roofset
    for x in range(-hx, hx + 1):
        for z in range(-hz, hz + 1):
            if floor:
                s.set(cx + x, base - 1, cz + z, floor)
            edge = abs(x) == hx or abs(z) == hz
            if not edge:
                continue
            is_post = (abs(x) == hx and abs(z) == hz) or (abs(z) == hz and x % 4 == 0 and x) or (abs(x) == hx and z % 4 == 0)
            front = {"south": z == hz, "north": z == -hz, "east": x == hx, "west": x == -hx}[door]
            along = x if door in ("south", "north") else z
            for y in range(h):
                if front and abs(along) <= 1 and y < 3:
                    continue
                if is_post:
                    s.set(cx + x, base + y, cz + z, post)
                elif y in (1, 2) and (x + z) % 4 == 2:
                    s.set(cx + x, base + y, cz + z, "iron_bars", east="false", west="false", north="false", south="false", waterlogged="false")
                elif not (y >= 2 and s.r.random() < ruin):
                    s.set(cx + x, base + y, cz + z, s.mix(wall))
            s.set(cx + x, base + h, cz + z, post)
    roof(s, cx, base + h + 1, cz, hx, hz, stairs, slab, ridge, hole=ruin * 0.35)
    for x in (-hx + 2, hx - 2):
        for z in (-hz + 2, hz - 2):
            s.set(cx + x, base + h, cz + z, "lantern", hanging="true", waterlogged="false")
            s.set(cx + x, base + h + 1, cz + z, post)


def gate(s, z, post, beam, roofset, h=7, w=5):
    """Пайфан - парадные врата."""
    stairs, slab, ridge = roofset
    for x in (-w, -3, 3, w):
        for y in range(h if abs(x) == 3 else h - 2):
            s.set(x, y, z, post)
        s.set(x, 0, z + 1, beam)
        s.set(x, 0, z - 1, beam)
    for x in range(-w, w + 1):
        s.set(x, h - 2, z, beam)
    for x in range(-3, 4):
        s.set(x, h - 1, z, "chiseled_stone_bricks" if abs(x) < 2 else beam)
    roof(s, 0, h, z, 3, 0, stairs, slab, ridge)
    for sx in (-1, 1):
        for x in range(4, w + 2):
            s.set(sx * x, h - 1, z, slab, type="bottom", waterlogged="false")
        s.set(sx * 2, h - 2, z, "lantern", hanging="true", waterlogged="false")


def entrance_well(s, post, cap, rail):
    """Открытый спуск в архив: шахту прорезает AncientDungeonBuilder в x=-11..-5."""
    for x in range(-10, -5):
        for z in range(-2, 3):
            edge = x in (-10, -6) or abs(z) == 2
            s.set(x, -1, z, "chiseled_stone_bricks" if edge else "air")
            for y in range(0, 6):
                s.air(x, y, z)
    for x in (-10, -6):
        for z in (-2, 2):
            pillar(s, x, z, 4, post, cap)
            s.set(x, 4, z, "lantern", hanging="false", waterlogged="false")
    for x in range(-9, -6):
        s.set(x, 0, -2, rail, east="true", west="true", north="false", south="false", waterlogged="false")
        s.set(x, 0, 2, rail, east="true", west="true", north="false", south="false", waterlogged="false")


def treasures(s, x):
    s.set(x, -1, 0, "chiseled_stone_bricks")
    s.chest(x, 0, 0, "north", [("enchanted_book", 1), ("prismarine_crystals", 5), ("gold_ingot", 6)])
    s.air(x, 1, 0)


def rubble(s, n, blocks, keep_clear=4):
    for _ in range(n):
        x, z = s.r.randint(-R + 3, R - 3), s.r.randint(-R + 3, R - 3)
        if abs(x) <= keep_clear or (-11 <= x <= -5 and abs(z) <= 3):
            continue
        if s.get(x, 0, z) is None and s.get(x, -1, z) not in (None, "minecraft:air", "minecraft:water"):
            s.set(x, 0, z, s.mix(blocks))


# ---------- крепостной пояс и разрушение ----------

def watchtower(s, cx, cz, post, wall, roofset, h, collapsed):
    height = h // 2 if collapsed else h
    for x in range(-3, 4):
        for z in range(-3, 4):
            s.set(cx + x, -1, cz + z, s.mix(wall))
            if abs(x) == 3 or abs(z) == 3:
                top = height - (s.r.randint(0, 4) if collapsed else 0)
                for y in range(top):
                    if abs(x) == 3 and abs(z) == 3:
                        s.set(cx + x, y, cz + z, post)
                    elif not (y % 5 == 2 and (x == 0 or z == 0)) and not (y < 3 and (x == 0 or z == 0)):
                        s.set(cx + x, y, cz + z, s.mix(wall))
    if not collapsed:
        roof(s, cx, h, cz, 3, 3, *roofset, hole=0.2)


def outer_wall(s, post, wall, roofset, cap):
    """Стена вокруг всего владения: высокие участки чередуются с проломами."""
    e = R - 3
    breach = [(s.r.randint(-e, e), s.r.randrange(4), s.r.randint(3, 7)) for _ in range(9)]
    for side in range(4):
        for t in range(-e + 4, e - 3):
            if side == 2 and abs(t) <= 9:           # южные ворота
                continue
            h = 7
            for at, bs, w in breach:
                if bs == side and abs(t - at) < w:
                    h = max(0, abs(t - at) - 1 + s.r.randint(-1, 1))
            for depth in (0, 1):
                x, z = [(t, -e + depth), (e - depth, t), (t, e - depth), (-e + depth, t)][side]
                for y in range(h):
                    s.set(x, y, z, post if t % 8 == 0 else s.mix(wall))
                if h == 7 and (depth == 0) and t % 2 == 0:
                    s.set(x, 7, z, cap)
            if h < 4:                                # осыпь у пролома
                for _ in range(3):
                    d = s.r.randint(2, 5)
                    x, z = [(t, -e + d), (e - d, t), (t, e - d), (-e + d, t)][side]
                    s.set(x, 0, z, s.mix(wall))
    for i, (x, z) in enumerate(((-e + 2, -e + 2), (e - 2, -e + 2), (e - 2, e - 2), (-e + 2, e - 2))):
        watchtower(s, x, z, post, wall, roofset, 15, collapsed=i in (1, 2))


def fallen_pillar(s, x, z, dx, dz, length, block):
    """Рухнувшая колонна, расколотая на куски."""
    axis = "x" if dx else "z"
    for i in range(length):
        if i % 5 == 3:
            continue
        px, pz = x + dx * i, z + dz * i
        if abs(px) > 4 or abs(pz) > 4:
            s.set(px, 0, pz, block, **({"axis": axis} if block.endswith(("log", "stem", "pillar", "basalt")) else {}))


def protected(x, y, z):
    """Алтарь, колодец в подземелье и сундуки не разрушаются и не зарастают."""
    return ((abs(x) <= 4 and abs(z) <= 4) or (-11 <= x <= -5 and abs(z) <= 3)
            or (abs(abs(x) - 16) <= 1 and abs(z) <= 1))


def collapse(s, count, min_y=4):
    """Выгрызает куски из верхних частей построек и ссыпает обломки вниз."""
    high = [p for p, v in s.b.items() if p[1] >= min_y and p not in s.floating]
    for _ in range(count):
        cx, cy, cz = s.r.choice(high)
        rad = s.r.uniform(2.0, 4.2)
        for p in list(s.b):
            x, y, z = p
            if y < 1 or p in s.floating or protected(x, y, z):
                continue
            if (x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2 <= rad * rad * s.r.uniform(0.6, 1.2):
                state = s.b.pop(p)
                if s.r.random() < 0.16:
                    nx, nz = x + s.r.randint(-2, 2), z + s.r.randint(-2, 2)
                    ny = 0
                    while (nx, ny, nz) in s.b and ny < 3:
                        ny += 1
                    if not protected(nx, ny, nz) and (nx, ny, nz) not in s.b and s.get(nx, ny - 1, nz) not in (None, "minecraft:water", "minecraft:air"):
                        name = state[0]
                        if not any(k in name for k in ("lantern", "iron", "chain", "rod", "glass", "leaves", "grass")):
                            s.b[(nx, ny, nz)] = state


def devastate(s, hits):
    """Страшные удары древней войны: у построек снесены целые углы и крылья.
    Пролом идёт сверху вниз неровной чашей, внизу остаётся холм обломков."""
    for cx, cz, rad, floor in hits:
        fallen = []
        for p in list(s.b):
            x, y, z = p
            if y < 1 or p in s.floating or protected(x, y, z):
                continue
            d = math.hypot(x - cx, z - cz)
            cut = floor + (d / rad) ** 2 * 9 + s.r.uniform(-1.5, 1.5)
            if d <= rad and y > cut:
                fallen.append(s.b.pop(p))
        debris = [v for v in fallen if not any(k in v[0] for k in ("lantern", "iron", "chain", "rod", "glass", "leaves", "vine", "grass"))]
        s.r.shuffle(debris)
        for state in debris[: len(debris) // 4]:
            x = int(round(s.r.gauss(cx, rad / 2.5)))
            z = int(round(s.r.gauss(cz, rad / 2.5)))
            y = 0
            while (x, y, z) in s.b and y < 5:
                y += 1
            if abs(x) <= R and abs(z) <= R and y < 5 and not protected(x, y, z) and s.get(x, y - 1, z) not in (None, "minecraft:water", "minecraft:air"):
                s.b[(x, y, z)] = state


def settle(s):
    """Убирает всё, что после обвалов повисло в воздухе."""
    seen = {p for p in s.b if p[1] <= -1 or p in s.floating}
    stack = list(seen)
    steps = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if a or b or c]
    while stack:
        x, y, z = stack.pop()
        for a, b, c in steps:
            q = (x + a, y + b, z + c)
            if q in s.b and q not in seen:
                seen.add(q)
                stack.append(q)
    for p in list(s.b):
        if p not in seen:
            del s.b[p]


def overgrow(s, wild):
    """Эпоха запустения: трещины в плитах, земля, трава, лианы, паутина."""
    cracks = {"minecraft:stone_bricks": ["cracked_stone_bricks", "mossy_stone_bricks"],
              "minecraft:polished_blackstone_bricks": ["cracked_polished_blackstone_bricks", "blackstone"],
              "minecraft:smooth_quartz": ["diorite", "quartz_bricks"],
              "minecraft:polished_andesite": ["andesite", "cobblestone"]}
    for p, (name, props) in list(s.b.items()):
        if name in cracks and s.r.random() < 0.28:
            s.set(*p, s.r.choice(cracks[name]))
    for _ in range(wild["patches"]):
        cx, cz = s.r.randint(-R + 6, R - 6), s.r.randint(-R + 6, R - 6)
        rad = s.r.uniform(1.2, 3.5)
        for x in range(cx - 4, cx + 5):
            for z in range(cz - 4, cz + 5):
                if protected(x, 0, z) or math.hypot(x - cx, z - cz) > rad or s.r.random() < 0.25:
                    continue
                if s.get(x, -1, z) not in (None, "minecraft:air", "minecraft:water") and s.get(x, 0, z) is None:
                    s.set(x, -1, z, s.mix(wild["soil"]))
                    if s.r.random() < 0.45:
                        s.set(x, 0, z, s.mix(wild["plants"]))
    solid = ("bricks", "quartz", "diorite", "stone", "andesite", "planks", "blackstone", "obsidian")
    faces = {"east": (-1, 0), "west": (1, 0), "south": (0, -1), "north": (0, 1)}
    for (x, y, z), (name, props) in list(s.b.items()):
        if y < 1 or not name.endswith(solid):
            continue
        face, (dx, dz) = s.r.choice(list(faces.items()))
        q = (x + dx, y, z + dz)
        if q in s.b or protected(*q) or abs(q[0]) > R or abs(q[2]) > R:
            continue
        roll = s.r.random()
        if roll < wild["vines"]:
            for k in range(s.r.randint(1, 4)):
                vq = (q[0], q[1] - k, q[2])
                if vq in s.b or s.get(x, y - k, z) is None:
                    break
                s.set(*vq, "vine", **{f: str(f == face).lower() for f in faces}, up="false")
        elif roll < wild["vines"] + 0.012:
            s.set(*q, "cobweb")


# ---------- секты ----------

def azure_sword():
    s = Build(11)
    stone = [("stone_bricks", 6), ("cracked_stone_bricks", 2), ("andesite", 1), ("mossy_stone_bricks", 1)]
    wall = [("smooth_quartz", 7), ("diorite", 2), ("cracked_stone_bricks", 1)]
    blue = ("dark_prismarine_stairs", "dark_prismarine_slab", "lapis_block")
    platform(s, [("polished_andesite", 6), ("andesite", 2), ("stone_bricks", 2)], [("chiseled_stone_bricks", 1), ("stone_bricks", 3)], stone)
    for z in range(-12, R + 1):                                   # церемониальная ось
        for x in range(-2, 3):
            s.set(x, -1, z, "blue_terracotta" if x == 0 else "smooth_stone")
    s.disc(0, 0, -1, 4, [("smooth_quartz", 1)])
    s.disc(0, 0, -1, 4.6, [("lapis_block", 1)], inner=3.7)
    gate(s, R - 3, "stripped_spruce_log", "dark_prismarine", blue, h=11, w=8)
    gate(s, 18, "stripped_spruce_log", "dark_prismarine", blue)
    outer_wall(s, "stripped_spruce_log", stone, blue, "stone_brick_wall")
    hall(s, 0, -23, 17, 7, 9, "stripped_spruce_log", wall, blue, ruin=0.2, floor="polished_andesite")
    hall(s, 0, -23, 9, 4, 6, "stripped_spruce_log", wall, blue, base=12, ruin=0.25)
    for x in (-25, 25):
        hall(s, x, -18, 5, 7, 6, "stripped_spruce_log", wall, blue, door="east" if x < 0 else "west", ruin=0.35)
        hall(s, x, 24, 6, 4, 4, "stripped_spruce_log", wall, blue, door="north", ruin=0.45)
    s.set(0, 0, -27, "lectern", facing="south", has_book="false", powered="false")
    for side, door in ((-24, "east"), (24, "west")):
        hall(s, side, 6, 5, 6, 5, "stripped_spruce_log", wall, blue, door=door, ruin=0.3)
    # Великий меч, вонзённый перед залом предков
    zz = -11
    s.disc(0, zz, 0, 2.2, [("stone_bricks", 2), ("cobblestone", 1)])
    for y in range(1, 24):
        for x in (-1, 0, 1):
            s.set(x, y, zz, "iron_block" if x == 0 else "smooth_quartz")
    s.set(0, 0, zz + 2, "stone_brick_stairs", facing="north", half="bottom", shape="straight", waterlogged="false")
    for x in range(-6, 7):
        s.set(x, 24, zz, "lapis_block" if abs(x) < 6 else "gold_block")
    for sx in (-6, 6):
        s.set(sx, 23, zz, "gold_block")
    for y in range(25, 31):
        s.set(0, y, zz, "stripped_dark_oak_log", axis="y")
    s.set(0, 31, zz, "gold_block")
    s.set(0, 32, zz, "sea_lantern")
    s.floating.update(p for p in s.b if p[2] == zz and abs(p[0]) <= 6 and p[1] >= 1)
    # Кладбище мечей и стелы
    for x in (9, 12, 15, 19):
        for z in (-10, -7, -3, 5, 10, 14):
            x2, z2 = x + s.r.randint(-1, 0), z + s.r.randint(-1, 1)
            h = s.r.randint(2, 4)
            s.set(x2, -1, z2, "coarse_dirt")
            for y in range(h):
                s.set(x2, y, z2, "iron_bars", east="false", west="false", north="false", south="false", waterlogged="false")
            s.set(x2, h, z2, "stone_brick_wall", up="true", east="low", west="low", north="none", south="none", waterlogged="false")
            s.set(x2, h + 1, z2, "stone_button", face="floor", facing="north", powered="false")
    for i, x in enumerate((-20, -13)):
        for j, z in enumerate((-12, -6)):
            pillar(s, x, z, 7, "polished_andesite", "lapis_block", broken=(i + j) % 2 == 1)
    for z in (6, 12, 24, 30):
        for x in (-5, 5):
            lamp(s, x, z, "stone_brick_wall")
    fallen_pillar(s, -20, 16, 1, 0, 13, "stripped_spruce_log")
    fallen_pillar(s, 21, 16, 0, -1, 11, "polished_andesite")
    collapse(s, 90)
    entrance_well(s, "stripped_spruce_log", "lapis_block", "spruce_fence")
    treasures(s, -16)
    rubble(s, 300, [("cobblestone", 3), ("mossy_cobblestone", 2), ("stone_brick_slab", 1)])
    return s


def jade_lotus():
    s = Build(22)
    jade, jslab = MOD + "celestial_jade_bricks", MOD + "jade_slab"
    green = ("warped_stairs", "warped_slab", jade)
    wall = [("smooth_quartz", 8), ("birch_planks", 1), ("diorite", 1)]
    platform(s, [("grass_block", 7), ("moss_block" if False else "mossy_cobblestone", 1), ("grass_block", 2)],
             [(jade, 2), ("prismarine_bricks", 2)], [("prismarine_bricks", 1), ("stone_bricks", 2), ("mossy_stone_bricks", 1)])
    # кольцевой пруд
    s.disc(0, 0, -1, 22, [("water", 1)])
    s.disc(0, 0, -2, 22, [("prismarine", 3), ("sea_lantern", 0.15)])
    s.disc(0, 0, -1, 23, [(jade, 3), ("prismarine_bricks", 1)], inner=22.3)
    s.disc(0, 0, -1, 9, [(jade, 4), ("smooth_quartz", 1)])
    for x in range(-2, 3):                                        # мосты
        for t in range(-23, 24):
            s.set(x, -1, t, "smooth_quartz" if abs(x) < 2 else jade)
            if abs(t) > 2:
                s.set(t, -1, x, "smooth_quartz" if abs(x) < 2 else jade)
    for t in range(10, 22):
        for side in (-2, 2):
            for sign in (-1, 1):
                if s.r.random() < 0.85:
                    s.set(side, 0, sign * t, "prismarine_wall", up="true", east="none", west="none", north="low", south="low", waterlogged="false")
                    s.set(sign * t, 0, side, "prismarine_wall", up="true", east="low", west="low", north="none", south="none", waterlogged="false")
    # лилии и гигантские лотосы
    for _ in range(140):
        x, z = s.r.randint(-21, 21), s.r.randint(-21, 21)
        if s.get(x, -1, z) == "minecraft:water":
            s.set(x, 0, z, "lily_pad")

    def lotus(cx, cz, y, petal, tip, core):
        for x in range(-1, 2):
            for z in range(-1, 2):
                s.set(cx + x, y, cz + z, petal)
        s.set(cx, y + 1, cz, core)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            s.set(cx + 2 * dx, y + 1, cz + 2 * dz, petal)
            s.set(cx + 3 * dx, y + 2, cz + 3 * dz, tip)
            s.set(cx + dx, y + 1, cz + dz, "white_stained_glass")
        for dx in (-1, 1):
            for dz in (-1, 1):
                s.set(cx + 2 * dx, y + 1, cz + 2 * dz, tip)

    for dx in (-12, 12):
        for dz in (-12, 12):
            lotus(dx, dz, 0, "pink_terracotta", "pink_stained_glass", "shroomlight")
    # северный дворец, боковые дворцы и павильоны
    hall(s, 0, -28, 15, 6, 8, "stripped_warped_stem", wall, green, ruin=0.2, floor=jade)
    hall(s, 0, -28, 8, 4, 6, "stripped_warped_stem", wall, green, base=11, ruin=0.25)
    for x, door in ((-28, "east"), (28, "west")):
        hall(s, x, -12, 5, 8, 6, "stripped_warped_stem", wall, green, door=door, ruin=0.35)
        hall(s, x, 14, 4, 5, 5, "stripped_warped_stem", wall, green, door=door, ruin=0.45)
    for x in (-17, 17):
        hall(s, x, 27, 4, 3, 4, "stripped_warped_stem", wall, green, door="north", ruin=0.3)
    gate(s, R - 3, "stripped_warped_stem", jade, green, h=11, w=8)
    outer_wall(s, "stripped_warped_stem", wall, green, jade)
    # сады духовных трав
    for _ in range(900):
        x, z = s.r.randint(-R + 2, R - 2), s.r.randint(-R + 2, R - 2)
        if s.get(x, -1, z) == "minecraft:grass_block" and s.get(x, 0, z) is None:
            s.set(x, 0, z, s.mix([("grass", 6), ("fern", 2), ("allium", 1), ("azure_bluet", 1), ("lily_of_the_valley", 1)]))
    for x, z in ((-21, 22), (22, 23), (23, -26), (-22, -24), (-28, 1), (29, 2), (-9, 29), (10, 30)):
        for y in range(4):
            s.set(x, y, z, "stripped_birch_log", axis="y")
        for dx in range(-3, 4):
            for dy in range(-1, 3):
                for dz in range(-3, 4):
                    if dx * dx + dz * dz + 2 * dy * dy <= 9 and s.get(x + dx, 4 + dy, z + dz) is None and s.r.random() < 0.85:
                        s.set(x + dx, 4 + dy, z + dz, "birch_leaves", distance=1, persistent="true")
    for x, z in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        lamp(s, x, z, "prismarine_wall", h=2)
    entrance_well(s, "stripped_warped_stem", jade, "warped_fence")
    treasures(s, -16)
    fallen_pillar(s, 6, 27, 1, 0, 9, "stripped_warped_stem")
    fallen_pillar(s, -26, 22, 0, 1, 9, "stripped_warped_stem")
    collapse(s, 80)
    rubble(s, 340, [("mossy_cobblestone", 2), (jslab, 1)], keep_clear=6)
    return s


def heaven_thunder():
    s = Build(33)
    dark = [("polished_blackstone_bricks", 7), ("cracked_polished_blackstone_bricks", 2), ("blackstone", 1)]
    gold = ("polished_blackstone_brick_stairs", "polished_blackstone_brick_slab", "gilded_blackstone")
    platform(s, [("polished_blackstone", 5), ("blackstone", 3), ("polished_blackstone_bricks", 2)],
             [("gilded_blackstone", 1), ("polished_blackstone_bricks", 3)], dark)
    for z in range(-14, R + 1):
        for x in range(-2, 3):
            s.set(x, -1, z, "purpur_block" if abs(x) == 2 else "polished_blackstone_bricks")
    s.disc(0, 0, -1, 7, [("gilded_blackstone", 1)], inner=6.2)
    s.disc(0, 0, -1, 4, [("gilded_blackstone", 1)], inner=3.2)
    for i in range(-12, 13):                                        # молнии на полу
        if abs(i) > 1:
            s.set(i, -1, (1 if i % 2 else 0), "yellow_terracotta")
    # центральная башня: три сужающихся яруса
    base = 0
    for half, h in ((11, 8), (8, 7), (5, 6), (2, 5)):
        hall(s, 0, -22, half, min(half, 8), h, "polished_basalt" if half > 2 else "purpur_pillar", dark, gold,
             base=base, ruin=0.08, floor="polished_blackstone_bricks")
        base += h + 3
    for y in range(base - 1, base + 3):
        s.set(0, y, -22, "end_rod", facing="up")
    s.set(0, base - 2, -22, "gold_block")
    # четыре громоотвода с цепями
    for x in (-20, 20):
        for z in (-4, 18):
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    s.set(x + dx, 0, z + dz, s.mix(dark))
            h = 22 if not (x > 0 and z > 0) else 9
            for y in range(1, h):
                s.set(x, y, z, "polished_basalt", axis="y")
            if h == 22:
                s.set(x, h, z, "gold_block")
                for y in range(h + 1, h + 4):
                    s.set(x, y, z, "end_rod", facing="up")
                toward = -1 if x > 0 else 1
                for i in range(1, 4):
                    s.set(x + toward * i, h - 1 - 0, z, "chain", axis="x", waterlogged="false")
                s.set(x + toward * 3, h - 2, z, "chain", axis="y", waterlogged="false")
                s.set(x + toward * 3, h - 3, z, "soul_lantern", hanging="true", waterlogged="false")
    s.floating.update(p for p in s.b if abs(abs(p[0]) - 20) <= 3 and p[2] in (-4, 18) and p[1] >= 1)
    gate(s, R - 3, "polished_basalt", "gilded_blackstone", gold, h=12, w=8)
    gate(s, 18, "polished_basalt", "gilded_blackstone", gold, h=8)
    outer_wall(s, "polished_basalt", dark, gold, "polished_blackstone_brick_wall")
    for x in (-25, 25):
        hall(s, x, 8, 5, 6, 6, "polished_basalt", dark, gold, door="east" if x < 0 else "west", ruin=0.4)
    for x, door in ((-24, "east"), (24, "west")):
        hall(s, x, -22, 6, 6, 7, "polished_basalt", dark, gold, door=door, ruin=0.3)
    # выжженные воронки от небесной кары
    for cx, cz in ((11, 6), (-14, 22), (19, -10), (-27, -6), (27, 27), (14, 27), (-12, -9)):
        s.disc(cx, cz, -1, 3.6, [("coal_block", 2), ("basalt", 2), ("magma_block", 0.5)])
        s.disc(cx, cz, 0, 4.2, [("blackstone_slab", 1), ("air", 2)], inner=3.0)
    for z in (6, 12, 24, 30):
        for x in (-5, 5):
            lamp(s, x, z, "polished_blackstone_wall", "soul_lantern")
    fallen_pillar(s, 8, 20, 1, 0, 17, "polished_basalt")
    fallen_pillar(s, -30, 16, 0, 1, 12, "polished_basalt")
    collapse(s, 100)
    entrance_well(s, "polished_basalt", "gilded_blackstone", "nether_brick_fence")
    treasures(s, -16)
    rubble(s, 130, [("blackstone", 3), ("blackstone_slab", 2), ("basalt", 1)])
    return s


def void_keepers():
    s = Build(44)
    dark = [("polished_blackstone_bricks", 4), ("obsidian", 2), ("blackstone", 2), ("crying_obsidian", 0.4)]
    platform(s, [("blackstone", 6), ("polished_blackstone", 3), ("obsidian", 1)],
             [("obsidian", 3), ("crying_obsidian", 1)], dark, cut=22)
    for radius in (33, 23, 13, 5):                                    # разомкнутые кольца
        s.disc(0, 0, -1, radius, [("purpur_block", 3), ("purpur_pillar", 1)], inner=radius - 1)
    for z in range(-27, R + 1):
        for x in range(-1, 2):
            s.set(x, -1, z, "end_stone_bricks")
    # великий разлом: кольцевые врата на севере
    cx, cy, cz, rad = 0, 16, -23, 15
    for x in range(-17, 18):
        for y in range(0, 34):
            d = math.hypot(x - cx, y - cy)
            ang = math.degrees(math.atan2(y - cy, x - cx))
            if rad - 1.8 < d <= rad + 1.0 and not (25 < ang < 55):
                for z in (cz, cz - 1):
                    s.set(x, y, z, "crying_obsidian" if (x * 3 + y) % 7 == 0 else "obsidian")
            elif d <= rad - 1.8 and y >= 1:
                if d < 9:
                    s.set(x, y, cz - 1, "purple_stained_glass" if d > 4 else "magenta_stained_glass")
    s.floating.update(p for p in s.b if p[2] in (cz, cz - 1) and p[1] >= 0)
    s.box(-10, 0, cz - 1, 10, 0, cz + 1, "polished_blackstone_bricks")
    for x in range(-10, 11):
        s.set(x, 0, cz + 2, "polished_blackstone_brick_stairs", facing="north", half="bottom", shape="straight", waterlogged="false")
    # обелиски
    for x in (-27, -18, 18, 27):
        for z in (-8, 16):
            h = (22 if abs(x) == 18 else 14) if (x, z) not in ((18, -8), (-27, 16)) else 8
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    for y in range(0, 2):
                        s.set(x + dx, y, z + dz, s.mix(dark))
            for y in range(2, h):
                s.set(x, y, z, "purpur_pillar", axis="y")
                if y < h // 2:
                    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        s.set(x + dx, y, z + dz, "polished_blackstone_wall", up="true", east="none", west="none", north="none", south="none", waterlogged="false")
            if h >= 14:
                s.set(x, h, z, "crying_obsidian")
                s.set(x, h + 2, z, "sea_lantern")
                s.set(x, h + 3, z, "end_rod", facing="up")
    # парящие осколки
    for x, y, z, rr in ((-28, 20, -22, 4.5), (28, 26, -18, 5.0), (-13, 30, 6, 2.6), (16, 23, 9, 3.4), (-30, 15, 5, 2.8), (11, 33, -10, 2.2), (30, 14, 24, 2.5), (-20, 27, 25, 3.0)):
        for dy in range(0, 4):
            s.disc(x, z, y - dy, rr - dy * 1.3, [("end_stone", 2), ("obsidian", 2), ("blackstone", 1)])
        s.set(x, y + 1, z, "purpur_pillar", axis="y")
        s.set(x, y + 2, z, "end_rod", facing="up")
        s.floating.update(p for p in s.b if abs(p[0] - x) <= rr + 1 and abs(p[2] - z) <= rr + 1 and y - 4 <= p[1] <= y + 2)
    gate(s, R - 3, "purpur_pillar", "obsidian", ("purpur_stairs", "purpur_slab", "crying_obsidian"), h=11, w=8)
    outer_wall(s, "purpur_pillar", dark, ("purpur_stairs", "purpur_slab", "crying_obsidian"), "polished_blackstone_wall")
    for x in (-24, 24):
        hall(s, x, -24, 6, 5, 7, "purpur_pillar", dark, ("purpur_stairs", "purpur_slab", "crying_obsidian"), door="south", ruin=0.45)
    gate(s, 18, "purpur_pillar", "obsidian", ("purpur_stairs", "purpur_slab", "crying_obsidian"))
    for z in (6, 12, 24, 30):
        for x in (-4, 4):
            lamp(s, x, z, "polished_blackstone_wall", "soul_lantern")
    entrance_well(s, "purpur_pillar", "crying_obsidian", "nether_brick_fence")
    treasures(s, 16)
    fallen_pillar(s, 7, 27, 1, 0, 15, "purpur_pillar")
    fallen_pillar(s, -12, -12, -1, 0, 14, "purpur_pillar")
    collapse(s, 60)
    rubble(s, 260, [("obsidian", 1), ("blackstone_slab", 2), ("purpur_slab", 1)])
    return s


def outer_courtyard(s, name):
    """Внешний архитектурный пояс: дополнительные павильоны и церемониальные проходы."""
    if name == "azure_sword":
        post, wall, roofset = "stripped_spruce_log", [("smooth_quartz", 5), ("stone_bricks", 2)], ("dark_prismarine_stairs", "dark_prismarine_slab", "lapis_block")
    elif name == "jade_lotus":
        post, wall, roofset = "stripped_warped_stem", [("smooth_quartz", 5), ("prismarine_bricks", 2)], ("warped_stairs", "warped_slab", MOD + "celestial_jade_bricks")
    elif name == "heaven_thunder":
        post, wall, roofset = "polished_basalt", [("polished_blackstone_bricks", 5), ("blackstone", 2)], ("polished_blackstone_brick_stairs", "polished_blackstone_brick_slab", "gilded_blackstone")
    else:
        post, wall, roofset = "purpur_pillar", [("polished_blackstone_bricks", 3), ("obsidian", 2)], ("purpur_stairs", "purpur_slab", "crying_obsidian")
    hall(s, 0, -40, 9, 5, 7, post, wall, roofset, door="south", ruin=0.38)
    hall(s, -40, 0, 5, 8, 6, post, wall, roofset, door="east", ruin=0.42)
    hall(s, 40, 0, 5, 8, 6, post, wall, roofset, door="west", ruin=0.42)
    hall(s, 0, 39, 8, 5, 6, post, wall, roofset, door="north", ruin=0.48)
    for side in (-1, 1):
        for z in range(-34, 35, 4):
            x = side * 37
            if s.r.random() < 0.72:
                pillar(s, x, z, s.r.randint(3, 7), post, s.mix(wall), broken=True)
    for z in range(37, 48):
        level = max(0, (z - 37) // 3)
        for x in range(-7, 8):
            stair = "prismarine_brick_stairs" if name == "jade_lotus" else "stone_brick_stairs"
            s.set(x, level, z, stair, facing="north", half="bottom", shape="straight", waterlogged="false")
    for x, z in ((-38, -38), (38, -38), (-38, 38), (38, 38)):
        s.disc(x, z, -1, 5, wall)
        for y in range(4): s.set(x, y, z, post)
        light = "sea_lantern" if name == "jade_lotus" else "lantern"
        s.set(x, 4, z, light, hanging="false", waterlogged="false")

def altar(s, core):
    """Алтарь в центре и тайник под плитой."""
    s.disc(0, 0, -1, 2, [("chiseled_stone_bricks", 1)])
    s.set(0, 0, 0, "chiseled_stone_bricks")
    s.set(0, 1, 0, core)
    s.set(0, 2, 0, "lantern", hanging="false", waterlogged="false")
    s.set(2, -1, 2, "chiseled_stone_bricks")
    s.chest(2, -2, 2, "north", [("diamond", 1), ("ender_pearl", 2)])


BUILDERS = {"azure_sword": (azure_sword, "lapis_block"), "jade_lotus": (jade_lotus, "emerald_block"),
            "heaven_thunder": (heaven_thunder, "redstone_block"), "void_keepers": (void_keepers, "crying_obsidian")}


# (x, z, радиус, высота, ниже которой в центре удара всё уцелело)
HITS = {
    "azure_sword": [(11, -26, 14, 2), (-26, -16, 9, 1), (-27, 8, 8, 3), (25, 27, 10, 1), (35, -8, 9, 1), (-35, 30, 9, 3)],
    "jade_lotus": [(-10, -30, 13, 2), (29, -14, 10, 1), (-28, 17, 9, 1), (18, 28, 8, 2), (35, 12, 9, 0), (-30, -35, 10, 4)],
    "heaven_thunder": [(7, -18, 11, 7), (-25, -23, 10, 1), (27, 10, 10, 1), (-35, 5, 10, 0), (20, 35, 9, 1), (35, -33, 9, 3)],
    "void_keepers": [(23, -24, 10, 2), (-35, -6, 11, 0), (30, 30, 10, 1), (-22, 35, 10, 2), (35, 8, 9, 1)],
}

WILD = {
    "azure_sword": dict(patches=130, vines=0.07, soil=[("coarse_dirt", 2), ("grass_block", 3)],
                        plants=[("grass", 5), ("fern", 2), ("dead_bush", 1)]),
    "jade_lotus": dict(patches=60, vines=0.14, soil=[("grass_block", 3), ("podzol", 1)],
                       plants=[("grass", 5), ("fern", 3), ("azure_bluet", 1)]),
    "heaven_thunder": dict(patches=110, vines=0.0, soil=[("gravel", 2), ("coarse_dirt", 1), ("basalt", 2)],
                           plants=[("blackstone_slab", 1), ("dead_bush", 1), ("fire", 0)]),
    "void_keepers": dict(patches=90, vines=0.0, soil=[("end_stone", 1), ("soul_soil", 3)],
                         plants=[("warped_roots", 0), ("blackstone_slab", 1)]),
}


# ---------- запись NBT ----------

def _name(t, n):
    d = n.encode()
    return struct.pack(">bH", t, len(d)) + d


def _payload(v):
    t, x = v
    if t == 1: return struct.pack(">b", x)
    if t == 3: return struct.pack(">i", x)
    if t == 8:
        d = x.encode()
        return struct.pack(">H", len(d)) + d
    if t == 9:
        et, items = x
        return struct.pack(">bi", et, len(items)) + b"".join(_payload((et, i)) for i in items)
    if t == 10:
        return b"".join(_name(val[0], k) + _payload(val) for k, val in x.items()) + b"\0"
    raise ValueError(t)


def write(path, s):
    xs, ys, zs = zip(*s.b)
    lo = (-R, BOTTOM, -R)
    size = [2 * R + 1, max(ys) - BOTTOM + 1, 2 * R + 1]
    palette, index, blocks = [], {}, []
    for pos, state in sorted(s.b.items(), key=lambda kv: (kv[0][1], kv[0][0], kv[0][2])):
        if state not in index:
            index[state] = len(palette)
            entry = {"Name": (8, state[0])}
            if state[1]:
                entry["Properties"] = (10, {k: (8, v) for k, v in state[1]})
            palette.append(entry)
        block = {"pos": (9, (3, [pos[i] - lo[i] for i in range(3)])), "state": (3, index[state])}
        if pos in s.nbt and state[0] == "minecraft:chest":
            kind, items = s.nbt[pos]
            block["nbt"] = (10, {"id": (8, kind), "Items": (9, (10, [
                {"Slot": (1, i), "id": (8, bid(n)), "Count": (1, c)} for i, (n, c) in enumerate(items)]))})
        blocks.append(block)
    root = {"DataVersion": (3, 2586), "size": (9, (3, size)), "palette": (9, (10, palette)),
            "blocks": (9, (10, blocks)), "entities": (9, (10, []))}
    buf = io.BytesIO()
    with gzip.GzipFile(fileobj=buf, mode="wb", mtime=0) as g:
        g.write(_name(10, "") + _payload((10, root)))
    path.write_bytes(buf.getvalue())
    return len(blocks)


# ---------- превью ----------

COLORS = {"grass_block": (108, 150, 70), "water": (60, 110, 200), "lapis": (35, 70, 170), "gold": (245, 200, 60),
          "gilded": (130, 100, 45), "crying": (100, 30, 190), "obsidian": (35, 25, 55), "purpur": (170, 125, 170),
          "end_stone": (220, 222, 165), "soul_soil": (80, 62, 50), "end_rod": (250, 245, 230), "soul": (110, 225, 230), "sea_lantern": (200, 240, 235),
          "shroom": (250, 160, 80), "lantern": (255, 205, 100), "dark_prismarine": (45, 100, 90), "prismarine": (100, 165, 150),
          "warped": (40, 130, 125), "celestial_jade": (140, 215, 170), "jade_slab": (140, 215, 170), "quartz": (238, 234, 226),
          "diorite": (200, 200, 200), "iron": (210, 215, 222), "blackstone": (55, 48, 58), "basalt": (80, 80, 88),
          "coal": (20, 20, 20), "magma": (190, 90, 30), "nether": (50, 25, 30), "spruce": (115, 85, 50), "dark_oak": (70, 45, 25),
          "birch_leaves": (135, 175, 90), "birch": (205, 190, 140), "pink": (230, 140, 160), "magenta": (200, 80, 200),
          "purple": (130, 60, 190), "white": (235, 240, 240), "blue_terra": (75, 65, 100), "yellow": (190, 135, 40),
          "redstone": (190, 30, 20), "emerald": (40, 200, 100), "chest": (165, 115, 45), "mossy": (105, 130, 95),
          "coarse": (120, 85, 60), "lily": (50, 130, 50), "grass": (100, 155, 65), "fern": (80, 135, 70), "allium": (185, 120, 220),
          "bluet": (220, 230, 240), "andesite": (135, 138, 138), "smooth_stone": (165, 165, 165), "cobble": (115, 115, 115), "stone": (125, 125, 128)}


def color(name):
    for k, v in COLORS.items():
        if k in name:
            return v
    return (150, 120, 100)


def preview(s, path, k=5):
    from PIL import Image, ImageDraw
    cubes = [(p, st) for p, st in s.b.items() if st[0] != "minecraft:air" and p[1] >= -2]
    cubes.sort(key=lambda c: (c[0][0] + c[0][2] + c[0][1], c[0][1]))
    W, H = int(4 * R * k + 6 * k), int(2 * R * k + 42 * k)
    im = Image.new("RGB", (W, H), (178, 205, 230))
    d = ImageDraw.Draw(im)
    for (x, y, z), (n, props) in cubes:
        c = color(n)
        pr = dict(props)
        h, w, lift = 1.0, 1.0, 0.0
        if "slab" in n:
            h, lift = .5, .5 if pr.get("type") == "top" else 0
        elif any(t in n for t in ("iron_bars", "chain", "end_rod", "fence", "_wall", "button", "grass", "fern", "allium", "bluet", "lily_of")) and "grass_block" not in n:
            w = .4
        elif "lily_pad" in n:
            h = .1
        sx = W / 2 + (x - z) * k
        sy = 39 * k + (x + z) * k / 2 - (y + lift) * k + R * k
        a, hh = k * w, k * h
        top = [(sx, sy - hh - a / 2), (sx + a, sy - hh), (sx, sy - hh + a / 2), (sx - a, sy - hh)]
        d.polygon([top[3], top[2], (sx, sy + a / 2), (sx - a, sy)], fill=tuple(int(v * .78) for v in c))
        d.polygon([top[2], top[1], (sx + a, sy), (sx, sy + a / 2)], fill=tuple(int(v * .6) for v in c))
        d.polygon(top, fill=c)
    im.save(path)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    out_dir = pathlib.Path(sys.argv[2]) if len(sys.argv) > 2 and sys.argv[1] == "--preview" else None
    for name, (builder, core) in BUILDERS.items():
        s = builder()
        outer_courtyard(s, name)
        altar(s, core)
        devastate(s, HITS[name])
        settle(s)
        overgrow(s, WILD[name])
        print(name, write(OUT / f"ruin_{name}.nbt", s), "blocks")
        if out_dir:
            out_dir.mkdir(parents=True, exist_ok=True)
            preview(s, out_dir / f"{name}.png")


if __name__ == "__main__":
    main()
