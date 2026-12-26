#!/usr/bin/env python3
"""Текстуры книги культивации: разворот, значки путей и фигура для меридианов.

Запуск из корня репозитория: python3 tools/build_book.py
Всё рисуется вдвое крупнее экранных размеров, чтобы книга была чёткой.
"""
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = "src/main/resources/assets/pathofimmortality/textures/gui"
BW, BH = 384, 222
S = 2


def noise_layer(w, h, cell, seed):
    rng = np.random.default_rng(seed)
    small = rng.random((h // cell + 2, w // cell + 2))
    img = Image.fromarray((small * 255).astype(np.uint8)).resize(((w // cell + 2) * cell, (h // cell + 2) * cell), Image.BICUBIC)
    return np.asarray(img, float)[:h, :w] / 255.0 - 0.5


def textured(size, color, amounts, seed):
    w, h = size
    a = np.zeros((h, w, 3)) + np.array(color, float)
    for k, (cell, amp) in enumerate(amounts):
        a += noise_layer(w, h, cell, seed + k)[..., None] * amp
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).convert("RGBA")


def rounded_mask(size, radius):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius, fill=255)
    return m


def cloud(d, x, y, s, color, width):
    """Завиток благовещего облака."""
    for dx, r, a0, a1 in ((0, 7, 90, 390), (11, 9, 160, 380), (23, 6, 180, 450)):
        r *= s
        cx = x + dx * s
        d.arc([cx - r, y - r, cx + r, y + r], a0, a1, fill=color, width=width)
    d.line([x - 7 * s, y + 7 * s, x + 29 * s, y + 7 * s], fill=color, width=width)


def mountains(page, seed):
    """Бледная тушевая гора у нижнего края страницы."""
    w, h = page.size
    rnd = random.Random(seed)
    layer = Image.new("RGBA", page.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for depth, alpha in ((0.19, 18), (0.12, 24)):
        pts = [(0, h)]
        x = 0
        while x <= w + 30:
            peak = h - h * depth * rnd.uniform(0.35, 1.0)
            pts.append((x, peak))
            x += rnd.randint(22, 46)
        pts.append((w, h))
        d.polygon(pts, fill=(74, 92, 84, alpha))
    page.alpha_composite(layer.filter(ImageFilter.GaussianBlur(1.2)))


def book():
    w, h = BW * S, BH * S
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    leather = textured((w, h), (62, 30, 26), ((2, 14), (9, 20), (40, 24)), 3)
    img.paste(leather, (0, 0), rounded_mask((w, h), 16))
    d = ImageDraw.Draw(img)
    gold, gold_dim = (214, 172, 84, 255), (146, 108, 50, 255)
    d.rounded_rectangle([3, 3, w - 4, h - 4], 14, outline=(26, 12, 10, 255), width=3)
    d.rounded_rectangle([9, 9, w - 10, h - 10], 10, outline=gold_dim, width=2)

    # Обрезы страниц под разворотом.
    for i, c in enumerate(((150, 126, 88), (196, 172, 126), (170, 146, 104), (214, 192, 146))):
        o = (4 - i) * 2
        d.rounded_rectangle([14 - o // 2, 14 - o // 2, w - 15 + o // 2, h - 17 + o], 7, fill=c + (255,))

    pw, ph = w // 2 - 16, h - 32
    for side, x0 in (("left", 16), ("right", w // 2)):
        page = textured((pw, ph), (236, 219, 180), ((1, 9), (5, 8), (34, 16), (90, 14)), 11 if side == "left" else 29)
        mountains(page, 5 if side == "left" else 8)
        a = np.asarray(page, float).copy()
        xs = np.arange(pw)
        spine = (pw - 1 - xs) if side == "left" else xs
        outer = xs if side == "left" else (pw - 1 - xs)
        ys = np.arange(ph)
        shade = 1.0 - 0.34 * np.exp(-spine / 17.0) - 0.16 * np.exp(-outer / 9.0)
        vert = 1.0 - 0.13 * np.exp(-np.minimum(ys, ph - 1 - ys) / 9.0)
        a[..., :3] *= shade[None, :, None] * vert[:, None, None]
        page = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")
        img.paste(page, (x0, 16))
        pd = ImageDraw.Draw(img)
        fx0, fx1 = x0 + 7, x0 + pw - 8
        fy0, fy1 = 23, 16 + ph - 8
        line = (166, 128, 70, 190)
        pd.rectangle([fx0, fy0, fx1, fy1], outline=line, width=1)
        for cx, cy, dx, dy in ((fx0, fy0, 1, 1), (fx1, fy0, -1, 1), (fx0, fy1, 1, -1), (fx1, fy1, -1, -1)):
            for pts in (((0, 12), (4, 12), (4, 4), (12, 4), (12, 0)), ((8, 4), (8, 8), (4, 8))):
                pd.line([(cx + dx * px, cy + dy * py) for px, py in pts], fill=(150, 108, 52, 255), width=2)

    d = ImageDraw.Draw(img)
    d.line([w // 2, 16, w // 2, h - 17], fill=(92, 62, 36, 255), width=3)
    d.line([w // 2 + 3, 18, w // 2 + 3, h - 19], fill=(250, 236, 204, 150), width=1)

    # Золотые уголки с нефритовыми вставками.
    for cx, cy, dx, dy in ((0, 0, 1, 1), (w - 1, 0, -1, 1), (0, h - 1, 1, -1), (w - 1, h - 1, -1, -1)):
        def P(pts):
            return [(cx + dx * px, cy + dy * py) for px, py in pts]
        d.polygon(P([(0, 0), (44, 0), (38, 7), (20, 9), (9, 20), (7, 38), (0, 44)]), fill=gold)
        d.line(P([(44, 0), (38, 7), (20, 9), (9, 20), (7, 38), (0, 44)]), fill=(98, 68, 28, 255), width=2)
        d.line(P([(3, 40), (3, 3), (40, 3)]), fill=(250, 224, 148, 255), width=2)
        jx, jy = cx + dx * 9, cy + dy * 9
        d.ellipse([jx - 4, jy - 4, jx + 4, jy + 4], fill=(54, 148, 116, 255), outline=(98, 68, 28, 255))
        d.point((jx - 1, jy - 1), fill=(214, 255, 234, 255))

    # Шёлковая закладка из-под разворота.
    rx = w // 2 - 6
    d.polygon([(rx, h - 18), (rx + 12, h - 18), (rx + 14, h - 1), (rx + 7, h - 6), (rx, h - 1)], fill=(156, 44, 40, 255))
    d.line([rx + 3, h - 17, rx + 3, h - 6], fill=(216, 96, 80, 255), width=2)
    return img


# --- значки ------------------------------------------------------------------

CELL = 48
K = 4  # суперсэмплинг


def icon(bg, draw):
    n = CELL * K
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([2 * K, 2 * K, n - 2 * K, n - 2 * K], fill=(58, 40, 24, 255))
    d.ellipse([4 * K, 4 * K, n - 4 * K, n - 4 * K], fill=(216, 174, 88, 255))
    d.ellipse([7 * K, 7 * K, n - 7 * K, n - 7 * K], fill=bg + (255,))
    draw(d)
    return img.resize((CELL, CELL), Image.LANCZOS)


def L(d, pts, c, w=3):
    d.line([(x * K, y * K) for x, y in pts], fill=c, width=w * K, joint="curve")


def Pg(d, pts, c):
    d.polygon([(x * K, y * K) for x, y in pts], fill=c)


def E(d, x, y, r, fill=None, outline=None, w=2):
    d.ellipse([(x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K], fill=fill, outline=outline, width=w * K)


def A(d, x, y, r, a0, a1, c, w=3):
    d.arc([(x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K], a0, a1, fill=c, width=w * K)


W = (248, 242, 224, 255)


def i_sword(d):
    Pg(d, [(34, 10), (38, 14), (20, 32), (16, 28)], W)
    L(d, [(13, 25), (23, 35)], (255, 210, 110, 255), 3)
    L(d, [(17, 31), (12, 36)], (255, 210, 110, 255), 4)


def i_body(d):
    E(d, 24, 14, 5, W)
    Pg(d, [(12, 22), (36, 22), (31, 30), (29, 38), (19, 38), (17, 30)], W)
    L(d, [(24, 23), (24, 34)], (150, 90, 50, 255), 1)


def i_elemental(d):
    for k, c in enumerate(((120, 210, 110), (240, 110, 70), (214, 176, 100), (230, 235, 245), (90, 170, 240))):
        a = math.radians(-90 + 72 * k)
        E(d, 24 + 12 * math.cos(a), 24 + 12 * math.sin(a), 4.5, c + (255,))
    E(d, 24, 24, 3, W)


def i_alchemy(d):
    Pg(d, [(14, 20), (34, 20), (36, 28), (30, 36), (18, 36), (12, 28)], W)
    L(d, [(13, 18), (35, 18)], W, 3)
    L(d, [(19, 35), (16, 40)], W, 3)
    L(d, [(29, 35), (32, 40)], W, 3)
    A(d, 22, 10, 4, 270, 80, (255, 190, 110, 255), 2)
    A(d, 28, 11, 4, 90, 270, (255, 190, 110, 255), 2)


def i_formation(d):
    for r in (14, 8):
        L(d, [(24 + r * math.cos(math.radians(45 * k + 22)), 24 + r * math.sin(math.radians(45 * k + 22))) for k in range(9)], W, 2)
    E(d, 24, 24, 3, (255, 214, 110, 255))


def i_spirit(d):
    Pg(d, [(24, 9), (31, 22), (34, 30), (29, 38), (19, 38), (14, 30), (20, 24), (19, 17)], W)
    E(d, 24, 30, 5, (110, 170, 230, 255))


def i_space_time(d):
    Pg(d, [(15, 11), (33, 11), (24, 24)], W)
    Pg(d, [(15, 37), (33, 37), (24, 24)], W)
    A(d, 24, 24, 16, 300, 60, (180, 220, 255, 255), 2)
    A(d, 24, 24, 16, 120, 240, (180, 220, 255, 255), 2)


def i_demonic(d):
    c = (255, 110, 96, 255)
    Pg(d, [(10, 9), (19, 19), (14, 23)], c)
    Pg(d, [(38, 9), (29, 19), (34, 23)], c)
    Pg(d, [(14, 19), (34, 19), (31, 31), (24, 39), (17, 31)], W)
    Pg(d, [(17, 24), (22, 26), (18, 28)], (120, 20, 20, 255))
    Pg(d, [(31, 24), (26, 26), (30, 28)], (120, 20, 20, 255))


def i_blood(d):
    c = (240, 80, 80, 255)
    Pg(d, [(24, 9), (34, 27), (14, 27)], c)
    E(d, 24, 29, 10, c)
    E(d, 20, 29, 2.5, (255, 190, 180, 255))


def i_karma(d):
    E(d, 24, 24, 14, outline=W, w=3)
    E(d, 24, 24, 4, W)
    for k in range(8):
        a = math.radians(45 * k)
        L(d, [(24, 24), (24 + 13 * math.cos(a), 24 + 13 * math.sin(a))], W, 2)


def i_life_death(d):
    d.pieslice([10 * K, 10 * K, 38 * K, 38 * K], 90, 270, fill=W)
    d.pieslice([10 * K, 10 * K, 38 * K, 38 * K], 270, 90, fill=(30, 26, 32, 255))
    E(d, 24, 17, 7, W)
    E(d, 24, 31, 7, (30, 26, 32, 255))
    E(d, 24, 17, 2, (30, 26, 32, 255))
    E(d, 24, 31, 2, W)


def i_thunder(d):
    Pg(d, [(27, 7), (13, 27), (22, 27), (18, 41), (36, 19), (26, 19), (32, 7)], (255, 228, 100, 255))


def i_void(d):
    E(d, 24, 24, 9, (10, 4, 18, 255))
    for k in range(3):
        A(d, 24, 24, 13, 120 * k, 120 * k + 80, (214, 160, 255, 255), 3)
    E(d, 24, 24, 3, (214, 160, 255, 255))


def i_beast(d):
    E(d, 24, 30, 8, W)
    for x, y in ((12, 22), (19, 14), (29, 14), (36, 22)):
        E(d, x, y, 4, W)


def i_causality(d):
    for x in (18, 30):
        E(d, x, 24, 9, outline=W, w=3)
    E(d, 24, 24, 2.5, (255, 214, 110, 255))


def i_chaos(d):
    for k in range(3):
        pts = []
        for t in range(12):
            a = math.radians(120 * k + t * 17)
            r = 2 + t * 1.15
            pts.append((24 + r * math.cos(a), 24 + r * math.sin(a)))
        L(d, pts, (W, (255, 140, 190, 255), (150, 220, 255, 255))[k], 3)


def t_dao(d):
    E(d, 24, 24, 13, outline=W, w=3)
    E(d, 24, 24, 5, (130, 240, 200, 255))


def t_meridian(d):
    L(d, [(24, 10), (24, 38)], W, 2)
    L(d, [(13, 18), (24, 24), (35, 18)], W, 2)
    L(d, [(15, 36), (24, 29), (33, 36)], W, 2)
    for x, y in ((24, 11), (13, 18), (35, 18), (24, 26)):
        E(d, x, y, 3.5, (130, 240, 200, 255))


def t_scroll(d):
    Pg(d, [(14, 13), (34, 13), (34, 35), (14, 35)], W)
    for y in (19, 25, 30):
        L(d, [(18, y), (30, y)], (110, 80, 50, 255), 1)
    L(d, [(11, 12), (37, 12)], (255, 214, 110, 255), 4)
    L(d, [(11, 36), (37, 36)], (255, 214, 110, 255), 4)


def lock(d):
    A(d, 24, 21, 7, 180, 360, W, 3)
    L(d, [(17, 21), (17, 25)], W, 3)
    L(d, [(31, 21), (31, 25)], W, 3)
    Pg(d, [(13, 24), (35, 24), (35, 38), (13, 38)], (216, 174, 88, 255))
    E(d, 24, 30, 2.5, (58, 40, 24, 255))


# Порядок первых 16 значков повторяет порядок CultivationPath.
ICONS = [
    (i_sword, (46, 98, 168)), (i_body, (166, 108, 62)), (i_elemental, (52, 72, 92)), (i_alchemy, (58, 122, 80)),
    (i_formation, (44, 110, 122)), (i_spirit, (84, 96, 170)), (i_space_time, (40, 52, 112)), (i_demonic, (108, 30, 36)),
    (i_blood, (70, 18, 24)), (i_karma, (150, 112, 40)), (i_life_death, (112, 108, 100)), (i_thunder, (92, 56, 140)),
    (i_void, (48, 22, 76)), (i_beast, (120, 82, 46)), (i_causality, (50, 100, 104)), (i_chaos, (52, 30, 58)),
    (t_dao, (44, 104, 90)), (t_meridian, (40, 90, 110)), (i_formation, (110, 74, 40)), (t_scroll, (136, 58, 48)),
    (lock, (74, 66, 58)),
]


def icons():
    sheet = Image.new("RGBA", (CELL * 8, CELL * 3), (0, 0, 0, 0))
    for k, (fn, bg) in enumerate(ICONS):
        sheet.paste(icon(bg, fn), ((k % 8) * CELL, (k // 8) * CELL))
    return sheet


def meditator():
    """Силуэт медитирующего 150x166 (вдвое крупнее в файле)."""
    w, h = 150 * S * 2, 166 * S * 2
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)

    def P(pts):
        return [(x * 4, y * 4) for x, y in pts]

    def EL(x, y, rx, ry):
        d.ellipse([(x - rx) * 4, (y - ry) * 4, (x + rx) * 4, (y + ry) * 4], fill=255)

    EL(75, 12, 8, 7)        # пучок волос
    EL(75, 31, 15, 18)      # голова
    d.polygon(P([(68, 46), (82, 46), (84, 56), (106, 62), (99, 92), (95, 118), (55, 118), (51, 92), (44, 62), (66, 56)]), fill=255)
    for sx in (1, -1):
        arm = [(75 + sx * 27, 62), (75 + sx * 40, 74), (75 + sx * 47, 104), (75 + sx * 34, 120), (75 + sx * 12, 126),
               (75 + sx * 10, 117), (75 + sx * 30, 108), (75 + sx * 29, 96), (75 + sx * 22, 80)]
        d.polygon(P(arm), fill=255)
    d.polygon(P([(52, 114), (98, 114), (132, 132), (144, 147), (130, 157), (96, 153), (75, 160), (54, 153), (20, 157), (6, 147), (18, 132)]), fill=255)
    EL(75, 122, 13, 7)      # сложенные ладони
    m = m.resize((150 * S, 166 * S), Image.LANCZOS)
    a = np.asarray(m, float) / 255.0
    edge = np.asarray(m.filter(ImageFilter.MaxFilter(5)), float) / 255.0 - np.asarray(m.filter(ImageFilter.MinFilter(3)), float) / 255.0
    halo = np.asarray(m.filter(ImageFilter.GaussianBlur(9)), float) / 255.0
    out = np.zeros(a.shape + (4,))
    out[..., :3] = (96, 170, 150)
    out[..., 3] = halo * (1 - a) * 90
    body = textured((150 * S, 166 * S), (40, 66, 72), ((3, 10), (22, 16)), 71)
    body = np.asarray(body, float)
    out[a > 0.05, :3] = body[a > 0.05, :3]
    out[..., 3] = np.maximum(out[..., 3], a * 255)
    e = np.clip(edge, 0, 1)[..., None]
    out[..., :3] = out[..., :3] * (1 - e) + np.array((176, 138, 72)) * e
    out[..., 3] = np.maximum(out[..., 3], e[..., 0] * 230)
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    book().save(os.path.join(OUT, "book.png"))
    icons().save(os.path.join(OUT, "book_icons.png"))
    meditator().save(os.path.join(OUT, "meditator.png"))
