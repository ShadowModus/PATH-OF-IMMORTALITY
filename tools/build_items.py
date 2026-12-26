#!/usr/bin/env python3
"""3D-модели и текстуры всех предметов мода из одного источника.

Запуск из корня репозитория:
    python3 tools/build_items.py [--preview FILE.png]

Оружие строится вертикально (вдоль +Y, центр x=8, z=8, клинок плоскостью к Z);
положение в руке, в слоте и на земле считается автоматически.
Материалы общие с tools/build_guardians.py.
"""
import argparse
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from build_guardians import Px, rgb, shade, solid, metal, trimmed, jade, gem, noise, vnoise  # noqa: E402

ASSETS = "src/main/resources/assets/pathofimmortality"
RES = 2  # текселей на единицу модели


# --- материалы ---------------------------------------------------------------

def wrap(color, lace):
    """Обмотка рукояти ромбами."""
    base, lc = rgb(color), rgb(lace)

    def f(px):
        x, y = px.p[0] * 2, px.p[1] * 2
        c = shade(px, base, 0.08, False)
        if int(x + y) % 5 == 0 or int(x - y) % 5 == 0:
            c = lc * (1.05 - 0.2 * px.v)
        return c, 255, None
    return f


def glow(color, white=0.45):
    base = rgb(color)

    def f(px):
        t = max(0.0, 1 - 2 * math.hypot(px.u - 0.5, px.v - 0.5))
        c = base * (1 - t * white) + 255 * t * white
        return c * (0.92 + 0.16 * vnoise(px.p, 1.5, 5)), 255, None
    return f


def silk(color, trim):
    base, tc = rgb(color), rgb(trim)

    def f(px):
        c = shade(px, base, 0.06, False) * (1 + 0.14 * math.sin(px.p[0] * 2.2 + px.p[1] * 0.7))
        return c, 255, None
    return f


def blade2d(body, edge, core, ridge=None, outline=None):
    """Раскраска плоского клинка: d — расстояние до края формы, c — до осевой линии."""
    b, e, k = rgb(body), rgb(edge), rgb(core)

    def f(x, y, d, axis):
        c = b * (1.08 if x > 8 else 0.86)
        if d < 0.75:
            c = e * (1.0 if x > 8 else 0.9)
        if axis is not None and abs(axis) < 0.55 and d >= 1.0:
            c = k * (0.55 if int(y * 1.3) % 6 == 0 else 1.0)
        return c * (0.95 + 0.1 * vnoise((x, y * 0.35, 0), 1.2, 31))
    return f


# --- построение --------------------------------------------------------------

class Model:
    def __init__(self, name):
        self.name, self.elements = name, []

    def box(self, x, y, z, w, h, d, mat, rot=None, shade_=True):
        """Параллелепипед; rot = (ось, угол, начало)."""
        self.elements.append(dict(f=[x, y, z], t=[x + w, y + h, z + d], mat=mat, rot=rot, shade=shade_))
        return self

    def cbox(self, y, w, h, d, mat, x=8.0, z=8.0, **kw):
        """Коробка, центрированная по x и z."""
        return self.box(x - w / 2.0, y, z - d / 2.0, w, h, d, mat, **kw)

    def shape(self, inside, x0, y0, x1, y1, depth, paint, z=8.0, step=0.5, axis=None):
        """Плоская фигура из строк-брусков. inside(x, y) задаёт контур."""
        nx, ny = int(round((x1 - x0) / step)), int(round((y1 - y0) / step))
        mask = np.array([[bool(inside(x0 + (i + .5) * step, y0 + (j + .5) * step)) for i in range(nx)] for j in range(ny)])
        assert mask.any(), self.name
        dist = np.zeros(mask.shape)
        cur = mask.copy()
        while cur.any():
            dist[cur] += step
            p = np.pad(cur, 1)
            cur = cur & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]
        runs = []
        for j in range(ny):
            i = 0
            while i < nx:
                if not mask[j, i]:
                    i += 1
                    continue
                s = i
                while i < nx and mask[j, i]:
                    i += 1
                runs.append([s, i, j, j + 1])
        merged = []
        for r in runs:  # склеиваем одинаковые соседние строки
            for q in merged:
                if q[0] == r[0] and q[1] == r[1] and q[3] == r[2]:
                    q[3] = r[3]
                    break
            else:
                merged.append(r)

        def sheet(px):
            x, y = px.p[0], px.p[1]
            i = min(nx - 1, max(0, int((x - x0) / step)))
            j = min(ny - 1, max(0, int((y - y0) / step)))
            a = None if axis is None else x - axis(y)
            c = paint(x, y, dist[j, i] - step, a)
            if px.face not in ("north", "south"):
                c = c * (0.78 if px.face in ("east", "west") else 0.9)
            return c, 255, None

        for s, e, j0, j1 in merged:
            self.box(x0 + s * step, y0 + j0 * step, z - depth / 2.0, (e - s) * step, (j1 - j0) * step, depth, sheet)
        return self

    def tassel(self, x, y, color, z=8.0, length=4.5):
        gold = metal("e0b450")
        self.box(x - .15, y - 1.5, z - .15, .3, 1.5, .3, solid(color))
        self.box(x - .6, y - 2.3, z - .6, 1.2, .9, 1.2, gold)
        self.box(x - .55, y - 2.3 - length * .6, z - .4, 1.1, length * .6, .8, silk(color, color))
        self.box(x - .35, y - 2.3 - length, z - .25, .7, length * .4, .5, silk(color, color))
        return self


def interp(points):
    """Кусочно-линейная функция по списку (y, значение)."""
    ys, vs = zip(*points)
    return lambda y: float(np.interp(y, ys, vs))


def blade_shape(m, y0, y1, half, center=lambda y: 8.0, depth=0.8, paint=None, z=8.0):
    m.shape(lambda x, y: y0 <= y <= y1 and abs(x - center(y)) <= half(y), 0, y0, 16, y1, depth, paint, z=z, axis=center)


def shaft(m, y0, y1, color, rings, ring_mat, w=1.2):
    m.cbox(y0, w, y1 - y0, w, solid(color, 0.14))
    for y, h in rings:
        m.cbox(y, w + .6, h, w + .6, ring_mat)


# --- предметы ----------------------------------------------------------------

def azure_wind_sword():
    m = Model("azure_wind_sword")
    silver, gold = metal("cfdcec"), metal("e2b957")
    half = interp([(5, 1.8), (9, 1.5), (23, 1.75), (26, 1.4), (30, .2)])
    blade_shape(m, 5.0, 30.0, half, paint=blade2d("9fc4ea", "eef8ff", "5ee6ff"), depth=.7)
    m.shape(lambda x, y: 3.0 + abs(x - 8) * .28 <= y <= 5.4 + abs(x - 8) * .55 and abs(x - 8) <= 5,
            2, 2, 14, 9, 1.5, lambda x, y, d, a: rgb("e8f2ff") if d < .5 else rgb("2f66b8"))
    m.cbox(3.4, 2.2, 2.2, 2.2, trimmed(gem("6fe6ff"), "e2b957", 1))
    m.cbox(-2.0, 1.3, 5.0, 1.3, wrap("1f3f7a", "cfdcec"))
    m.cbox(-2.6, 2.0, .7, 2.0, gold)
    m.cbox(-4.0, 1.6, 1.4, 1.6, silver)
    m.cbox(-3.7, .8, .8, 2.0, gem("6fe6ff"))
    m.tassel(8, -3.9, "3f8ee8")
    return m, 0.5


def jade_cloud_spear():
    m = Model("jade_cloud_spear")
    gold = metal("e2b957")
    stone = jade("8fe0b8", "eafff2", None, cracks=False)
    shaft(m, -15, 17, "3c2a22", [(-15, 1.2), (-6, .7), (2, .7), (14, .7)], gold)
    m.cbox(-4.5, 1.6, 6.0, 1.6, wrap("1d5b45", "d9e8d0"))
    m.cbox(-16, .9, 1.0, .9, gold)
    half = interp([(19, 1.0), (22, 2.9), (25, 2.3), (32, .2)])
    blade_shape(m, 19, 32, half, paint=blade2d("62c9a0", "e9fff4", "f4d879"), depth=.9)
    for s in (1, -1):  # завитки-облака
        m.shape(lambda x, y, s=s: math.hypot((x - 8) * s - 3.0, y - 19.6) <= 1.9 and not math.hypot((x - 8) * s - 3.4, y - 20.4) < 1.0
                or (0 <= (x - 8) * s <= 3 and 17.8 <= y <= 19.2), 2, 16, 14, 23, 1.2,
                lambda x, y, d, a: rgb("f4d879") if d < .5 else rgb("3f9f7a"))
    m.cbox(17, 2.4, 2.6, 2.0, trimmed(stone, "e2b957", 1))
    m.cbox(17.6, 1.2, 1.2, 2.4, gem("5dffae"))
    for x in (6.2, 9.8):
        m.tassel(x, 17.4, "c8322f", length=5.5)
    return m, -2.0


def jade_spirit_fan():
    m = Model("jade_spirit_fan")
    gold, rib = metal("d9b45a"), jade("7fcf9f", "e0fff0", None, cracks=False)
    cx, cy, R = 8.0, 3.0, 17.0

    def polar(x, y):
        return math.hypot(x - cx, y - cy), math.degrees(math.atan2(x - cx, y - cy))

    def paint(x, y, d, a):
        r, ang = polar(x, y)
        if r > R - 1.0 or d < .5:
            return rgb("d9b45a")
        if r < 7.5:
            return rgb("5fae83") if (ang + 90) % 18 > 4 else rgb("2f6f52")
        c = rgb("eef6e6") * (0.9 + 0.1 * (int((ang + 90) / 9) % 2))
        ridge = 10.0 + 2.6 * math.sin(ang * .11) + 1.4 * math.sin(ang * .29)
        if r < ridge:
            c = rgb("5f9c86") * (0.8 + .2 * (r - 7.5) / 4)
        elif math.hypot(x - 12.2, y - 16.0) < 1.7:
            c = rgb("e0604a")
        elif abs(math.sin(ang * .2) * 1.5 + 14.2 - r) < .45 and -50 < ang < 5:
            c = rgb("9fc9b8")
        return c

    m.shape(lambda x, y: 4.0 <= polar(x, y)[0] <= R + .5 * abs(math.sin(math.radians(polar(x, y)[1] * 10)))
            and abs(polar(x, y)[1]) <= 66, -9, cy, 25, cy + R + 1, .5, paint)
    for ang in (-45, -22.5, 0, 22.5, 45):
        m.box(7.75, cy, 7.55, .5, 10.5, .9, rib, rot=("z", ang, [cx, cy, 8]))
    for s in (1, -1):  # крайние пластины
        m.shape(lambda x, y, s=s: polar(x, y)[0] <= R + .5 and 63 <= polar(x, y)[1] * s <= 69,
                -9, cy, 25, cy + R, 1.0, lambda x, y, d, a: rgb("3f9b73") if d >= .5 else rgb("cdeedd"))
    m.cbox(cy - 1.2, 2.4, 2.4, 1.6, gold)
    m.cbox(cy - .5, 1.0, 1.0, 2.2, gem("5dffae"))
    m.tassel(8, cy - 1.2, "2fa878")
    return m, 4.0


def celestial_qi_staff():
    m = Model("celestial_qi_staff")
    gold, white = metal("e6c264"), jade("f0f4fb", "a8c4f0", None, cracks=False)
    shaft(m, -15, 18, "d8dfe9", [(-15, 1.4), (-7, .7), (6, .7), (15, 1.0)], gold)
    m.cbox(-3, 1.6, 6.0, 1.6, wrap("2a4b8f", "e6c264"))
    m.cbox(-16.0, 1.0, 1.0, 1.0, gem("9fd8ff"))
    m.cbox(18, 3.0, 1.2, 2.4, trimmed(white, "e6c264", 1))
    cy = 23.4

    def ring(x, y):
        r = math.hypot(x - 8, y - cy)
        return 4.4 <= r <= 6.2 and not (y > cy + 3.5 and abs(x - 8) < 2.0)

    m.shape(ring, 0, 16, 16, 31.5, 1.2, lambda x, y, d, a: rgb("fff0b8") if d < .5 else rgb("d9a83f"))
    for s in (1, -1):
        m.box(8 + s * 5.6 - .5, cy - .5, 7.5, 1.0, 4.5, 1.0, gold, rot=("z", -s * 22.5, [8 + s * 5.6, cy, 8]))
        m.cbox(cy - 2.6, 1.0, 1.6, 1.0, gem("9fd8ff"), x=8 + s * 7.6)
    m.cbox(cy - 2.0, 4.0, 4.0, 2.6, glow("69c8ff"), shade_=False)
    m.cbox(cy - 1.4, 2.8, 2.8, 4.0, glow("8fdcff", .6), shade_=False)
    m.cbox(cy + 5.0, 1.4, 2.4, 1.4, gem("bfeaff"))
    m.cbox(cy + 7.4, .6, 1.0, .6, gem("e8f8ff"))
    return m, 0.0


def crimson_lotus_dagger():
    m = Model("crimson_lotus_dagger")
    gold = metal("d9a84e")
    center = interp([(5, 8.0), (12, 7.6), (17, 8.4), (20, 10.0)])
    half = interp([(5, 1.6), (10, 2.3), (15, 1.9), (20, .2)])
    blade_shape(m, 5, 20, half, center=center, paint=blade2d("b8242f", "ffd0c4", "ff7a5c"), depth=.8)
    for ang, ln in ((-45, 3.6), (-22.5, 4.4), (22.5, 4.4), (45, 3.6)):
        m.box(7.0, 4.0, 7.2 if abs(ang) > 30 else 7.0, 2.0, ln, 1.6 if abs(ang) > 30 else 2.0,
              trimmed(solid("e0455a", .1), "ffc2c8", 1), rot=("z", ang, [8, 4, 8]))
    m.cbox(3.0, 3.0, 1.8, 2.4, gold)
    m.cbox(3.3, 1.2, 1.2, 3.0, gem("ff4a5c"))
    m.cbox(-1.6, 1.4, 4.6, 1.4, wrap("2a1418", "c8404a"))
    m.cbox(-2.8, 2.2, 1.2, 2.2, gold)
    m.cbox(-3.6, 1.0, .8, 1.0, gem("ff4a5c"))
    m.tassel(8, -3.4, "d83848", length=3.5)
    return m, 0.7


def thunder_halberd():
    m = Model("thunder_halberd")
    gold, dark = metal("dcae44"), metal("4a3a72")
    shaft(m, -15, 21, "241c30", [(-15, 1.2), (-5, .7), (5, .7), (17, .8)], gold)
    m.cbox(-3, 1.6, 6.0, 1.6, wrap("4c2a78", "dcae44"))
    m.cbox(-16, .9, 1.0, .9, gem("ffe25a"))
    blade_shape(m, 24, 32, interp([(24, .8), (26.5, 1.9), (32, .2)]), paint=blade2d("7a5cc0", "f4ecff", "ffe25a"), depth=.9)

    def crescent(x, y):
        return (math.hypot(x - 9.0, y - 21.0) <= 7.0 and math.hypot(x - 6.4, y - 21.0) >= 6.2 and x > 9.2)

    paint = blade2d("6a4cb0", "f4ecff", "ffe25a")
    m.shape(crescent, 8, 13, 17, 29, .8, lambda x, y, d, a: paint(x, y, d, None))
    m.shape(lambda x, y: 8.5 <= x <= 13.5 and abs(y - 21) <= 1.1, 8, 19, 14, 23, 1.2,
            lambda x, y, d, a: rgb("dcae44") if d < .5 else rgb("4a3a72"))
    m.shape(lambda x, y: 2.5 <= x <= 7.6 and abs(y - 21 - (7.6 - x) * .35) <= max(.3, (x - 2.5) * .34),
            2, 18, 8, 25, .9, lambda x, y, d, a: rgb("e8ddff") if d < .5 else rgb("6a4cb0"))
    m.cbox(19.5, 2.6, 3.4, 2.2, trimmed(dark, "dcae44", 1))
    m.cbox(20.4, 1.4, 1.4, 2.8, gem("ffe25a"))
    m.tassel(8, 18.6, "7b3fd0", z=9.4, length=5.0)
    return m, -2.0


def void_chain_blade():
    m = Model("void_chain_blade")
    iron, violet = metal("2a2140"), metal("5a3a8a")
    m.cbox(-1.0, 1.5, 9.0, 1.5, wrap("171022", "8a4fd0"))
    m.cbox(8.0, 3.2, 1.4, 2.2, trimmed(iron, "8a4fd0", 1))
    m.cbox(8.1, 1.2, 1.2, 2.8, gem("d77bff"))
    outer = interp([(9, 10.0), (14, 11.0), (19, 12.4), (23, 12.0), (27, 9.0), (29, 4.0)])
    inner = interp([(9, 6.4), (15, 7.0), (20, 8.0), (23, 7.0), (25.5, 4.8), (29, 3.6)])

    def sickle(x, y):
        tooth = 1.0 * ((y * .45) % 1.0) if 11 < y < 22 else 0.0
        return 9.4 <= y <= 29 and inner(y) <= x <= outer(y) + tooth

    paint = blade2d("3b2266", "d9a8ff", "f0c8ff")
    m.shape(sickle, 2, 9, 15, 30, .8, lambda x, y, d, a: paint(x, y, d, a if 11 < y < 25 else None),
            axis=lambda y: (inner(y) + outer(y)) / 2)
    m.cbox(-2.0, 2.0, 1.0, 2.0, violet)
    for k in range(5):  # звенья цепи попеременно в двух плоскостях
        y = -3.9 - k * 1.8
        x = 8 - .35 * k * k * .5
        if k % 2 == 0:
            for dx in (-.8, .4):
                m.box(x + dx, y, 7.8, .4, 2.2, .4, violet)
            for dy in (0, 1.8):
                m.box(x - .4, y + dy, 7.8, .8, .4, .4, violet)
        else:
            for dz in (-.8, .4):
                m.box(x - .2, y, 8 + dz, .4, 2.2, .4, iron)
            for dy in (0, 1.8):
                m.box(x - .2, y + dy, 7.6, .4, .4, .8, iron)
    m.cbox(-14.0, 2.4, 2.6, 2.4, trimmed(iron, "8a4fd0", 1), x=4.6)
    m.cbox(-13.3, 1.2, 1.2, 3.0, gem("d77bff"), x=4.6)
    m.box(4.1, -15.8, 7.5, 1.0, 2.0, 1.0, violet)
    return m, 3.0


def mountainbreaker_axe():
    m = Model("mountainbreaker_axe")
    bronze, stone = metal("b08a4e"), jade("8a8478", "b9b2a2", "5c7a3c", seed=91)
    shaft(m, -12, 24, "4a2f1e", [(-12, 1.4), (-4, .8), (8, .8)], bronze, w=1.5)
    m.cbox(-9, 1.9, 7.0, 1.9, wrap("5a2c1c", "c9a060"))
    cy = 20.0

    def head(x, y):
        dx, dy = abs(x - 8), y - cy
        half = 2.2 + max(0.0, dx - 3.0) * 1.15
        return dx <= 10.2 and abs(dy) <= min(half, 9.0) and math.hypot(dx - 1.0, dy) <= 10.2

    def paint(x, y, d, a):
        dx = abs(x - 8)
        if dx > 7.6 and d < 1.6:
            return rgb("e8e4d8") * (.92 + .16 * noise(int(y * 2), 0, 0, 3))
        c = rgb("77716a") * (.82 + .36 * vnoise((x, y, 0), 2.2, 17))
        if d < .6:
            c = rgb("c9a060")
        elif abs(math.hypot(dx - 4.4, y - cy) - 2.0) < .4 or (dx > 2.2 and abs(y - cy) < .35 and dx < 6.4):
            c = rgb("ffc65a")
        elif abs(vnoise((x, y, 0), 2.6, 55) - .5) < .025:
            c = c * .5
        return c

    m.shape(head, -3, cy - 10, 19, cy + 10, 1.8, paint)
    m.cbox(cy - 3.0, 3.6, 6.0, 3.0, trimmed(stone, "b08a4e", 1))
    m.cbox(cy - 1.2, 2.4, 2.4, 3.8, trimmed(gem("ffb23c"), "b08a4e", 1))
    m.cbox(24, 1.6, 2.4, 1.6, bronze)
    m.cbox(26.4, .8, 1.6, .8, bronze)
    return m, -5.5


def starfall_hammer():
    m = Model("starfall_hammer")
    iron = trimmed(jade("2c2a45", "7a78c8", None, seed=13), "e0b450", 1)
    gold = metal("e0b450")
    shaft(m, -12, 18, "2a2038", [(-12, 1.4), (-3, .8), (9, .8), (15, 1.0)], gold, w=1.5)
    m.cbox(-9, 1.9, 7.0, 1.9, wrap("1c2350", "9fc0ff"))
    m.cbox(-13.6, 2.2, 1.6, 2.2, gem("8fc8ff"))
    m.box(1.0, 18, 4.5, 14, 9, 7, iron)
    for x in (-.8, 15.0):
        m.box(x, 18.8, 5.2, 1.8, 7.4, 5.6, gold)
    for x, w in ((-2.0, 1.2), (16.8, 1.2)):
        m.box(x, 20.3, 6.2, w, 4.4, 3.6, glow("8fc8ff"), shade_=False)
    m.box(3.0, 17.4, 4.2, 1.2, 10.2, 7.6, gold)
    m.box(11.8, 17.4, 4.2, 1.2, 10.2, 7.6, gold)
    star = lambda x, y: abs(x - 8) ** .6 + abs(y - 22.5) ** .6 <= 3.4 ** .6
    for z in (4.2, 11.8):
        m.shape(star, 4, 18, 12, 27, .6, lambda x, y, d, a: rgb("ffffff") if math.hypot(x - 8, y - 22.5) < 1.2 else rgb("ffe58a"), z=z)
    m.cbox(27, 2.4, 1.2, 2.4, gold)
    m.cbox(28.2, 1.2, 2.2, 1.2, gem("8fc8ff"))
    return m, -5.5


def moonlight_umbrella():
    m = Model("moonlight_umbrella")
    silver, white = metal("cdd8ee"), jade("e8eefc", "b0c0ea", None, cracks=False)
    shaft(m, -10, 25, "2c3050", [(-10, 1.0), (14, 1.2)], silver, w=1.0)
    m.cbox(-7, 1.5, 6.0, 1.5, wrap("2b3a6e", "dfe8ff"))
    m.cbox(-11.4, 1.8, 1.4, 1.8, trimmed(white, "cdd8ee", 1))
    m.tassel(8, -11.2, "8fa6e8", length=2.4)
    # Купол из восьмиугольных ярусов.
    tiers = [(18.0, 12.0, 1.0), (19.0, 10.6, 1.2), (20.2, 8.8, 1.2), (21.4, 6.6, 1.1), (22.5, 4.2, 1.0)]

    def canopy(level):
        base = rgb(("2c3f7c", "34498c", "3f579c", "4a66ac", "5874bc")[level])

        def f(px):
            x, y, z = px.p
            ang = math.degrees(math.atan2(x - 8, z - 8))
            r = math.hypot(x - 8, z - 8)
            c = base * (0.92 + 0.16 * vnoise(px.p, 2.0, 7))
            if r * abs(math.sin(math.radians((ang + 11.25) % 45 - 22.5))) < .4:
                c = rgb("b9c8f0")
            if px.face == "up" and level == 1 and math.hypot(x - 8 - 5, z - 8 - 6) < 2.6 and math.hypot(x - 8 - 6.2, z - 8 - 5) > 2.0:
                c = rgb("fff6c8")
            if px.face == "up" and noise(int(x * 2), int(z * 2), level, 9) > .975:
                c = rgb("ffffff")
            if level == 0 and px.face != "up" and px.face != "down" and y < 18.5:
                c = rgb("e3eaff")
            return c, 255, None
        return f

    for level, (y, r, h) in enumerate(tiers):
        inner = tiers[level + 1][1] - .6 if level + 1 < len(tiers) else 0
        # строки восьмиугольника, середина полая
        k = -r
        while k < r - 1e-6:
            step = min(1.0, r - k)
            zc = k + step / 2
            half = min(r, r * 1.414 - abs(zc))
            hole = max(0.0, min(inner, inner * 1.414 - abs(zc))) if abs(zc) < inner else 0.0
            if hole <= 0:
                m.box(8 - half, y, 8 + k, 2 * half, h, step, canopy(level))
            else:
                m.box(8 - half, y, 8 + k, half - hole, h, step, canopy(level))
                m.box(8 + hole, y, 8 + k, half - hole, h, step, canopy(level))
            k += step
    for x, z in ((-11.6, 0), (11.6, 0), (0, -11.6), (0, 11.6), (8.2, 8.2), (-8.2, 8.2), (8.2, -8.2), (-8.2, -8.2)):
        m.box(8 + x - .15, 15.8, 8 + z - .15, .3, 2.2, .3, silver)
        m.box(8 + x - .4, 14.9, 8 + z - .4, .8, .9, .8, gem("bfd4ff"))
    m.cbox(23.5, 2.0, 1.0, 2.0, silver)
    m.cbox(24.5, 1.2, 2.0, 1.2, gem("fff0b8"))
    return m, -4.0


def twin_serpent_blades():
    m = Model("twin_serpent_blades")
    gold = metal("d9b050")
    for s, z, body, edge, core, grip, eye in ((-1, 7.3, "2f9a62", "d8ffe6", "a8ff7a", "123524", "ffe25a"),
                                              (1, 8.7, "a82f3c", "ffdcd6", "ffa05a", "341016", "7dffc0")):
        # Клинки расходятся от рукоятей в стороны, образуя крест у основания.
        center = lambda y, s=s: 8 + s * ((y - 4) * .34 - .5) + math.sin((y - 6) * .75) * .9
        half = interp([(6, 1.3), (20, 1.3), (25, .2)])
        m.shape(lambda x, y: 6 <= y <= 25 and abs(x - center(y)) <= half(y), -2, 6, 18, 25, .7,
                blade2d(body, edge, core), z=z, axis=center)
        gx = 8 - s * .2
        m.cbox(4.4, 3.4, 1.8, 1.4, trimmed(solid(body), "d9b050", 1), x=gx, z=z)
        m.cbox(4.8, .9, .9, 1.9, gem(eye), x=gx, z=z)
        x = 8 - s * 1.4
        m.box(x - .6, -.6, z - .6, 1.2, 5.2, 1.2, wrap(grip, body), rot=("z", -s * 22.5 if False else 0, [x, 4, z]))
        m.cbox(-1.8, 1.8, 1.2, 1.4, gold, x=x, z=z)
    return m, 1.5


def spiritual_ribbon():
    m = Model("spiritual_ribbon")
    gold = metal("e6c264")
    center = lambda y: 8 + math.sin((y - 2) * .42) * min(5.5, (y - 2) * .55)
    half = interp([(2, .8), (6, 1.5), (24, 1.7), (29, .9), (30, .2)])

    def paint(x, y, d, a):
        c = rgb("ff9fbc") * (.78 + .32 * abs(math.sin((y - 2) * .42 + .9)))
        if d < .5:
            c = rgb("ffe29a")
        elif a is not None and abs(a) < .35 and int(y) % 3 != 0:
            c = rgb("fff2f6")
        return c

    m.shape(lambda x, y: 2.5 <= y <= 30 and abs(x - center(y)) <= half(y), -2, 2.5, 18, 30, .4, paint, axis=center)
    other = lambda y: 8 - math.sin((y - 2) * .38) * min(4.0, (y - 2) * .45)
    m.shape(lambda x, y: 2.5 <= y <= 21 and abs(x - other(y)) <= .9, -2, 2.5, 18, 21, .4,
            lambda x, y, d, a: rgb("d8f4ff") if d >= .5 else rgb("8fd0f0"), z=9.0)
    ring = lambda x, y: 1.6 <= math.hypot(x - 8, y - .4) <= 2.9
    m.shape(ring, 4, -3, 12, 4, 1.2, lambda x, y, d, a: rgb("fff0b8") if d < .5 else rgb("d9a83f"))
    m.cbox(2.4, 1.8, 1.4, 1.8, gem("ff6f9c"))
    m.tassel(8, -2.3, "ff7aa2", length=4.0)
    return m, 0.4


def spirit_stone():
    m = Model("spirit_stone")
    rock = solid("5a5866", .3, seed=4)

    def crystal(px):
        x, y, z = px.p
        c = rgb("49d8d0") * (.7 + .05 * y) + 40 * vnoise(px.p, 1.6, 77)
        if px.edge == 0:
            c = c * .4 + 255 * .6
        return c, 255, None

    m.box(3, 0, 4, 10, 2, 8, rock)
    m.box(4.5, 2, 5, 7, 1, 6, rock)
    for x, z, w, h, rot in ((6.4, 6.4, 3.2, 9.0, None), (3.6, 6.8, 2.4, 5.5, 22.5), (10.0, 6.2, 2.4, 6.5, -22.5),
                            (6.0, 4.4, 2.0, 3.8, None), (8.6, 9.4, 1.8, 3.0, None)):
        r = None if rot is None else ("z", rot, [x + w / 2, 2, z + w / 2])
        m.box(x, 2, z, w, h, w, crystal, rot=r, shade_=True)
        m.box(x + w * .2, 2 + h, z + w * .2, w * .6, w * .45, w * .6, crystal, rot=r)
        m.box(x + w * .36, 2 + h + w * .45, z + w * .36, w * .28, w * .35, w * .28, crystal, rot=r)
    return m, None


def pill(name, base, swirl, leaf, dish):
    """Круглая пилюля на лотосовом блюдце."""
    m = Model(name)
    bc, sc = rgb(base), rgb(swirl)

    def skin(px):
        x, y, z = px.p
        dx, dy, dz = x - 8, y - 7.5, z - 8
        light = max(0.0, (-dx * .4 + dy * .7 - dz * .5) / 5.0)
        c = bc * (.72 + .5 * light) + 255 * max(0.0, light - .62) * 1.4
        if abs(math.sin(math.atan2(dx, dz) * 2 + dy * .9)) < .22:
            c = sc * (.85 + .3 * light)
        return c * (.94 + .12 * vnoise(px.p, 1.2, 19)), 255, None

    r, step = 4.6, 1.0
    y = -r
    while y < r - .01:
        ry = math.sqrt(max(0.0, r * r - (y + step / 2) ** 2))
        a, b = max(1.0, round(ry * 2) / 2), max(1.0, round(ry * 1.4) / 2)
        m.box(8 - a, 7.5 + y, 8 - b, 2 * a, step, 2 * b, skin)
        if a - b > .2:
            m.box(8 - b, 7.5 + y, 8 - a, 2 * b, step, a - b, skin)
            m.box(8 - b, 7.5 + y, 8 + b, 2 * b, step, a - b, skin)
        y += step
    m.cbox(1.6, 6.0, 1.3, 6.0, trimmed(solid(dish), "e6c264", 1))
    m.cbox(.6, 4.0, 1.0, 4.0, metal("e6c264"))
    petal = trimmed(solid(leaf, .08), "fff4e0", 1)
    for s in (-1, 1):
        m.box(8 + s * 3.0 - .4, 2.2, 6.0, .8, 3.6, 4.0, petal, rot=("z", -s * 45, [8 + s * 3.0, 2.2, 8]))
        m.box(6.0, 2.2, 8 + s * 3.0 - .4, 4.0, 3.6, .8, petal, rot=("x", s * 45, [8, 2.2, 8 + s * 3.0]))
    return m, None


def qi_pill():
    return pill("qi_pill", "3f9ee8", "d8f4ff", "e8f4ff", "2f5f9a")


def meridian_pill():
    return pill("meridian_pill", "d8404e", "ffd86a", "ffb0c0", "2f7a58")


ITEMS = [azure_wind_sword, jade_cloud_spear, jade_spirit_fan, celestial_qi_staff, crimson_lotus_dagger,
         thunder_halberd, void_chain_blade, mountainbreaker_axe, starfall_hammer, moonlight_umbrella,
         twin_serpent_blades, spiritual_ribbon, spirit_stone, qi_pill, meridian_pill]


# --- развёртка ---------------------------------------------------------------

def hidden(model, el, at):
    """Грань целиком внутри соседних брусков: её не видно, и рисовать незачем."""
    if el["rot"] and el["rot"][1]:
        return False
    others = [o for o in model.elements if o is not el and not (o["rot"] and o["rot"][1])]
    center = np.array([(a + b) / 2.0 for a, b in zip(el["f"], el["t"])])
    steps = 9
    for i in range(steps):
        for j in range(steps):
            p = np.array(at((i + .5) / steps, (j + .5) / steps), float)
            out = p - center
            size = np.array(el["t"], float) - np.array(el["f"], float)
            axis = int(np.argmax(np.abs(out) / np.maximum(size, 1e-9)))
            p[axis] += 0.01 * (1 if out[axis] >= 0 else -1)
            if not any(all(o["f"][k] - 1e-6 <= p[k] <= o["t"][k] + 1e-6 for k in range(3)) for o in others):
                return False
    return True

def face_points(f, t):
    """Для каждой грани: размеры и функция (u, v) -> точка, в порядке UV Minecraft."""
    (x0, y0, z0), (x1, y1, z1) = f, t
    w, h, d = x1 - x0, y1 - y0, z1 - z0
    return {
        "north": (w, h, lambda u, v: (x1 - u * w, y1 - v * h, z0)),
        "south": (w, h, lambda u, v: (x0 + u * w, y1 - v * h, z1)),
        "east": (d, h, lambda u, v: (x1, y1 - v * h, z1 - u * d)),
        "west": (d, h, lambda u, v: (x0, y1 - v * h, z0 + u * d)),
        "up": (w, d, lambda u, v: (x0 + u * w, y1, z0 + v * d)),
        "down": (w, d, lambda u, v: (x0 + u * w, y0, z1 - v * d)),
    }


def texture(model):
    """Рисует все грани и укладывает их в квадратный атлас; одинаковые куски общие."""
    patches, keys = [], {}
    for el in model.elements:
        el["faces"] = {}
        for name, (w, h, at) in face_points(el["f"], el["t"]).items():
            if hidden(model, el, at):
                continue
            tw, th = max(1, int(round(w * RES))), max(1, int(round(h * RES)))
            img = np.zeros((th, tw, 4), np.uint8)
            for j in range(th):
                for i in range(tw):
                    p = at((i + .5) / tw, (j + .5) / th)
                    c, a, _ = el["mat"](Px(name, i, j, tw, th, p))
                    img[j, i] = list(np.clip(c, 0, 255).astype(np.uint8)) + [a]
            key = (tw, th, img.tobytes())
            if key not in keys:
                keys[key] = len(patches)
                patches.append(img)
            el["faces"][name] = keys[key]
    model.elements = [el for el in model.elements if el["faces"]]
    size = 64
    while True:
        pos, x, y, row, ok = [None] * len(patches), 0, 0, 0, True
        for k in sorted(range(len(patches)), key=lambda k: (-patches[k].shape[0], -patches[k].shape[1])):
            h, w = patches[k].shape[:2]
            if x + w + 2 > size:
                x, y, row = 0, y + row, 0
            if w + 2 > size or y + h + 2 > size:
                ok = False
                break
            pos[k] = (x + 1, y + 1)
            x, row = x + w + 2, max(row, h + 2)
        if ok:
            break
        size *= 2
    atlas = np.zeros((size, size, 4), np.uint8)
    for k, img in enumerate(patches):
        x, y = pos[k]
        h, w = img.shape[:2]
        atlas[y - 1:y + h + 1, x - 1:x + w + 1] = np.pad(img, ((1, 1), (1, 1), (0, 0)), mode="edge")
    for el in model.elements:
        for name, k in el["faces"].items():
            x, y = pos[k]
            h, w = patches[k].shape[:2]
            el["faces"][name] = [x, y, x + w, y + h]
    model.atlas = atlas


# --- положение в руке, слоте, на земле ---------------------------------------

def rot_xyz(deg):
    """Поворот display-блока: сначала Z, потом Y, потом X."""
    x, y, z = [math.radians(a) for a in deg]
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mx @ my @ mz


def corners(model):
    out = []
    for el in model.elements:
        for x in (el["f"][0], el["t"][0]):
            for y in (el["f"][1], el["t"][1]):
                for z in (el["f"][2], el["t"][2]):
                    out.append(rotate_point(np.array([x, y, z], float), el["rot"]))
    return np.array(out)


def rotate_point(p, rot):
    if not rot:
        return p
    axis, angle, origin = rot
    deg = [angle if axis == a else 0 for a in "xyz"]
    o = np.array(origin, float)
    return rot_xyz(deg) @ (p - o) + o


def fitted(points, rotation, size):
    """Вписать модель в квадрат size x size по центру."""
    q = (points - 8) @ rot_xyz(rotation).T
    lo, hi = q.min(0), q.max(0)
    scale = min(4.0, size / max(hi[0] - lo[0], hi[1] - lo[1]))
    t = -(lo + hi) / 2 * scale
    return entry(rotation, t, scale)


def entry(rotation, translation, scale):
    return {"rotation": [round(float(v), 2) for v in rotation],
            "translation": [round(float(max(-80, min(80, v))), 2) for v in translation],
            "scale": [round(float(scale), 3)] * 3}


def held(rotation, base, vanilla_scale, scale, grip_y):
    """Ставит рукоять (grip_y) туда же, где она у ванильного меча."""
    axis = rot_xyz(rotation) @ np.array([0.0, 1.0, 0.0])
    t = np.array(base) + axis * (-7.0 * vanilla_scale - scale * (grip_y - 8))
    return entry(rotation, t, scale)


def display(model, grip_y):
    pts = corners(model)
    if grip_y is None:  # камень и пилюли
        return {
            "gui": fitted(pts, (22, 35, 0), 14.0),
            "ground": entry((0, 0, 0), (0, 2.5, 0), .45),
            "fixed": fitted(pts, (0, 180, 0), 13.0),
            "thirdperson_righthand": entry((60, 45, 0), (0, 2.5, 1), .42),
            "thirdperson_lefthand": entry((60, 45, 0), (0, 2.5, 1), .42),
            "firstperson_righthand": entry((0, 30, 0), (1.5, 3, 0), .5),
            "firstperson_lefthand": entry((0, 30, 0), (1.5, 3, 0), .5),
        }
    length = pts[:, 1].max() - pts[:, 1].min()
    third = min(.85, 34.0 / length)
    first = min(.68, 24.0 / length)
    flat = model.name == "moonlight_umbrella"
    out = {
        "gui": fitted(pts, (60, 0, -45) if flat else (0, 20, -45), 16.0),
        "ground": entry((0, 0, 0), (0, 2 + length * .08, 0), min(.5, 17.0 / length)),
        "fixed": fitted(pts, (0, 180, -45), 15.0),
    }
    # Для левой руки игра сама меняет знак поворота Y/Z и переноса X,
    # поэтому перенос берётся тот же, что и для правой.
    for view, base, vanilla, scale, angle in (("thirdperson", (0, 4.0, .5), .85, third, 10),
                                              ("firstperson", (1.13, 3.2, 1.13), .68, first, -20)):
        right = held((0, -90, angle), base, vanilla, scale, grip_y)
        out[view + "_righthand"] = right
        out[view + "_lefthand"] = dict(right, rotation=[0, 90, -angle])
    return out


def to_json(model, grip_y):
    size = model.atlas.shape[0]
    elements = []
    for el in model.elements:
        for v in el["f"] + el["t"]:
            assert -16 <= v <= 32, "%s: координата %s вне [-16, 32]" % (model.name, v)
        e = {"from": [round(v, 3) for v in el["f"]], "to": [round(v, 3) for v in el["t"]]}
        if el["rot"] and el["rot"][1]:
            axis, angle, origin = el["rot"]
            assert angle in (-45, -22.5, 22.5, 45), model.name
            e["rotation"] = {"origin": origin, "axis": axis, "angle": angle}
        if not el["shade"]:
            e["shade"] = False
        e["faces"] = {n: {"uv": [round(v * 16.0 / size, 4) for v in uv], "texture": "#t"} for n, uv in el["faces"].items()}
        elements.append(e)
    tex = "pathofimmortality:item/" + model.name
    return {"gui_light": "front", "textures": {"t": tex, "particle": tex}, "elements": elements, "display": display(model, grip_y)}


# --- превью ------------------------------------------------------------------

def render(model, disp, size=300, ss=2):
    """Значок слота: так предмет увидит игрок в инвентаре."""
    n = size * ss
    img = np.zeros((n, n, 3))
    img[:] = (52, 50, 58)
    depth = np.full((n, n), -1e9)
    R, s, t = rot_xyz(disp["rotation"]), disp["scale"][0], np.array(disp["translation"])
    unit = n / 17.0
    for el in model.elements:
        for name, (w, h, at) in face_points(el["f"], el["t"]).items():
            if name not in el["faces"]:
                continue
            u1, v1, u2, v2 = el["faces"][name]
            quad = []
            for u, v in ((0, 0), (1, 0), (1, 1), (0, 1)):
                p = rotate_point(np.array(at(u, v), float), el["rot"])
                q = R @ ((p - 8) * s) + t
                quad.append((n / 2 + q[0] * unit, n / 2 - q[1] * unit, q[2], u1 + u * (u2 - u1), v1 + v * (v2 - v1)))
            quad = np.array(quad)
            a, b, c = quad[1, :3] - quad[0, :3], quad[3, :3] - quad[0, :3], None
            nrm = np.cross(a * (1, -1, 1), b * (1, -1, 1))
            length = np.linalg.norm(nrm)
            if length < 1e-9:
                continue
            light = .72 + .28 * abs(nrm @ np.array([.3, .7, .65])) / length
            for tri in ((0, 1, 2), (0, 2, 3)):
                raster(img, depth, quad[list(tri)], model.atlas, light)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((size, size), Image.LANCZOS)


def raster(img, depth, v, tex, light):
    n = depth.shape[0]
    x0, x1 = max(int(v[:, 0].min()), 0), min(int(v[:, 0].max()) + 2, n)
    y0, y1 = max(int(v[:, 1].min()), 0), min(int(v[:, 1].max()) + 2, n)
    if x0 >= x1 or y0 >= y1:
        return
    xs, ys = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
    (ax, ay), (bx, by), (cx, cy) = v[:, :2]
    det = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
    if abs(det) < 1e-9:
        return
    l0 = ((by - cy) * (xs - cx) + (cx - bx) * (ys - cy)) / det
    l1 = ((cy - ay) * (xs - cx) + (ax - cx) * (ys - cy)) / det
    l2 = 1 - l0 - l1
    inside = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
    z = l0 * v[0, 2] + l1 * v[1, 2] + l2 * v[2, 2]
    u = np.clip((l0 * v[0, 3] + l1 * v[1, 3] + l2 * v[2, 3]).astype(int), 0, tex.shape[1] - 1)
    w = np.clip((l0 * v[0, 4] + l1 * v[1, 4] + l2 * v[2, 4]).astype(int), 0, tex.shape[0] - 1)
    texel = tex[w, u]
    dz = depth[y0:y1, x0:x1]
    ok = inside & (texel[..., 3] > 0) & (z > dz)
    img[y0:y1, x0:x1][ok] = texel[..., :3][ok] * light
    dz[ok] = z[ok]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview")
    args = ap.parse_args()
    with open(os.path.join(ASSETS, "lang/ru_ru.json"), encoding="utf-8") as f:
        names = json.load(f)
    tiles = []
    for make in ITEMS:
        model, grip = make()
        texture(model)
        data = to_json(model, grip)
        Image.fromarray(model.atlas, "RGBA").save(os.path.join(ASSETS, "textures/item", model.name + ".png"))
        with open(os.path.join(ASSETS, "models/item", model.name + ".json"), "w", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
        print(model.name, "elements", len(model.elements), "atlas", model.atlas.shape[0])
        if args.preview:
            tiles.append((names.get("item.pathofimmortality." + model.name, model.name),
                          render(model, data["display"]["gui"])))
    if args.preview:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 15)
        sheet = Image.new("RGB", (5 * 310, 3 * 338), (30, 30, 36))
        for i, (name, tile) in enumerate(tiles):
            x, y = (i % 5) * 310 + 5, (i // 5) * 338 + 5
            sheet.paste(tile, (x, y))
            ImageDraw.Draw(sheet).text((x + 150, y + 316), name, font=font, fill=(230, 230, 236), anchor="mm")
        sheet.save(args.preview)


if __name__ == "__main__":
    main()
