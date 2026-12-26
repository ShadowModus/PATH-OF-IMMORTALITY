#!/usr/bin/env python3
"""Модели четырёх древних хранителей: геометрия, текстуры и Java-код из одного источника.

Запуск из корня репозитория:
    python3 tools/build_guardians.py [--preview DIR]

Координаты задаются в обычных пикселях модели (Y вниз, земля y=24, лицо смотрит в -Z).
Внутри всё умножается на DETAIL=2, чтобы текстуры были вдвое подробнее;
GuardianModel компенсирует это масштабом 0.5.
"""
import argparse
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw

DETAIL = 2
TEX_W = 512
RES = "src/main/resources/assets/pathofimmortality/textures/entity"
JAVA = "src/main/java/ru/pathofimmortality/client/model/GuardianGeometry.java"


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def noise(a, b, c, seed=0):
    n = (int(a) * 73856093) ^ (int(b) * 19349663) ^ (int(c) * 83492791) ^ (seed * 2654435761)
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n >> 8) & 0xFFFF) / 65535.0


def vnoise(p, scale, seed=0):
    q = [c / scale for c in p]
    i = [math.floor(c) for c in q]
    f = [c - k for c, k in zip(q, i)]
    f = [t * t * (3 - 2 * t) for t in f]
    total = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[0] if dx else 1 - f[0]) * (f[1] if dy else 1 - f[1]) * (f[2] if dz else 1 - f[2])
                total += w * noise(i[0] + dx, i[1] + dy, i[2] + dz, seed)
    return total


class Px:
    """Один тексель: грань, координаты на грани и точка в пространстве детали."""

    def __init__(self, face, i, j, w, h, p):
        self.face, self.i, self.j, self.w, self.h, self.p = face, i, j, w, h, p
        self.u = (i + 0.5) / w
        self.v = (j + 0.5) / h
        self.side = face in ("north", "south", "east", "west")

    @property
    def edge(self):
        return min(self.i, self.j, self.w - 1 - self.i, self.h - 1 - self.j)


def shade(px, color, grain=0.07, bevel=True, seed=0):
    c = color * (1.0 + (vnoise(px.p, 3.0, seed) - 0.5) * grain * 2.6 + (noise(*[math.floor(v * 3) for v in px.p], seed) - 0.5) * grain)
    if px.side:
        c = c * (1.10 - 0.22 * px.v)
    if bevel and px.w > 3 and px.h > 3:
        if px.j == 0:
            c = c * 1.22
        elif px.edge == 0:
            c = c * 0.70
    return c


# --- материалы: функция Px -> (rgb, alpha, glow_rgb|None) --------------------

def solid(color, grain=0.07, seed=0):
    base = rgb(color)
    return lambda px: (shade(px, base, grain, seed=seed), 255, None)


def metal(color, seed=1):
    base = rgb(color)

    def f(px):
        c = shade(px, base, 0.05, seed=seed)
        band = math.sin((px.p[0] + px.p[1] * 1.3 + px.p[2]) * 0.55)
        c = c * (1.0 + 0.20 * max(0.0, band) ** 4)
        if px.w > 5 and px.h > 5 and px.edge == 2:
            c = c * 0.80
        return c, 255, None
    return f


def trimmed(inner, trim, width=2):
    """Окантовка по краю каждой грани."""
    t = metal(trim)

    def f(px):
        if px.w > 2 * width + 1 and px.h > 2 * width + 1 and px.edge < width:
            return t(px)
        return inner(px)
    return f


def jade(color, vein, moss=None, cracks=True, seed=3):
    base, vc = rgb(color), rgb(vein)

    def f(px):
        c = shade(px, base, 0.05, seed=seed)
        v = abs(vnoise(px.p, 6.0, seed + 1) - 0.5)
        if v < 0.035:
            c = c * 0.35 + vc * 0.65
        elif v < 0.075:
            c = c * 0.75 + vc * 0.25
        if cracks and abs(vnoise(px.p, 4.0, seed + 7) - 0.5) < 0.022 and vnoise(px.p, 9.0, seed + 8) > 0.56:
            c = c * 0.50
        if moss and px.side and vnoise(px.p, 3.0, seed + 11) - (1 - px.v) * 0.25 > 0.62:
            c = shade(px, rgb(moss), 0.20, False, seed + 12)
        return c, 255, None
    return f


def lamellar(color, lace, rim, seed=5):
    """Пластинчатый доспех: ряды чешуек со шнуровкой."""
    base, lc, rc = rgb(color), rgb(lace), rgb(rim)

    def f(px):
        row, y = divmod(px.j, 5)
        x = (px.i + (row % 2) * 2) % 4
        c = shade(px, base, 0.06, False, seed)
        if y == 0:
            c = c * 1.30
        elif y == 4:
            c = rc.copy() if x != 0 else rc * 0.6
        elif x == 0:
            c = c * 0.62
        elif x == 2 and y == 2:
            c = lc.copy()
        return c, 255, None
    return f


def cloth(color, trim=None, ragged=0.0, emblem=None, seed=9):
    """Ткань со складками; ragged > 0 — рваный прозрачный низ."""
    base = rgb(color)

    def f(px):
        c = shade(px, base, 0.08, False, seed)
        c = c * (1.0 + 0.16 * math.sin(px.i * 0.9 + vnoise(px.p, 7.0, seed) * 3.0))
        alpha, glow = 255, None
        if trim is not None:
            tc = rgb(trim)
            border = min(px.i, px.w - 1 - px.i)
            if border in (1, 2) or px.h - 1 - px.j in (2, 3):
                c = shade(px, tc, 0.05, False, seed + 1)
            elif border == 4:
                c = c * 0.6 + tc * 0.4
        if emblem is not None and px.face in ("north", "south"):
            dx, dy = px.i - (px.w - 1) / 2.0, px.j - px.h * 0.40
            d = abs(dx) + abs(dy) * 0.8
            if 3.0 <= d < 4.3 or d < 1.3:
                c = rgb(emblem)
                glow = rgb(emblem) * 0.8
        if ragged > 0:
            col = noise(math.floor(px.p[0] * 0.9), math.floor(px.p[2] * 0.9), 0, seed + 3)
            jag = col * ragged * px.h + ((px.i % 3) == 1) * 2
            if px.j > px.h - 1 - jag:
                alpha = 0
            elif px.v > 0.55 and vnoise(px.p, 2.4, seed + 4) > 0.73:
                alpha = 0
        return c, alpha, glow
    return f


def runes(inner, color, density=0.5, seed=13):
    """Светящиеся руны поверх материала (только на крупных боковых гранях)."""
    rc = rgb(color)

    def f(px):
        c, a, g = inner(px)
        if px.side and px.w >= 8 and px.h >= 8 and 2 <= px.i < px.w - 2 and 2 <= px.j < px.h - 2:
            cx, cy = (px.i - 2) // 4, (px.j - 2) // 6
            x, y = (px.i - 2) % 4, (px.j - 2) % 6
            if x < 3 and y < 5 and noise(cx, cy, len(px.face), seed) < density and noise(x, y, cx * 7 + cy, seed + 1) < 0.55:
                return rc, a, rc * 0.9
        return c, a, g
    return f


def gem(color, seed=15):
    base = rgb(color)

    def f(px):
        d = math.hypot(px.u - 0.38, px.v - 0.35)
        c = base * (1.45 - d * 0.95) + (noise(px.i, px.j, len(px.face), seed) - 0.5) * 22
        if d < 0.16:
            c = c * 0.4 + 255 * 0.6
        return c, 255, c * 0.85
    return f


def crystal(color, core, seed=17):
    base, cc = rgb(color), rgb(core)

    def f(px):
        t = abs(px.u - 0.5) * 2
        c = cc * (1 - t) + base * t
        c = c * (0.85 + 0.35 * vnoise(px.p, 2.5, seed))
        glow = c * 0.8 if t < 0.45 else c * 0.25
        return c, 255, glow
    return f


def blade(steel, core):
    """Клинок-плоскость: заострённый конец и светящаяся жила."""
    sc, cc = rgb(steel), rgb(core)

    def f(px):
        if px.face in ("north", "south"):
            x = px.p[0]
            half = px.w / 2.0
            off = abs(px.i - (px.w - 1) / 2.0)
            tip = min(1.0, px.j / (px.w * 1.3))
            if off > half * tip + 0.2:
                return sc, 0, None
            if off < 1.0 and px.j > px.w:
                glow = cc if (px.j % 7) != 0 else cc * 0.4
                return glow, 255, glow
            c = sc * (1.28 if off > half * tip - 1.2 else 0.86 + 0.14 * (x > 0))
            return c + (noise(px.i, px.j // 3, 0, 21) - 0.5) * 16, 255, None
        return sc * 0.8, 255 if px.v > 0.08 else 0, None
    return f


def petal(outer, inner, tip, vein):
    """Лепесток лотоса на плоскости: заострённая форма с градиентом."""
    oc, ic, tc, vc = rgb(outer), rgb(inner), rgb(tip), rgb(vein)

    def f(px):
        if px.face not in ("north", "south"):
            return oc, 0, None
        v = px.v  # 0 — кончик, 1 — основание
        half = math.sin(min(1.0, v * 0.86 + 0.02) * math.pi) ** 0.75 * px.w / 2.0
        off = abs(px.i - (px.w - 1) / 2.0)
        if off > half:
            return oc, 0, None
        c = ic * v + oc * (1 - v)
        if v < 0.30:
            c = c * (v / 0.30) + tc * (1 - v / 0.30)
        glow = None
        if off > half - 1.2:
            c = tc.copy()
            glow = tc * 0.45
        elif off < 0.8 and v > 0.3:
            c = vc.copy()
            glow = vc * 0.5
        return c * (0.94 + 0.12 * vnoise(px.p, 3.0, 23)), 255, glow
    return f


def face(base_material, eye, mouth=None, closed=False):
    """Лицо на передней грани: брови, глаза (светятся), нос и рот."""
    ec = rgb(eye)

    def f(px):
        c, a, g = base_material(px)
        if px.face != "north":
            return c, a, g
        x = px.i - (px.w - 1) / 2.0
        ax, j, h = abs(x), px.j, px.h
        ey = int(h * 0.50)
        if 1.5 <= ax <= 5.5 and j == ey - 2 - (ax > 4):
            return c * 0.45, a, None
        if 2.0 <= ax <= 4.8 and ey <= j <= ey + (0 if closed else 1):
            return ec, a, ec
        if 1.5 <= ax <= 5.5 and j in (ey - 1, ey + (1 if closed else 2)):
            return c * 0.62, a, None
        if ax < 1.0 and ey + 1 <= j <= ey + 4:
            return c * 1.14, a, None
        if ax < 2.0 and j == ey + 5:
            return c * 0.66, a, None
        if mouth is not None and ax <= 3.0 and j == ey + 7:
            return rgb(mouth), a, None
        return c, a, g
    return f


def hollow(rim, eye):
    """Пустой капюшон: тьма и два горящих глаза."""
    ec, rimc = rgb(eye), rgb(rim)

    def f(px):
        if px.face != "north":
            return shade(px, rimc, 0.1), 255, None
        x = abs(px.i - (px.w - 1) / 2.0)
        ey = int(px.h * 0.46)
        if 2.0 <= x <= 4.6 and px.j == ey + int((x - 2) < 1.2):
            return ec, 255, ec
        if 2.6 <= x <= 3.8 and px.j == ey - 1:
            return ec * 0.55, 255, ec * 0.6
        fall = max(0.0, 1 - px.edge / 3.0)
        return rimc * (0.10 + 0.5 * fall), 255, None
    return f


# --- геометрия ---------------------------------------------------------------

class Part:
    def __init__(self, name, parent, pivot, rot=(0, 0, 0)):
        self.name, self.parent, self.pivot, self.rot = name, parent, pivot, rot
        self.boxes = []

    def box(self, x, y, z, w, h, d, mat):
        self.boxes.append(dict(o=[v * DETAIL for v in (x, y, z)], s=[int(round(v * DETAIL)) for v in (w, h, d)], mat=mat))
        return self


class Model:
    def __init__(self, key, scale):
        self.key, self.scale, self.parts = key, scale, []

    def part(self, name, parent, pivot, rot=(0, 0, 0)):
        p = Part(name, parent, [v * DETAIL for v in pivot], rot)
        assert name not in [q.name for q in self.parts], name
        self.parts.append(p)
        return p


def skeleton(m, arm_x=8, leg_x=3, hip=11, shoulder=-3):
    body = m.part("body", None, (0, hip, 0))
    head = m.part("head", None, (0, shoulder - 2, 0))
    la = m.part("leftArm", None, (arm_x, shoulder, 0))
    ra = m.part("rightArm", None, (-arm_x, shoulder, 0))
    ll = m.part("leftLeg", None, (leg_x, hip, 0))
    rl = m.part("rightLeg", None, (-leg_x, hip, 0))
    return body, head, la, ra, ll, rl


def jade_guardian():
    m = Model("jade", 1.08)
    stone = jade("cfe6d2", "5fa57f", "4d7a3c")
    pale = jade("e9f2e2", "8fc4a0", None, cracks=False)
    deep = jade("3f8f6c", "a9e0bd", "55803a", seed=31)
    gold = metal("d2ae52")
    robe = cloth("e7efe4", "c9a54c", emblem="6dffb0")
    skirt = cloth("2f7d5c", "d2ae52")
    pet = petal("7fd9ac", "f2fbf0", "ffb8cf", "d2ae52")
    pet2 = petal("2f9a70", "bfeed2", "8dffc4", "d2ae52")

    body, head, la, ra, ll, rl = skeleton(m, arm_x=8, leg_x=3)
    body.box(-5.5, -14, -3, 11, 8, 6, trimmed(stone, "c9a54c", 1))
    body.box(-4.5, -6, -2.5, 9, 6, 5, stone)
    body.box(-6, -1.5, -3.5, 12, 2.5, 7, trimmed(deep, "d2ae52"))
    body.box(-6, -14.5, -3.5, 12, 2, 7, gold)
    body.box(-2, -12, -4, 4, 4, 1, trimmed(gem("5dffae"), "d2ae52"))
    body.box(-3.5, -8, -3.5, 7, 1, 1, gold)
    m.part("tabardFront", "body", (0, 0.5, -3.6)).box(-3, 0, 0, 6, 11.5, 0, robe)
    m.part("tabardBack", "body", (0, 0.5, 3.6)).box(-4, 0, 0, 8, 12, 0, skirt)
    m.part("sashLeft", "body", (4.4, 0.5, -3.4), (0, 0, -6)).box(-1.5, 0, 0, 3, 9, 0, skirt)
    m.part("sashRight", "body", (-4.4, 0.5, -3.4), (0, 0, 6)).box(-1.5, 0, 0, 3, 9, 0, skirt)

    head.box(-4, -7, -4, 8, 8, 8, face(pale, "7dffc0", "b98a86", closed=True))
    head.box(-4.5, -7.5, -4.5, 9, 2, 9, gold)
    head.box(-2, -10, -2, 4, 3, 4, deep)
    head.box(-1, -12, -1, 2, 2, 2, gem("ff9ec0"))
    head.box(-0.5, -6, -4.5, 1, 1.5, 0.5, gem("ff7aa8"))
    for name, x, z, ry in (("crownFront", 0, -4.6, 0), ("crownBack", 0, 4.6, 0)):
        m.part(name, "head", (x, -7, z), (8 if z > 0 else -8, ry, 0)).box(-2.5, -5.5, 0, 5, 6, 0, pet)
    for side, sx in (("Left", 1), ("Right", -1)):
        m.part("crown" + side, "head", (sx * 3.6, -7, -4.4), (-6, 0, sx * 24)).box(-2, -4.5, 0, 4, 5, 0, pet)
        m.part("crownSide" + side, "head", (sx * 4.7, -7, 0), (0, 90, sx * 16)).box(-2.5, -5, 0, 5, 5.5, 0, pet)
        m.part("ribbon" + side, "head", (sx * 4.6, -5.5, 1), (0, 0, -sx * 5)).box(-1, 0, 0, 2, 13, 0, cloth("9fe3c0", "d2ae52"))

    for arm, sx, tag in ((la, 1, "Left"), (ra, -1, "Right")):
        arm.box(-2, -1.5, -2, 4, 8, 4, stone)
        arm.box(-2.5, 4.5, -2.5, 5, 6, 5, trimmed(deep, "d2ae52", 1))
        arm.box(-2, 10.5, -2, 4, 3, 4, pale)
        arm.box(-2.5, -3, -3, 5, 4, 6, trimmed(stone, "d2ae52", 1))
        for k, (rz, ln, y) in enumerate(((112, 8.5, -2.5), (138, 8, -1), (68, 7, -3))):
            m.part("pauldron%s%d" % (tag, k), arm.name, (sx * 1.0, y, 0), (0, 0, sx * rz)).box(-3, -ln, -2.6 - k * 0.2, 6, ln, 0, pet2 if k == 1 else pet)
            m.part("pauldronBack%s%d" % (tag, k), arm.name, (sx * 1.0, y, 0), (0, 0, sx * rz)).box(-3, -ln, 2.6 + k * 0.2, 6, ln, 0, pet2 if k == 1 else pet)

    for leg in (ll, rl):
        leg.box(-2.5, 0, -2.5, 5, 7, 5, skirt)
        leg.box(-2.5, 7, -2.5, 5, 4, 5, stone)
        leg.box(-3, 10.5, -3.5, 6, 2.5, 6.5, trimmed(deep, "d2ae52", 1))
        leg.box(-3, 6, -3, 6, 1.5, 6, gold)

    # Лотосовый ореол за спиной: девять лепестков веером.
    m.part("halo", "body", (0, -10, 5.2)).box(-3, -3, 0, 6, 6, 1, trimmed(gem("8dffc4"), "d2ae52"))
    for k in range(9):
        ang = (k - 4) * 34
        ln = 17 if k % 2 == 0 else 14
        m.part("petal%d" % k, "halo", (0, 0, 0.2 + (k % 2) * 0.7), (0, 0, ang)).box(-3.5, -ln - 2.5, 0, 7, ln, 0, pet if k % 2 == 0 else pet2)
    m.part("pearl", None, (13.5, 2, -5)).box(-1.5, -1.5, -1.5, 3, 3, 3, gem("c8ffe4"))
    return m


def thunder_guardian():
    m = Model("thunder", 1.16)
    iron = lamellar("3b3550", "c9a2ff", "c59a3e")
    plate = trimmed(metal("4a3e6b"), "d9ab45")
    dark = metal("2a2636")
    gold = metal("dcae44")
    skin = solid("5b6fb0", 0.09)
    red = cloth("4c2a78", "d9ab45", emblem="ffe86b")
    fur = lambda px: (shade(px, rgb("e6e1f2"), 0.10, False) * (0.72 + 0.4 * noise(px.i, px.j // 3, len(px.face), 41)), 255, None)
    bolt = gem("ffe25a")
    drum = trimmed(solid("8a2f3c", 0.10), "dcae44", 2)

    def drumhead(px):
        dx, dy = px.u - 0.5, px.v - 0.5
        r = math.hypot(dx, dy)
        if r > 0.52:
            return rgb("dcae44"), 0, None
        if r > 0.40:
            return shade(px, rgb("dcae44"), 0.08, False), 255, None
        a = math.atan2(dy, dx)
        swirl = math.sin(a * 3 + r * 22)
        if swirl > 0.55 and r > 0.05:
            return rgb("ffe25a"), 255, rgb("ffe25a") * 0.9
        return shade(px, rgb("e8d9b4"), 0.06, False), 255, None

    body, head, la, ra, ll, rl = skeleton(m, arm_x=11, leg_x=4, hip=12, shoulder=-3)
    body.box(-8, -15, -4.5, 16, 9, 9, runes(plate, "b98cff", 0.18))
    body.box(-6, -6, -3.5, 12, 6, 7, iron)
    body.box(-7, -2, -4, 14, 3, 8, trimmed(dark, "dcae44"))
    body.box(-2.5, -2.5, -5, 5, 4, 1, trimmed(bolt, "dcae44", 2))
    body.box(-3.5, -13, -5.5, 7, 6, 1, trimmed(dark, "dcae44", 2))
    body.box(-1.5, -11.5, -6, 3, 3, 0.5, bolt)
    body.box(-8.5, -16, -5, 17, 2.5, 10, fur)
    m.part("tabardFront", "body", (0, 1, -4.2)).box(-3.5, 0, 0, 7, 10.5, 0, red)
    m.part("tabardBack", "body", (0, 1, 4.2)).box(-6, 0, 0, 12, 11, 0, red)
    m.part("hipLeft", "body", (7, 0, 0), (0, 0, -14)).box(-1, 0, -4, 2.5, 7, 8, iron)
    m.part("hipRight", "body", (-7, 0, 0), (0, 0, 14)).box(-1.5, 0, -4, 2.5, 7, 8, iron)

    head.box(-4, -7, -4, 8, 8, 8, face(skin, "fff27a", "2b2350"))
    head.box(-4.5, -8.5, -4.5, 9, 3, 9, plate)
    head.box(-4.8, -6, -1, 9.6, 6, 5.5, dark)
    head.box(-1.5, -10.5, -5, 3, 4, 1, trimmed(bolt, "dcae44", 1))
    m.part("beard", "head", (0, -0.5, -4.4)).box(-4, 0, 0, 8, 7, 0, cloth("e8e4ff", None, 0.55, seed=43))
    m.part("browLeft", "head", (2.6, -4.6, -4.4), (0, 0, -18)).box(-2, -1, -0.5, 4, 1.5, 0.5, fur)
    m.part("browRight", "head", (-2.6, -4.6, -4.4), (0, 0, 18)).box(-2, -1, -0.5, 4, 1.5, 0.5, fur)
    for tag, sx in (("Left", 1), ("Right", -1)):
        horn = m.part("horn" + tag, "head", (sx * 3.5, -7.5, 0), (0, 0, sx * 48))
        horn.box(-1.5, -6, -1.5, 3, 6, 3, gold)
        tip = m.part("hornTip" + tag, "horn" + tag, (0, -5.5, 0), (0, 0, -sx * 38))
        tip.box(-1, -6, -1, 2, 6, 2, gold)
        tip.box(-0.5, -8, -0.5, 1, 2, 1, bolt)
        m.part("tine" + tag, "horn" + tag, (0, -3, 0), (0, 0, sx * 52)).box(-0.5, -4.5, -0.5, 1, 4.5, 1, gold)

    for arm, sx, tag in ((la, 1, "Left"), (ra, -1, "Right")):
        arm.box(-2.5, -1, -2.5, 5, 8, 5, skin)
        arm.box(-3, 5, -3, 6, 7, 6, runes(trimmed(dark, "dcae44"), "c79bff", 0.35))
        arm.box(-2.5, 12, -2.5, 5, 3.5, 5, skin)
        x0 = -3.5 if sx > 0 else -5.5
        arm.box(x0, -4.5, -4.5, 9, 4, 9, plate)
        arm.box(x0 + 1, -6, -3.5, 7, 1.5, 7, fur)
        arm.box(x0 + 0.5, -0.5, -4, 8, 2, 8, iron)
        for k in range(3):
            m.part("spike%s%d" % (tag, k), arm.name, (sx * (0.5 + k * 1.9), -5.5, 0), (0, 0, sx * (16 + k * 20))).box(-0.5, -5 + k * 0.5, -0.5, 1, 5 - k * 0.5, 1, gold)

    for leg in (ll, rl):
        leg.box(-3, 0, -3, 6, 5, 6, red)
        leg.box(-3.5, 4.5, -3.5, 7, 4, 7, iron)
        leg.box(-3, 8.5, -3, 6, 1.5, 6, gold)
        leg.box(-3.5, 9.5, -4.5, 7, 2.5, 8, trimmed(dark, "dcae44"))

    # Боевой молот в правой руке.
    hm = m.part("hammer", "rightArm", (0, 13.5, 0), (125, 0, 0))
    hm.box(-1, -16, -1, 2, 21, 2, solid("4a2c25", 0.12))
    hm.box(-1.5, 4, -1.5, 3, 2, 3, gold)
    hm.box(-5, -21, -3.5, 10, 7, 7, runes(trimmed(metal("5a4a80"), "dcae44"), "ffe25a", 0.45))
    hm.box(-6, -20, -2.5, 1, 5, 5, bolt)
    hm.box(5, -20, -2.5, 1, 5, 5, bolt)

    # Кольцо громовых барабанов за спиной (как у Лэй-гуна).
    m.part("drums", "body", (0, -13, 7.5))
    for k in range(8):
        a = math.radians(k * 45)
        x, y = math.sin(a) * 17, -math.cos(a) * 17
        d = m.part("drum%d" % k, "drums", (x, y, 0))
        d.box(-3.5, -3.5, -1.5, 7, 7, 3, drum)
        d.box(-3.5, -3.5, -1.8, 7, 7, 0, drumhead)
        d.box(-3.5, -3.5, 1.8, 7, 7, 0, drumhead)
        link = m.part("link%d" % k, "drums", (0, 0, 0), (0, 0, k * 45 + 22.5))
        link.box(-4, -16.5, -0.5, 8, 1, 1, gold)
        link.box(-0.5, -18, -0.5, 1, 1.5, 1, bolt)
    return m


def void_guardian():
    m = Model("void", 1.10)
    robe = cloth("1d1530", "6c3fb0", seed=51)
    rag = cloth("160f26", "55318f", ragged=0.45, seed=52)
    rag2 = cloth("241a3c", None, ragged=0.65, seed=53)
    armor = runes(trimmed(metal("2b2244"), "7a4fc4", 1), "d58cff", 0.30, seed=55)
    bone = solid("9d92b8", 0.12, seed=57)
    shard = crystal("5a1f9e", "eeb8ff")

    body, head, la, ra, ll, rl = skeleton(m, arm_x=7.5, leg_x=2, hip=9, shoulder=-6)
    body.box(-5, -15.5, -2.5, 10, 8, 5, armor)
    body.box(-3.5, -7.5, -2, 7, 5, 4, robe)
    body.box(-4.5, -2.5, -2.5, 9, 3, 5, armor)
    body.box(-1.5, -12.5, -3.2, 3, 3, 0.5, gem("e07bff"))
    body.box(-6.5, -16.5, -3.5, 13, 3, 7, trimmed(robe, "7a4fc4", 1))
    m.part("skirtFront", "body", (0, 0, -2.7), (-5, 0, 0)).box(-4.5, 0, 0, 9, 14, 0, rag)
    m.part("skirtBack", "body", (0, 0, 2.7), (7, 0, 0)).box(-5.5, 0, 0, 11, 15, 0, rag)
    m.part("skirtLeft", "body", (4.6, 0, 0), (0, 90, -7)).box(-3, 0, 0, 6, 13, 0, rag2)
    m.part("skirtRight", "body", (-4.6, 0, 0), (0, 90, 7)).box(-3, 0, 0, 6, 13, 0, rag2)
    m.part("underFront", "body", (0, 0.5, -1.2), (3, 0, 0)).box(-3.5, 0, 0, 7, 11, 0, rag2)
    m.part("underBack", "body", (0, 0.5, 1.2), (-2, 0, 0)).box(-3.5, 0, 0, 7, 11.5, 0, rag2)
    m.part("cape", "body", (0, -15.5, 3.6), (9, 0, 0)).box(-7, 0, 0, 14, 27, 0, cloth("130d22", "4c2a86", ragged=0.32, emblem="b45cff", seed=58))
    m.part("collarLeft", "body", (5, -16, 1), (0, 0, 32)).box(-1.5, -8, -0.5, 3, 9, 1, trimmed(robe, "7a4fc4", 1))
    m.part("collarRight", "body", (-5, -16, 1), (0, 0, -32)).box(-1.5, -8, -0.5, 3, 9, 1, trimmed(robe, "7a4fc4", 1))

    # Капюшон: внутри только тьма и глаза.
    head.box(-3.5, -6.5, -3, 7, 7.5, 6, hollow("241a3c", "e6a2ff"))
    head.box(-4.5, -8, -4, 9, 1.5, 8.5, trimmed(robe, "7a4fc4", 1))
    head.box(-4.5, -6.5, -4, 1, 8, 8, robe)
    head.box(3.5, -6.5, -4, 1, 8, 8, robe)
    head.box(-3.5, -6.5, 3, 7, 8, 1.5, robe)
    head.box(-3, -9.5, -1, 6, 1.5, 5, robe)
    head.box(-2, -10.5, 1.5, 4, 1.5, 4, robe)
    m.part("veil", "head", (0, -5, 4.6), (16, 0, 0)).box(-4, 0, 0, 8, 13, 0, rag)

    for arm, sx, tag in ((la, 1, "Left"), (ra, -1, "Right")):
        arm.box(-1.5, -1, -1.5, 3, 9, 3, robe)
        arm.box(-2, 7, -2, 4, 7, 4, armor)
        arm.box(-1.5, 14, -1.5, 3, 2.5, 3, bone)
        for k, x in enumerate((-1.4, -0.3, 0.8)):
            m.part("claw%s%d" % (tag, k), arm.name, (x + 0.3, 16.3, -0.8), (-14, 0, (1 - k) * 9)).box(-0.3, 0, -0.3, 0.5, 4, 0.5, bone)
        m.part("sleeve" + tag, arm.name, (sx * 2.1, 6, 0), (0, 90, 0)).box(-3, 0, 0, 6, 12, 0, rag)
        for nm, pv, rt, ln in (("shoulderShard", (sx * 1.5, -2, 0), (0, 45, sx * 34), 6),
                               ("shoulderShardB", (sx * 2.8, -1, 1), (-18, 45, sx * 64), 4)):
            c = m.part(nm + tag, arm.name, pv, rt)
            c.box(-1, -ln, -1, 2, ln, 2, shard)
            c.box(-0.5, -ln - 2.5, -0.5, 1, 2.5, 1, shard)

    # Разбитый нимб из обсидиана: часть сегментов выбита.
    m.part("halo", "head", (0, -3.5, 5.5))
    for k in range(16):
        if k in (6, 7, 11):
            continue
        ring = m.part("ring%d" % k, "halo", (0, 0, 0), (0, 0, k * 22.5))
        ring.box(-2.2, -11.5, -0.5, 4.4, 1.5, 1, armor)
        if k % 4 == 0:
            ring.box(-0.5, -16, -0.5, 1, 4.5, 1, shard)
    m.part("orbit", None, (0, -1, 0))
    for k in range(6):
        a = math.radians(k * 60 + 30)
        s = m.part("orbitShard%d" % k, "orbit", (math.sin(a) * 13, (k % 3 - 1) * 4, math.cos(a) * 13), (10 * (k % 3 - 1), 45, 14 * (1 if k % 2 else -1)))
        h = 6 if k % 2 == 0 else 4
        s.box(-1, -h / 2.0, -1, 2, h, 2, shard)
        s.box(-0.5, -h / 2.0 - 2, -0.5, 1, 2, 1, shard)
        s.box(-0.5, h / 2.0, -0.5, 1, 2, 1, shard)
    return m


def sword_guardian():
    m = Model("sword", 1.10)
    scale = lamellar("2560b8", "e8f4ff", "c4d2e0")
    plate = trimmed(metal("2f6fc9"), "d5e2ee", 1)
    silver = metal("cbd8e6")
    navy = solid("16284e", 0.08, seed=61)
    cloak = cloth("1c3f86", "cbd8e6", ragged=0.20, emblem="8fe6ff", seed=62)
    white = cloth("dfe9f5", "3b7bd1", seed=63)
    sw = blade("b9d4ee", "7ee7ff")
    skin = solid("c9b9a8", 0.06)

    body, head, la, ra, ll, rl = skeleton(m, arm_x=8, leg_x=3, hip=11, shoulder=-3)
    body.box(-5.5, -14.5, -3, 11, 8, 6, scale)
    body.box(-4.5, -6.5, -2.5, 9, 6, 5, navy)
    body.box(-5.5, -1.5, -3, 11, 2.5, 6, trimmed(silver, "3b7bd1"))
    body.box(-3.5, -13.5, -3.7, 7, 5, 1, plate)
    body.box(-1.5, -12.5, -4.2, 3, 3, 0.5, gem("8fe6ff"))
    body.box(-6, -15.5, -3.5, 12, 2, 7, silver)
    body.box(-4, -5.5, -3, 8, 3.5, 0.5, scale)
    m.part("tabardFront", "body", (0, 1, -3.2)).box(-2.5, 0, 0, 5, 11, 0, white)
    for tag, sx in (("Left", 1), ("Right", -1)):
        m.part("fauld" + tag, "body", (sx * 3.8, 0, -3.3), (-4, 0, -sx * 8)).box(-2.5, 0, 0, 5, 8, 0.5, scale)
        m.part("hip" + tag, "body", (sx * 5.6, 0, 0), (0, 0, -sx * 14)).box(-1, 0, -3.5, 2, 8, 7, scale)
        m.part("fauldBack" + tag, "body", (sx * 3.0, 0, 3.2), (5, 0, -sx * 6)).box(-2.5, 0, 0, 5, 8, 0.5, scale)
    m.part("cape", "body", (0, -14.5, 3.8), (8, 0, 0)).box(-6, 0, 0, 12, 25, 0, cloak)

    head.box(-4, -7, -4, 8, 8, 8, face(skin, "9ff0ff", "8a5a56"))
    head.box(-4.5, -8.5, -4.5, 9, 3.5, 9, plate)
    head.box(-4.5, -5, -0.5, 1, 6, 5, scale)
    head.box(3.5, -5, -0.5, 1, 6, 5, scale)
    head.box(-4, -5, 3.8, 8, 6.5, 1, scale)
    head.box(-4.2, -2, -4.6, 8.4, 3, 1, trimmed(navy_mask(), "cbd8e6", 1))
    head.box(-2, -10.5, -2, 4, 2, 4, silver)
    head.box(-1, -13, -1, 2, 2.5, 2, gem("8fe6ff"))
    head.box(-0.5, -9, -5, 1, 3, 0.5, silver)
    for tag, sx in (("Left", 1), ("Right", -1)):
        m.part("wing" + tag, "head", (sx * 4.4, -6.5, -1), (-18, 0, sx * 46)).box(-1, -8, -0.5, 2, 8, 1, silver)
        m.part("wingB" + tag, "head", (sx * 4.4, -5.5, 0), (-26, 0, sx * 72)).box(-0.5, -6, -0.5, 1.5, 6, 1, silver)
    m.part("plume", "head", (0, -12, 0.5), (34, 0, 0)).box(-1.5, 0, 0, 3, 15, 0, cloth("e9f6ff", None, 0.45, seed=64))

    for arm, sx, tag in ((la, 1, "Left"), (ra, -1, "Right")):
        arm.box(-2, -1.5, -2, 4, 8, 4, navy)
        arm.box(-2.5, 5, -2.5, 5, 6, 5, trimmed(plate, "d5e2ee", 1))
        arm.box(-2, 11, -2, 4, 3, 4, navy)
        x0 = -2.5 if sx > 0 else -4.5
        arm.box(x0, -4, -4, 7, 3, 8, plate)
        for k in range(3):
            m.part("tier%s%d" % (tag, k), arm.name, (sx * (2.0 + k * 1.0), -1.5 + k * 2.0, 0), (0, 0, -sx * (18 + k * 6))).box(-2.5, 0, -4 + k * 0.3, 5, 2.5, 8 - k * 0.6, scale)
        m.part("fin" + tag, arm.name, (sx * 3.2, -3.8, 0), (0, 0, sx * 56)).box(-0.5, -6, -2, 1, 6.5, 4, silver)

    for leg in (ll, rl):
        leg.box(-2.5, 0, -2.5, 5, 6, 5, navy)
        leg.box(-2.8, 5.5, -2.8, 5.6, 5.5, 5.6, plate)
        leg.box(-2, 4.5, -3.5, 4, 3, 1, silver)
        leg.box(-3, 10.5, -4, 6, 2.5, 7, trimmed(navy, "cbd8e6", 1))

    # Великий меч в правой руке.
    g = m.part("greatsword", "rightArm", (0, 12.5, 0), (-60, 0, 0))
    g.box(-0.5, -4, -0.5, 1, 8, 1, navy)
    g.box(-1, -5.5, -1, 2, 1.5, 2, gem("8fe6ff"))
    g.box(-4.5, 4, -1, 9, 2, 2, trimmed(silver, "3b7bd1", 1))
    g.box(-1.5, 3.5, -1.5, 3, 3, 3, gem("8fe6ff"))
    m.part("greatBlade", "greatsword", (0, 6, 0), (180, 0, 0)).box(-2.5, -24, 0, 5, 24, 0, sw)

    # Веер из семи летающих мечей за спиной.
    m.part("fan", "body", (0, -11, 7))
    for k in range(7):
        ang = (k - 3) * 36
        s = m.part("flying%d" % k, "fan", (0, 0, (k % 2) * 0.8), (0, 0, ang))
        ln = 17 if k % 2 == 1 else 19
        s.box(-2, -ln - 8, 0, 4, ln, 0, sw)
        s.box(-2.5, -8, -0.5, 5, 1.2, 1, silver)
        s.box(-0.5, -7, -0.5, 1, 4, 1, navy)
        s.box(-1, -3.2, -1, 2, 1.5, 2, gem("8fe6ff"))
    return m


def navy_mask():
    base = rgb("1b2f57")

    def f(px):
        c = shade(px, base, 0.06)
        if px.face == "north" and px.j >= 2 and px.i % 3 == 0:
            c = rgb("aebfd4")
        return c, 255, None
    return f


MODELS = [jade_guardian, thunder_guardian, void_guardian, sword_guardian]


# --- развёртка и текстуры ----------------------------------------------------

def faces(o, s):
    """Грани в том же порядке вершин и UV, что и ModelBox в Minecraft 1.16.5 (u,v без смещения)."""
    (x, y, z), (w, h, d) = o, s
    X, Y, Z = x + w, y + h, z + d
    v7, v, v1, v2 = (x, y, z), (X, y, z), (X, Y, z), (x, Y, z)
    v3, v4, v5, v6 = (x, y, Z), (X, y, Z), (X, Y, Z), (x, Y, Z)
    a, b, c, e, f, g = 0, d, d + w, d + w + w, d + w + d, d + w + d + w
    quads = [("down", [v4, v3, v7, v], (b, 0, c, d)), ("up", [v1, v2, v6, v5], (c, d, e, 0)),
             ("west", [v7, v3, v6, v2], (a, d, b, d + h)), ("north", [v, v7, v2, v1], (b, d, c, d + h)),
             ("east", [v4, v, v1, v5], (c, d, f, d + h)), ("south", [v3, v4, v5, v6], (f, d, g, d + h))]
    for name, vs, (u1, t1, u2, t2) in quads:
        yield name, vs, [(u2, t1), (u1, t1), (u1, t2), (u2, t2)]


def pack(model):
    boxes = [b for p in model.parts for b in p.boxes]
    order = sorted(boxes, key=lambda b: (-(b["s"][1] + b["s"][2]), -(b["s"][0] + b["s"][2])))
    x = y = row = 0
    for b in order:
        w, h, d = b["s"]
        bw, bh = 2 * (w + d), h + d
        if x + bw > TEX_W:
            x, y, row = 0, y + row + 1, 0
        b["uv"] = (x, y)
        x += bw + 1
        row = max(row, bh)
    need = y + row
    model.tex_h = 64
    while model.tex_h < need:
        model.tex_h *= 2


def paint(model):
    pack(model)
    tex = np.zeros((model.tex_h, TEX_W, 4), np.uint8)
    glow = np.zeros((model.tex_h, TEX_W, 3), np.uint8)
    for part in model.parts:
        for b in part.boxes:
            u0, v0 = b["uv"]
            for name, vs, uvs in faces(b["o"], b["s"]):
                pts = np.array(vs, float)
                (ua, va), (ub, vb) = uvs[1], uvs[3]
                w, h = int(abs(ub - ua)), int(abs(vb - va))
                if w == 0 or h == 0:
                    continue
                du = pts[0] - pts[1]  # вдоль u (от uvs[1] к uvs[0])
                dv = pts[2] - pts[1]  # вдоль v
                flip = vb < va
                for j in range(h):
                    for i in range(w):
                        fu, fv = (i + 0.5) / w, (j + 0.5) / h
                        p = pts[1] + du * fu + dv * ((1 - fv) if flip else fv)
                        px = Px(name, i, j, w, h, tuple(float(q) for q in p))
                        c, a, g = b["mat"](px)
                        tx, ty = int(u0 + min(ua, ub)) + i, int(v0 + min(va, vb)) + j
                        tex[ty, tx] = list(np.clip(c, 0, 255).astype(np.uint8)) + [a]
                        if g is not None and a:
                            glow[ty, tx] = np.clip(g, 0, 255).astype(np.uint8)
    model.tex, model.glow = tex, glow


# --- Java --------------------------------------------------------------------

def jf(v):
    return ("%.4f" % v).rstrip("0").rstrip(".") + "F"


def write_java(models):
    out = ["package ru.pathofimmortality.client.model;", "",
           "/** Сгенерировано tools/build_guardians.py — не редактировать вручную. */",
           "final class GuardianGeometry {", "    private GuardianGeometry() { }", ""]
    out.append("    static final float[] SCALE = { %s };" % ", ".join(jf(m.scale) for m in models))
    out.append("    static final int[] TEXTURE_HEIGHT = { %s };" % ", ".join(str(m.tex_h) for m in models))
    out.append("    static final int TEXTURE_WIDTH = %d;" % TEX_W)
    out.append("")
    out.append("    static void build(GuardianModel model, int variant) {")
    out.append("        switch (variant) {")
    for i, m in enumerate(models[:-1]):
        out.append("            case %d: %sGuardian(model); break;" % (i, m.key))
    out.append("            default: %sGuardian(model); break;" % models[-1].key)
    out += ["        }", "    }", ""]
    for m in models:
        out.append("    private static void %sGuardian(GuardianModel m) {" % m.key)
        for p in m.parts:
            parent = "null" if p.parent is None else '"%s"' % p.parent
            out.append('        m.part("%s", %s, %s, %s);' % (
                p.name, parent, ", ".join(jf(v) for v in p.pivot), ", ".join(jf(math.radians(v)) for v in p.rot)))
            for b in p.boxes:
                out.append("        m.box(%d, %d, %s, %s);" % (
                    b["uv"][0], b["uv"][1], ", ".join(jf(v) for v in b["o"]), ", ".join(str(v) for v in b["s"])))
        out += ["    }", ""]
    out.append("}")
    with open(JAVA, "w", encoding="utf-8") as f:
        f.write("\n".join(out) + "\n")


# --- превью ------------------------------------------------------------------

def rot_matrix(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mz @ my @ mx


def render(model, yaw, pose=None, size=(560, 660), zoom=7.2, ss=2):
    """Программный растеризатор с теми же трансформациями, что и ModelRenderer."""
    pose = pose or {}
    W, H = size[0] * ss, size[1] * ss
    img = np.zeros((H, W, 3), float)
    img[:] = np.linspace(1, 0, H)[:, None, None] * np.array([14, 16, 22]) + np.array([30, 33, 42])
    depth = np.full((H, W), -1e9)
    world = {}
    k = model.scale / DETAIL
    view = rot_matrix(math.radians(12), 0, 0) @ rot_matrix(0, math.radians(yaw), 0)
    for p in model.parts:
        rx, ry, rz = [math.radians(v) for v in p.rot]
        extra = pose.get(p.name, (0, 0, 0))
        R = rot_matrix(rx + math.radians(extra[0]), ry + math.radians(extra[1]), rz + math.radians(extra[2]))
        t = np.array(p.pivot, float)
        if p.parent:
            PR, pt = world[p.parent]
            world[p.name] = (PR @ R, PR @ t + pt)
        else:
            world[p.name] = (R, t)
    for p in model.parts:
        R, t = world[p.name]
        for b in p.boxes:
            u0, v0 = b["uv"]
            for name, vs, uvs in faces(b["o"], b["s"]):
                pts = []
                for v in vs:
                    q = (R @ np.array(v, float) + t) * k
                    q = np.array([q[0], 24 * model.scale - q[1], -q[2]])
                    q[1] -= 24
                    q = view @ q
                    pts.append(q)
                pts = np.array(pts)
                n = np.cross(pts[1] - pts[0], pts[2] - pts[0])
                if np.linalg.norm(n) < 1e-6:
                    continue
                n = n / np.linalg.norm(n)
                light = 0.55 + 0.45 * abs(n @ np.array([0.35, 0.75, 0.56]))
                scr = np.stack([W / 2 + pts[:, 0] * zoom * ss, H * 0.52 - pts[:, 1] * zoom * ss, pts[:, 2]], 1)
                uv = np.array([(u0 + a, v0 + c) for a, c in uvs], float)
                for tri in ((0, 1, 2), (0, 2, 3)):
                    raster(img, depth, scr[list(tri)], uv[list(tri)], model, light)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize(size, Image.LANCZOS)


def raster(img, depth, s, uv, model, light):
    H, W = depth.shape
    x0, x1 = max(int(s[:, 0].min()), 0), min(int(s[:, 0].max()) + 2, W)
    y0, y1 = max(int(s[:, 1].min()), 0), min(int(s[:, 1].max()) + 2, H)
    if x0 >= x1 or y0 >= y1:
        return
    xs, ys = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
    (ax, ay, _), (bx, by, _), (cx, cy, _) = s
    det = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
    if abs(det) < 1e-9:
        return
    l0 = ((by - cy) * (xs - cx) + (cx - bx) * (ys - cy)) / det
    l1 = ((cy - ay) * (xs - cx) + (ax - cx) * (ys - cy)) / det
    l2 = 1 - l0 - l1
    inside = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
    z = l0 * s[0, 2] + l1 * s[1, 2] + l2 * s[2, 2]
    u = np.clip((l0 * uv[0, 0] + l1 * uv[1, 0] + l2 * uv[2, 0]).astype(int), 0, TEX_W - 1)
    v = np.clip((l0 * uv[0, 1] + l1 * uv[1, 1] + l2 * uv[2, 1]).astype(int), 0, model.tex_h - 1)
    texel = model.tex[v, u]
    dz = depth[y0:y1, x0:x1]
    ok = inside & (texel[:, :, 3] > 0) & (z > dz)
    color = texel[:, :, :3] * light + model.glow[v, u] * 0.55
    img[y0:y1, x0:x1][ok] = color[ok]
    dz[ok] = z[ok]


def preview(models, out):
    os.makedirs(out, exist_ok=True)
    names = ["Нефритовый Лотос", "Небесный Гром", "Хранители Пустоты", "Лазурный Меч"]
    from PIL import ImageFont
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 24)
    for label, yaw in (("front", -24), ("back", 150)):
        sheet = Image.new("RGB", (1120, 1320))
        for i, m in enumerate(models):
            tile = render(m, yaw)
            ImageDraw.Draw(tile).text((280, 632), names[i], font=font, fill=(225, 228, 236), anchor="mm")
            sheet.paste(tile, ((i % 2) * 560, (i // 2) * 660))
        sheet.save(os.path.join(out, "guardians_%s.png" % label))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview")
    args = ap.parse_args()
    models = [f() for f in MODELS]
    for m in models:
        paint(m)
        Image.fromarray(m.tex, "RGBA").save(os.path.join(RES, "guardian_%s.png" % m.key))
        g = np.dstack([m.glow, np.full(m.glow.shape[:2], 255, np.uint8)])
        Image.fromarray(g, "RGBA").save(os.path.join(RES, "guardian_%s_glow.png" % m.key))
        print(m.key, TEX_W, "x", m.tex_h, "parts", len(m.parts), "boxes", sum(len(p.boxes) for p in m.parts))
    write_java(models)
    if args.preview:
        preview(models, args.preview)


if __name__ == "__main__":
    random.seed(1)
    main()
