#!/usr/bin/env python3
"""
Генератор пиксель-арта для мода «Мобопедия».
Запуск:  python3 tools/gen_art.py   (нужен Pillow:  pip install pillow)

Рисует всё «руками» из прямоугольников и сетки символов, без внешних картинок:
  textures/gui/portrait_*.png   48x48  - портреты мобов на фоне биома
  textures/gui/icon_*.png       16x16  - иконки вкладок
  textures/gui/stat_*.png       9x9    - значки характеристик
  textures/item/mobpedia.png    16x16  - предмет «Книга Мобопедия»
"""
import os
import random
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                   "src", "main", "resources", "assets", "mobpedia", "textures")
GUI = os.path.join(OUT, "gui")
ITEM = os.path.join(OUT, "item")
os.makedirs(GUI, exist_ok=True)
os.makedirs(ITEM, exist_ok=True)


def hx(s):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)


def shade(c, k):
    return (max(0, min(255, int(c[0] * k))), max(0, min(255, int(c[1] * k))),
            max(0, min(255, int(c[2] * k))), c[3])


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


class Canvas:
    def __init__(self, w, h, seed=1):
        self.im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.w, self.h = w, h
        self.rng = random.Random(seed)

    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.im.putpixel((x, y), c)

    def rect(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.px(xx, yy, c)

    def noisy(self, x, y, w, h, c, amp=0.07):
        """Заливка с лёгким «майнкрафтовским» шумом яркости."""
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                k = 1.0 + self.rng.uniform(-amp, amp)
                self.px(xx, yy, shade(c, k))

    def grid(self, ox, oy, rows, pal):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in pal:
                    self.px(ox + i, oy + j, pal[ch])

    def save(self, path):
        self.im.save(path)


# ------------------------------------------------------------------ фоны ---
def sky(cv, y0, y1, top, bottom, bands=6):
    for y in range(y0, y1):
        t = (y - y0) / max(1, (y1 - y0 - 1))
        t = int(t * bands) / bands          # ступеньки, как на пиксель-арте
        cv.rect(0, y, cv.w, 1, lerp(top, bottom, t))


def cloud(cv, x, y, w=10):
    white, low = hx("FFFFFF"), hx("DCEAF7")
    cv.rect(x + 2, y, w - 4, 2, white)
    cv.rect(x, y + 2, w, 2, white)
    cv.rect(x + 1, y + 4, w - 2, 1, low)


def sun(cv, x, y):
    cv.rect(x, y, 6, 6, hx("FFE45C"))
    cv.rect(x + 1, y + 1, 4, 4, hx("FFF3A6"))
    for dx, dy in [(2, -2), (2, 6), (-2, 2), (6, 2)]:
        cv.rect(x + dx, y + dy, 2, 2, hx("FFE45C"))


def grass(cv, y0, base="62B03F"):
    b = hx(base)
    for y in range(y0, cv.h):
        k = 1.0 - 0.06 * ((y - y0) // 3)
        cv.noisy(0, y, cv.w, 1, shade(b, k), 0.06)
    cv.rect(0, y0, cv.w, 1, hx("8AD35A"))          # светлая кромка


def tree(cv, x, y):
    cv.noisy(x + 4, y + 10, 3, 14, hx("6B4A2B"), 0.08)
    cv.noisy(x, y, 12, 6, hx("3E8E2F"), 0.10)
    cv.noisy(x - 1, y + 4, 14, 8, hx("449B33"), 0.10)
    cv.noisy(x + 1, y + 10, 10, 3, hx("377F29"), 0.10)
    for _ in range(7):
        cv.px(x + cv.rng.randint(0, 11), y + cv.rng.randint(0, 11), hx("63B84B"))


def house(cv, x, y):
    cv.noisy(x, y + 8, 11, 14, hx("A57C4B"), 0.07)
    for i in range(7):
        cv.rect(x - 2 + i, y + 7 - i, 15 - 2 * i, 1, shade(hx("7A4A2E"), 1.0 - i * 0.03))
    cv.rect(x + 6, y + 14, 3, 8, hx("5A3D22"))
    cv.rect(x + 1, y + 11, 3, 3, hx("8FD3FF"))
    cv.rect(x + 1, y + 11, 3, 1, hx("DDF1FF"))


def fence(cv, x, w):
    wood = hx("A67C45")
    cv.rect(x, 29, w, 2, wood)
    cv.rect(x, 34, w, 2, wood)
    cv.rect(x, 29, w, 1, hx("C79C5C"))
    for px_ in range(x + 1, x + w, 7):
        cv.rect(px_, 25, 2, 14, shade(wood, 0.9))
        cv.rect(px_, 25, 2, 1, hx("C79C5C"))


def flowers(cv, spots):
    for (x, y, c) in spots:
        cv.px(x, y, hx(c))
        cv.px(x, y + 1, hx("3F8A2E"))


# ------------------------------------------------------------- крестьянин ---
def villager():
    cv = Canvas(48, 48, seed=11)
    sky(cv, 0, 36, hx("6FB7F5"), hx("CBE9FF"))
    sun(cv, 4, 4)
    cloud(cv, 30, 5)
    cloud(cv, 22, 12, 8)
    grass(cv, 36, "5DAA3A")
    tree(cv, 0, 14)
    house(cv, 37, 22)

    skin = hx("BE8C6E")
    # --- плечи и скрещённые руки
    cv.noisy(8, 35, 32, 13, hx("5E432A"), 0.06)
    cv.rect(8, 35, 32, 1, hx("7A5A3C"))
    cv.noisy(11, 39, 26, 6, hx("7A5A3C"), 0.05)
    cv.rect(11, 39, 26, 1, hx("94704C"))
    cv.rect(11, 44, 26, 1, hx("4A331F"))
    cv.rect(23, 39, 2, 6, hx("3B2815"))
    cv.noisy(11, 41, 5, 3, skin, 0.05)             # ладони
    cv.noisy(32, 41, 5, 3, skin, 0.05)
    # --- голова 24x30
    cv.noisy(12, 5, 24, 30, skin, 0.045)
    cv.rect(12, 5, 24, 2, hx("CDA183"))
    cv.rect(12, 5, 1, 30, hx("AD7E62"))
    cv.rect(35, 5, 1, 30, hx("AD7E62"))
    cv.rect(12, 33, 24, 2, hx("A87A5E"))
    # --- сросшаяся бровь
    cv.noisy(12, 15, 24, 3, hx("3F2A1B"), 0.12)
    # --- глаза
    for ex, inner in ((15, 18), (27, 27)):
        cv.rect(ex, 18, 6, 4, hx("E8E8E8"))
        cv.rect(inner, 18, 3, 4, hx("4B7A58"))
    cv.rect(19, 19, 2, 2, hx("1D2E22"))
    cv.rect(28, 19, 2, 2, hx("1D2E22"))
    # --- большой нос
    cv.noisy(21, 19, 6, 14, hx("A9775A"), 0.05)
    cv.rect(21, 19, 1, 14, hx("BC8868"))
    cv.rect(26, 19, 1, 14, hx("8F6045"))
    cv.rect(21, 30, 6, 3, hx("7F543C"))
    cv.rect(22, 30, 4, 1, hx("94684C"))
    return cv


# ------------------------------------------------------------------ корова ---
def cow():
    cv = Canvas(48, 48, seed=22)
    sky(cv, 0, 32, hx("8FD0FF"), hx("DDF1FF"))
    sun(cv, 39, 3)
    cloud(cv, 3, 5)
    cloud(cv, 14, 12, 8)
    grass(cv, 32)
    fence(cv, 0, 10)
    fence(cv, 38, 10)
    flowers(cv, [(3, 40, "E8453C"), (6, 43, "FFD84D"), (43, 41, "FFD84D"), (45, 44, "E8453C"),
                 (1, 45, "FFFFFF"), (42, 45, "FFFFFF"), (5, 38, "FF8AD8"), (44, 38, "FF8AD8")])

    brown = hx("5E4330")
    white = hx("ECE7DC")
    # --- туловище с пятнами
    cv.noisy(8, 34, 32, 14, brown, 0.07)
    cv.noisy(10, 36, 9, 7, white, 0.025)
    cv.noisy(31, 38, 7, 9, white, 0.025)
    cv.rect(8, 34, 32, 1, hx("7A5A41"))
    # --- уши
    for ex in (9, 36):
        cv.rect(ex, 17, 3, 4, hx("4A3322"))
        cv.rect(ex + 1, 18, 1, 2, hx("D8A398"))
    # --- рога
    for hxp in (8, 36):
        cv.rect(hxp, 8, 4, 6, hx("E4DCC2"))
        cv.rect(hxp, 8, 4, 2, hx("B9AE8F"))
        cv.rect(hxp + (3 if hxp == 8 else 0), 10, 1, 4, hx("C9C0A4"))
    # --- голова 24x24
    cv.noisy(12, 11, 24, 24, hx("5A402C"), 0.07)
    cv.rect(12, 11, 24, 2, hx("6C4F39"))
    cv.noisy(21, 11, 6, 9, white, 0.025)           # светлая проточина
    # --- глаза
    cv.rect(14, 19, 2, 3, hx("FFFFFF"))
    cv.rect(16, 19, 2, 3, hx("111111"))
    cv.rect(32, 19, 2, 3, hx("FFFFFF"))
    cv.rect(30, 19, 2, 3, hx("111111"))
    # --- морда
    cv.noisy(15, 26, 18, 8, hx("D2BBA2"), 0.03)
    cv.rect(15, 33, 18, 1, hx("B79F88"))
    cv.rect(19, 29, 2, 3, hx("7C4F45"))
    cv.rect(27, 29, 2, 3, hx("7C4F45"))
    cv.rect(21, 33, 6, 1, hx("8C6B5A"))
    return cv


# ---------------------------------------------------------------- эндермен ---
def enderman():
    cv = Canvas(48, 48, seed=33)
    # свечение Края за головой (дизеринг границ шахматкой)
    cols = [hx("5B35A8"), hx("46288C"), hx("2F1B63"), hx("1A0F3C")]
    radii = [11, 17, 25]
    for y in range(48):
        for x in range(48):
            d = ((x - 24) ** 2 + ((y - 18) * 1.1) ** 2) ** 0.5
            idx = 3
            for i, r in enumerate(radii):
                if d < r:
                    idx = i
                    break
            else:
                idx = 3
            # шахматный дизеринг у границы
            for i, r in enumerate(radii):
                if abs(d - r) < 1.3 and (x + y) % 2 == 0:
                    idx = min(3, i + 1) if d < r else i
            cv.px(x, y, cols[idx])
    rng = cv.rng
    for _ in range(18):
        x, y = rng.randint(0, 47), rng.randint(0, 30)
        if 11 <= x <= 36 and 4 <= y <= 36:
            continue
        cv.px(x, y, rng.choice([hx("FFFFFF"), hx("E6C8FF"), hx("B58CFF")]))
    # остров из камня Края
    for y in range(40, 48):
        inset = max(0, (y - 40) // 2 - 1) if y > 43 else 0
        cv.noisy(0 + inset, y, 48 - 2 * inset, 1, hx("D9D6A1"), 0.06)
    cv.rect(0, 40, 48, 1, hx("EFEBB7"))
    # обсидиановые колонны + кристалл
    for (x, y, w) in ((1, 16, 6), (41, 24, 6)):
        cv.noisy(x, y, w, 48 - y, hx("14091F"), 0.2)
        cv.rect(x, y, 1, 48 - y, hx("2A1642"))
        cv.rect(x + w - 1, y, 1, 48 - y, hx("0A0412"))
    cv.rect(2, 10, 4, 5, hx("FF6BD6"))
    cv.rect(3, 11, 2, 3, hx("FFD2F3"))
    cv.px(2, 8, hx("FF6BD6")); cv.px(5, 8, hx("FF6BD6")); cv.px(3, 7, hx("FFD2F3"))
    # блок травы в руке (эндермены любят таскать блоки)
    cv.rect(0, 38, 7, 3, hx("5DAA3A"))
    cv.rect(0, 38, 7, 1, hx("8AD35A"))
    cv.noisy(0, 41, 7, 6, hx("8A5A2E"), 0.10)
    cv.rect(0, 41, 7, 1, hx("5B8A33"))

    black = hx("121216")
    rim = hx("34344A")
    # --- руки
    for ax in (7, 36):
        cv.noisy(ax, 34, 5, 14, black, 0.18)
        cv.rect(ax, 34, 1, 14, rim)
    # --- тело и шея
    cv.noisy(12, 34, 24, 14, black, 0.18)
    cv.rect(12, 34, 24, 1, rim)
    cv.noisy(19, 29, 10, 6, black, 0.18)
    # --- голова 24x24
    cv.noisy(12, 6, 24, 24, black, 0.2)
    cv.rect(12, 6, 24, 1, rim)
    cv.rect(12, 6, 1, 24, rim)
    cv.rect(35, 6, 1, 24, hx("07070A"))
    cv.rect(12, 29, 24, 1, hx("07070A"))
    # --- светящиеся глаза
    for ex in (14, 27):
        cv.rect(ex, 17, 7, 3, hx("E07BFF"))
        cv.rect(ex, 17, 7, 1, hx("C24BE6"))
        cv.rect(ex, 19, 7, 1, hx("9B2FC0"))
        cv.rect(ex + 2, 18, 3, 1, hx("FFFFFF"))
    # --- рот
    cv.rect(18, 24, 12, 1, hx("25252E"))
    return cv


# ----------------------------------------------------------------- иконки ---
def make_icon(rows, pal, size=16):
    cv = Canvas(size, size)
    cv.grid(0, 0, rows, pal)
    return cv


ICON_VILLAGER = [
    "................",
    "...SSSSSSSSSS...",
    "...SSSSSSSSSS...",
    "...SSSSSSSSSS...",
    "...SSSSSSSSSS...",
    "...EEEEEEEEEE...",
    "...SWGSNNSGWS...",
    "...SWGSNNSGWS...",
    "...SSSSNNSSSS...",
    "...SSSSNNSSSS...",
    "...SSSSNNSSSS...",
    "...SSSSnnSSSS...",
    "...ssssssssss...",
    "..RRRRRRRRRRRR..",
    ".RRRAAAAAAAARRR.",
    ".RRRRRRRRRRRRRR.",
]
PAL_VILLAGER = {"S": hx("BE8C6E"), "s": hx("A87A5E"), "N": hx("A06C52"), "n": hx("855A42"),
                "E": hx("3F2A1B"), "W": hx("E8E8E8"), "G": hx("3F8F4A"),
                "R": hx("5E432A"), "A": hx("7A5A3C")}

ICON_COW = [
    "................",
    "..H..........H..",
    "..HBBBBBBBBBBH..",
    "...BBBBBBBBBB...",
    "...BBBBWWBBBB...",
    "...BWKBWWBKWB...",
    "...BBBBWWBBBB...",
    "...BBBBWWBBBB...",
    "...BBMMMMMMBB...",
    "...BMMMMMMMMB...",
    "...BMMPMMPMMB...",
    "...BMMMMMMMMB...",
    "....BBMMMMBB....",
    "..BBBBBBBBBBBB..",
    "..BBWWBBBBBWWB..",
    "..BBWWBBBBBBBB..",
]
PAL_COW = {"B": hx("5E4330"), "W": hx("ECE7DC"), "K": hx("111111"), "M": hx("D2BBA2"),
           "P": hx("7C4F45"), "H": hx("E4DCC2")}

ICON_ENDER = [
    "................",
    "................",
    "...rrrrrrrrrr...",
    "...rKKKKKKKKK...",
    "...rKKKKKKKKK...",
    "...rKKKKKKKKK...",
    "...rKEFKKKFEK...",
    "...rKEEKKKEEK...",
    "...rKKKKKKKKK...",
    "...rKKmmmmKKK...",
    "...rKKKKKKKKK...",
    "...rKKKKKKKKK...",
    ".....KKKKKK.....",
    "...rKKKKKKKKr...",
    "..rrKKKKKKKKrr..",
    "..rKKKKKKKKKKr..",
]
PAL_ENDER = {"K": hx("0E0E12"), "r": hx("34344A"), "E": hx("E079FA"), "F": hx("FFFFFF"),
             "m": hx("25252E")}

HEART = [
    ".OO...OO.",
    "ORRO.ORRO",
    "ORWRORRRO",
    "ORRRRRRRO",
    ".ORRRRRO.",
    "..ORRRO..",
    "...ORO...",
    "....O....",
    ".........",
]
PAL_HEART = {"O": hx("3A0808"), "R": hx("E5242B"), "W": hx("FF9A9A")}

SWORD = [
    ".......LL",
    "......LLD",
    ".....LLD.",
    ".G..LLD..",
    "..GLLD...",
    "..GGD....",
    ".BGG.....",
    "BB.......",
    "B........",
]
PAL_SWORD = {"L": hx("E4E8F0"), "D": hx("8A92A6"), "G": hx("F2C94C"), "B": hx("7A4A2E")}

BOLT = [
    ".....CCC.",
    "....CCC..",
    "...CCC...",
    "..CCCCCC.",
    ".....CC..",
    "....CC...",
    "...CC....",
    "..C......",
    ".........",
]
PAL_BOLT = {"C": hx("4DD2FF")}


def check(name, rows, w, h):
    assert len(rows) == h, (name, len(rows), h)
    for i, r in enumerate(rows):
        assert len(r) == w, (name, i, len(r), w, r)


# ------------------------------------------------------------ книга-предмет ---
def book():
    cv = Canvas(16, 16, seed=5)
    dark = hx("0F4D2A")
    cv.rect(2, 1, 12, 14, dark)                        # контур
    cv.rect(3, 2, 10, 12, hx("2E9B57"))                # обложка
    cv.rect(3, 2, 2, 12, hx("1B6B3C"))                 # корешок
    cv.rect(3, 2, 10, 1, hx("46C06F"))                 # блик сверху
    cv.rect(13, 3, 2, 11, hx("F2EBD3"))                # страницы справа
    cv.rect(13, 5, 2, 1, hx("CFC7AA"))
    cv.rect(13, 8, 2, 1, hx("CFC7AA"))
    cv.rect(13, 11, 2, 1, hx("CFC7AA"))
    cv.rect(6, 3, 6, 1, hx("F2C94C"))                  # золотые полосы
    cv.rect(6, 12, 6, 1, hx("F2C94C"))
    # изумруд-глаз в центре
    cv.rect(8, 6, 3, 4, hx("17DD62"))
    cv.rect(7, 7, 5, 2, hx("17DD62"))
    cv.rect(8, 7, 2, 1, hx("B8FFD3"))
    cv.px(9, 8, hx("0B7A36"))
    return cv


def main():
    for name, fn in (("villager", villager), ("cow", cow), ("enderman", enderman)):
        fn().save(os.path.join(GUI, f"portrait_{name}.png"))

    check("villager", ICON_VILLAGER, 16, 16)
    check("cow", ICON_COW, 16, 16)
    check("ender", ICON_ENDER, 16, 16)
    make_icon(ICON_VILLAGER, PAL_VILLAGER).save(os.path.join(GUI, "icon_villager.png"))
    make_icon(ICON_COW, PAL_COW).save(os.path.join(GUI, "icon_cow.png"))
    make_icon(ICON_ENDER, PAL_ENDER).save(os.path.join(GUI, "icon_enderman.png"))

    check("heart", HEART, 9, 9)
    check("sword", SWORD, 9, 9)
    check("bolt", BOLT, 9, 9)
    make_icon(HEART, PAL_HEART, 9).save(os.path.join(GUI, "stat_health.png"))
    make_icon(SWORD, PAL_SWORD, 9).save(os.path.join(GUI, "stat_attack.png"))
    make_icon(BOLT, PAL_BOLT, 9).save(os.path.join(GUI, "stat_speed.png"))

    book().save(os.path.join(ITEM, "mobpedia.png"))
    print("OK: пиксель-арт сохранён в", os.path.abspath(OUT))


if __name__ == "__main__":
    main()
