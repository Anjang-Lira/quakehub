"""按 MapShell.kt 的布局参数离线复刻一张界面预览（不是模拟器截图）。

用法：python3 tools/preview_layout.py [宽] [高] [缩放]
输出：tools/out/preview.png

包含：推计震度场、震度官方色阶图例、聚焦卡的推定波形（P/S 到位标记）、
侧栏「最新监测」卡、自动跟随按钮、筛选条。
"""
import math
import struct
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
BIN = ROOT / "composeApp/src/androidMain/assets/map/world.bin"

SURF = (14, 21, 19)
SURF_C = (26, 33, 31)
LAND = (53, 60, 58)
COAST = (109, 118, 115)
BORDER = (41, 48, 46)
SURF_CH = (36, 43, 41)
SURF_CH2 = (47, 54, 52)
LOWEST = (9, 15, 14)
OUT = (136, 147, 144)
OUTV = (63, 73, 71)
ON_SURF = (221, 228, 225)
ON_VAR = (190, 201, 198)
PRIM = (77, 217, 210)
PRIM_C = (0, 80, 77)
TER = (233, 192, 113)
C2 = (0, 170, 255)
C5U = (255, 153, 0)

SHINDO_COLORS = [
    ("1", (242, 242, 255)), ("2", (0, 170, 255)), ("3", (0, 65, 255)),
    ("4", (250, 230, 150)), ("5−", (255, 230, 0)), ("5+", (255, 153, 0)),
    ("6−", (255, 40, 0)), ("6+", (165, 0, 33)), ("7", (180, 0, 104)),
]

CJK = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
CJKB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Medium.ttc"
MONO = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf"


def font(sz, mono=False, bold=False):
    try:
        if mono:
            return ImageFont.truetype(MONO, max(6, int(sz)))
        return ImageFont.truetype(CJKB if bold else CJK, max(6, int(sz)))
    except OSError:
        return ImageFont.load_default()


def magcol(m):
    return ((255, 77, 77) if m >= 7 else (232, 97, 90) if m >= 6 else (240, 152, 75) if m >= 5
            else (226, 192, 92) if m >= 4 else (95, 210, 198) if m >= 3 else (84, 168, 201))


def shindo_color(i):
    if i < 1.5:
        return (242, 242, 255)
    if i < 2.5:
        return (0, 170, 255)
    if i < 3.5:
        return (0, 65, 255)
    if i < 4.5:
        return (250, 230, 150)
    if i < 5.0:
        return (255, 230, 0)
    if i < 5.5:
        return (255, 153, 0)
    if i < 6.0:
        return (255, 40, 0)
    if i < 6.5:
        return (165, 0, 33)
    return (180, 0, 104)


def pga_gal(mag, r):
    r = max(r, 3.0)
    m = max(mag, 3.0)
    loga = 0.41 * m - math.log10(r + 0.032 * 10 ** (0.41 * m)) - 0.0034 * r + 1.30
    return 10 ** loga


def shindo_of(pga):
    if pga <= 0:
        return 0.0
    return min(7.5, max(0.0, 2.68 + 1.72 * math.log10(pga)))


def read_rings(data, off):
    n = struct.unpack_from("<i", data, off)[0]
    off += 4
    rings = []
    for _ in range(n):
        cnt = struct.unpack_from("<i", data, off)[0]
        off += 4
        pts = list(struct.unpack_from("<%df" % (cnt * 2), data, off))
        off += 4 * cnt * 2
        rings.append(list(zip(pts[0::2], pts[1::2])))
    return rings, off


def mix(c, base, a):
    return tuple(int(c[i] * a + base[i] * (1 - a)) for i in range(3))


def main():
    W = int(sys.argv[1]) if len(sys.argv) > 1 else 1440
    H = int(sys.argv[2]) if len(sys.argv) > 2 else 900
    D = float(sys.argv[3]) if len(sys.argv) > 3 else 1.25
    zoom = float(sys.argv[4]) if len(sys.argv) > 4 else 1.0

    def px(v):
        return v * D

    data = BIN.read_bytes()
    land, off = read_rings(data, 4)
    borders, _ = read_rings(data, off)

    eq_pre = (24.9, 107.6)
    panelw = min(max(W * 0.34, px(360)), px(580))
    pm = px(10)
    img = Image.new("RGB", (W, H), LOWEST)
    d = ImageDraw.Draw(img)

    s = max(W / 2000, H / 1000) * zoom
    if zoom > 1.0:
        cxw, cyw = (eq_pre[1] + 180) / 360 * 2000, (90 - eq_pre[0]) / 180 * 1000
    else:
        cxw, cyw = 0.78 * 2000, 0.47 * 1000
    inset_r = panelw + px(12)
    max_x = max((2000 * s - W) / 2, 0)
    shx = max(-max_x, min(max_x, -inset_r / 2))
    max_y = max((1000 * s - H) / 2, 0)
    shy = 0

    def Txy(x, y):
        return ((x - cxw) * s + W / 2 + shx, (y - cyw) * s + H / 2 + shy)

    def T(lat, lon):
        return Txy((lon + 180) / 360 * 2000, (90 - lat) / 180 * 1000)

    d.rectangle([0, 0, W, H], fill=LOWEST)
    for r in land:
        if len(r) > 2:
            d.polygon([Txy(*p) for p in r], fill=LAND)

    # ---- 推计震度场（与 IntensityField.build 相同的公式与网格）----
    eq = (24.9, 107.6, 5.4, 10.0)
    cell = 0.4
    cw = (cell / 360.0 * 2000) * s
    chh = (cell / 180.0 * 1000) * s
    rng = int(900 / 111.0 / cell) + 1
    cells = []
    for i in range(-rng, rng + 1):
        lat = eq[0] + i * cell
        if abs(lat) > 84:
            continue
        for j in range(-rng, rng + 1):
            lon = eq[1] + j * cell / max(0.18, math.cos(math.radians(lat)))
            dk = math.hypot((lat - eq[0]) * 111.0,
                            (lon - eq[1]) * 111.0 * math.cos(math.radians(eq[0])))
            if dk > 900:
                continue
            sh = shindo_of(pga_gal(eq[2], math.hypot(dk, eq[3])))
            if sh < 1.2:
                continue
            cells.append((lat, lon, sh))
    cells.sort(key=lambda c: c[2])
    for lat, lon, sh in cells:
        x, y = T(lat, lon)
        base = LAND
        d.rectangle([x - cw / 2, y - chh / 2, x + cw / 2, y + chh / 2],
                    fill=mix(shindo_color(sh), base, 0.38))

    for r in land:
        d.line([Txy(*p) for p in r], fill=COAST, width=max(1, int(s)))
    for r in borders:
        d.line([Txy(*p) for p in r], fill=BORDER, width=1)

    quakes = [
        (24.9, 107.6, 5.4, "烈Ⅵ"), (38.3, 142.4, 6.8, "震度6弱"), (35.6, 139.7, 4.4, None),
        (22.8, 108.3, 2.1, None), (31.2, 103.4, 5.1, None), (-6.2, 106.9, 5.6, None),
        (42.9, 143.2, 3.9, "震度3"), (27.7, 85.3, 4.6, None), (24.2, 121.7, 4.8, "烈Ⅳ"),
    ]
    for lat, lon, m, badge in quakes:
        x, y = T(lat, lon)
        r = 2.0 + m * 0.95
        d.ellipse([x - r * 1.7, y - r * 1.7, x + r * 1.7, y + r * 1.7],
                  fill=mix(magcol(m), LAND, 0.18))
        d.ellipse([x - r, y - r, x + r, y + r], fill=magcol(m))
        if badge:
            fs = font(px(7.6), True)
            tw = d.textlength(badge, font=fs)
            bx, by = x + r + px(3), y - r - px(14)
            d.rounded_rectangle([bx, by, bx + tw + px(8), by + px(14)], radius=px(3),
                                fill=SURF_C, outline=TER)
            d.text((bx + px(4), by + px(1.5)), badge, font=fs, fill=TER)

    # 最新事件的扩散脉冲环
    ex, ey = T(eq[0], eq[1])
    rr = 2.0 + eq[2] * 0.95
    for k, frac in enumerate([0.35, 0.72]):
        rad = rr + frac * px(44)
        d.ellipse([ex - rad, ey - rad, ex + rad, ey + rad], outline=(232, 97, 90))

    hx, hy = T(22.82, 108.32)
    d.ellipse([hx - px(4), hy - px(4), hx + px(4), hy + px(4)], outline=PRIM, width=2)
    d.line([(hx - px(9), hy), (hx + px(9), hy)], fill=PRIM)
    d.line([(hx, hy - px(9)), (hx, hy + px(9))], fill=PRIM)

    # ---- HUD ----
    x0, y0 = px(12), px(12)
    d.rounded_rectangle([x0, y0, x0 + px(430), y0 + px(46)], radius=px(12), fill=SURF)
    d.rectangle([x0 + px(4), y0 + px(12), x0 + px(24), y0 + px(32)], fill=SURF_CH2)
    d.text((x0 + px(30), y0 + px(9)), "震枢", font=font(px(11), bold=True), fill=ON_SURF)
    d.text((x0 + px(68), y0 + px(12)), "06:12:33", font=font(px(10), True), fill=ON_SURF)
    for i in range(5):
        d.ellipse([x0 + px(140) + i * px(9), y0 + px(20), x0 + px(146) + i * px(9), y0 + px(26)], fill=PRIM)
    d.text((x0 + px(190), y0 + px(12)), "5/5", font=font(px(9), True), fill=PRIM)
    d.text((x0 + px(222), y0 + px(12)), "212", font=font(px(10), True), fill=ON_VAR)
    d.text((x0 + px(258), y0 + px(12)), "A−", font=font(px(9), True), fill=ON_VAR)
    d.text((x0 + px(284), y0 + px(12)), "125%", font=font(px(9), True), fill=ON_VAR)
    d.text((x0 + px(322), y0 + px(12)), "A+", font=font(px(9), True), fill=ON_VAR)
    d.text((x0 + px(390), y0 + px(12)), "↻", font=font(px(11), True), fill=ON_VAR)

    # ---- 图例：震度色阶 + 震级 ----
    lw = px(166)
    ly = y0 + px(46) + px(8)
    lg_h = px(150)
    d.rounded_rectangle([x0, ly, x0 + lw, ly + lg_h], radius=px(8), fill=SURF, outline=OUTV)
    d.text((x0 + px(8), ly + px(6)), "推计震度", font=font(px(7.5), True), fill=ON_VAR)
    d.text((x0 + lw - px(50), ly + px(6)), "震度6弱", font=font(px(7.5), True), fill=TER)
    seg = (lw - px(16)) / len(SHINDO_COLORS)
    for i, (lab, col) in enumerate(SHINDO_COLORS):
        sx = x0 + px(8) + i * seg
        d.rectangle([sx, ly + px(20), sx + seg, ly + px(32)], fill=col)
        tc = (16, 20, 18) if sum(col) > 400 else (247, 250, 249)
        d.text((sx + seg / 2 - px(4), ly + px(22)), lab, font=font(px(6.5), True), fill=tc)
    d.line([(x0 + px(8), ly + px(40)), (x0 + lw - px(8), ly + px(40))], fill=OUTV)
    d.text((x0 + px(8), ly + px(46)), "震级", font=font(px(7.5), True), fill=ON_VAR)
    for i, (lab, m) in enumerate([("M≥7", 7.2), ("M6", 6.2), ("M5", 5.2), ("M4", 4.2), ("M3", 3.2), ("< M3", 1.5)]):
        yy = ly + px(60) + i * px(13.5)
        d.rectangle([x0 + px(8), yy + px(2), x0 + px(13), yy + px(7)], fill=magcol(m))
        d.text((x0 + px(18), yy), lab, font=font(px(7.5), True), fill=ON_VAR)

    # ---- 右侧悬浮按钮：加 / 减 / 回我的位置 / 跟随 / 回放 ----
    zx = W - inset_r - px(38) - px(14)
    for i, (ic, active) in enumerate([("+", 0), ("−", 0), ("⤢", 0), ("◎", 1), ("⏱", 0)]):
        yy = px(12) + i * (px(38) + px(6))
        d.rounded_rectangle([zx, yy, zx + px(38), yy + px(38)], radius=px(8),
                            fill=PRIM_C if active else SURF, outline=PRIM if active else OUTV)
        d.text((zx + px(13), yy + px(10)), ic, font=font(px(13), True), fill=PRIM if active else ON_VAR)

    def chip(x, y, label, on, h=22, pad=16):
        fs = font(px(8))
        w = d.textlength(label, font=fs) + px(pad)
        d.rounded_rectangle([x, y, x + w, y + px(h)], radius=px(8),
                            fill=SURF_CH2 if on else SURF, outline=PRIM if on else OUTV)
        d.text((x + px(pad / 2), y + (px(h) - px(10)) / 2 - px(1)), label, font=fs,
               fill=PRIM if on else ON_VAR)
        return w + px(6)

    # ---- 聚焦卡：震度块 + 推定波形 ----
    fc_h = px(188)
    fc_w = px(470)
    fb_bottom = H - px(12) - px(104)
    fy = fb_bottom - px(8) - fc_h
    d.rounded_rectangle([px(12), fy, px(12) + fc_w, fy + fc_h], radius=px(12), fill=SURF, outline=OUT)
    # 震度块
    blk = px(58)
    d.rounded_rectangle([px(22), fy + px(9), px(22) + blk, fy + px(9) + blk], radius=px(4), fill=(255, 153, 0))
    d.text((px(22) + px(20), fy + px(13)), "推定", font=font(px(7)), fill=(46, 26, 2))
    d.text((px(22) + px(19), fy + px(24)), "5弱", font=font(px(11), True), fill=(30, 16, 2))

    d.text((px(90), fy + px(11)), "最新震中", font=font(px(7.5), True), fill=PRIM)
    d.text((px(136), fy + px(11)), "32s 前", font=font(px(7.5), True), fill=ON_VAR)
    d.text((px(90), fy + px(24)), "广西 河池 巴马县", font=font(px(10.5), True), fill=ON_SURF)
    d.text((px(90), fy + px(42)), "M5.4 · 深10km · 06:11:40 · 距你 240km",
           font=font(px(7.5), True), fill=ON_VAR)

    # 波形
    wx0, wx1 = px(22), px(12) + fc_w - px(12)
    wy0, wy1 = fy + px(76), fy + px(76) + px(66)
    d.rectangle([wx0, wy0, wx1, wy1], fill=mix(SURF_CH2, SURF, 0.35))
    mid = (wy0 + wy1) / 2
    d.line([(wx0, mid), (wx1, mid)], fill=OUTV)
    tp, ts = 240 / 6.1, 240 / 3.5          # 均匀速度模型
    span = max(ts * 1.9, 40.0) if ts <= 90 else (ts * 1.45 if ts <= 300 else ts * 1.28)
    elapsed = 32.6
    play = min(elapsed, span)
    xp = wx0 + (tp / span) * (wx1 - wx0)
    xs_ = wx0 + (ts / span) * (wx1 - wx0)
    pxp = wx0 + (play / span) * (wx1 - wx0)
    d.rectangle([pxp, wy0, wx1, wy1], fill=mix(SURF, SURF_CH2, 0.55))
    d.rectangle([xp, wy0, xs_, wy1], fill=mix(C2, SURF, 0.07))
    d.rectangle([xs_, wy0, wx1, wy1], fill=mix(C5U, SURF, 0.06))

    def env(t):
        a = 0.0
        if t >= tp:
            dd = t - tp
            a += 0.22 * (1 - math.exp(-dd * 2.6)) * math.exp(-dd / 4.0)
        if t >= ts:
            dd = t - ts
            a += (1 - math.exp(-dd * 1.8)) * math.exp(-dd / 13.0)
        return a

    peak = max(env(span * i / 200.0) for i in range(201))
    amp = min(1.0, max(0.20, 0.22 + 0.16 * math.log10(max(2.0, 1.0))))
    pts = []
    for i in range(0, 700):
        t = span * i / 700.0
        e = env(t) / peak
        car = (math.sin(t * 8.9) * 0.58 + math.sin(t * 14.7 + 1.1) * 0.26
               + math.sin(t * 23.3 + 2.4) * 0.10 + math.sin(t * 3.7) * 0.12)
        y = mid - e * car * amp * (wy1 - wy0) * 0.46
        pts.append((wx0 + (wx1 - wx0) * i / 700.0, y))
    d.line(pts, fill=PRIM, width=max(1, int(px(1.1))))
    d.line([(xp, wy0), (xp, wy1)], fill=C2, width=1)
    d.line([(xs_, wy0), (xs_, wy1)], fill=C5U, width=1)
    d.text((xp + px(2), wy0 - px(9)), "P", font=font(px(7.5), True), fill=C2)
    d.text((xs_ + px(2), wy0 - px(9)), "S", font=font(px(7.5), True), fill=C5U)
    d.text((wx0 + px(3), wy0 - px(9)), "推定波形 · 非实测台站", font=font(px(7)), fill=ON_VAR)
    d.text((wx1 - px(118), wy0 - px(9)), "P 7s 后 · S 37s 后", font=font(px(7), True), fill=ON_VAR)
    d.line([(pxp, wy0), (pxp, wy1)], fill=(200, 208, 206))
    d.text((pxp - px(8), wy1 + px(1)), "33s", font=font(px(6.5), True), fill=ON_VAR)
    for tk in (40, 80):
        d.text((wx0 + (tk / span) * (wx1 - wx0) - px(6), wy1 + px(1)), "%ds" % tk,
               font=font(px(6.5), True), fill=ON_VAR)

    # P / S 状态行
    yy = fy + px(150)
    d.rectangle([px(22), yy, px(36), yy + px(14)], fill=mix(C2, SURF, 0.22))
    d.text((px(25), yy + px(1)), "P", font=font(px(7), True), fill=C2)
    d.text((px(39), yy + px(1)), "7s 后", font=font(px(7.5), True), fill=C2)
    d.rectangle([px(96), yy, px(110), yy + px(14)], fill=mix(C5U, SURF, 0.22))
    d.text((px(99), yy + px(1)), "S", font=font(px(7), True), fill=C5U)
    d.text((px(113), yy + px(1)), "37s 后", font=font(px(7.5), True), fill=C5U)
    d.text((px(12) + fc_w - px(150), yy + px(1)), "峰值 386gal", font=font(px(7.5), True), fill=ON_VAR)
    d.rounded_rectangle([px(12) + fc_w - px(80), yy - px(1), px(12) + fc_w - px(12), yy + px(15)],
                        radius=px(3), fill=(0, 65, 255))
    d.text((px(12) + fc_w - px(76), yy + px(1)), "此处 3 · 2gal", font=font(px(7), True), fill=(240, 245, 250))

    # ---- 筛选条 ----
    fb_h = px(104)
    d.rounded_rectangle([px(12), fb_bottom, px(12) + px(342), fb_bottom + fb_h],
                        radius=px(12), fill=SURF, outline=OUTV)
    x, y = px(22), fb_bottom + px(9)
    d.text((x, y + px(5)), "时间", font=font(px(8)), fill=ON_VAR)
    x += px(38)
    for lab, on in [("1h", 0), ("6h", 0), ("24h", 1), ("7d", 0)]:
        x += chip(x, y, lab, on)
    x, y = px(22), fb_bottom + px(38)
    d.text((x, y + px(5)), "震级", font=font(px(8)), fill=ON_VAR)
    x += px(38)
    for lab, on in [("全部", 1), ("≥3.0", 0), ("≥4.5", 0), ("≥6.0", 0)]:
        x += chip(x, y, lab, on)
    x, y = px(22), fb_bottom + px(67)
    d.text((x, y + px(5)), "图层", font=font(px(8)), fill=ON_VAR)
    x += px(38)
    for lab, on in [("震度场", 1), ("国界", 1), ("经纬网", 1), ("城市", 0)]:
        x += chip(x, y, lab, on)

    # ---- 侧栏 ----
    pxx, pyy = W - pm - panelw, pm
    d.rounded_rectangle([pxx + px(5), pyy + px(5), W - pm + px(5), H - pm + px(5)], fill=(6, 9, 8))
    d.rounded_rectangle([pxx, pyy, W - pm, H - pm], radius=px(16), fill=SURF_CH, outline=OUTV)
    d.rectangle([pxx + px(2), pyy + px(2), W - pm - px(2), pyy + px(52)], fill=SURF_CH)
    tx = pxx + px(6)
    for lab, on in [("实时", 1), ("历史", 0), ("推测", 0), ("设置", 0)]:
        if on:
            d.rounded_rectangle([tx, pyy + px(6), tx + px(54), pyy + px(46)], radius=px(8), fill=PRIM_C)
        c = PRIM if on else ON_VAR
        d.ellipse([tx + px(19), pyy + px(11), tx + px(35), pyy + px(27)], outline=c, width=2)
        d.text((tx + px(19), pyy + px(30)), lab, font=font(px(8)), fill=c)
        tx += px(54)
    d.text((W - pm - px(30), pyy + px(16)), "✕", font=font(px(11), True), fill=ON_VAR)
    d.line([(pxx, pyy + px(52)), (W - pm, pyy + px(52))], fill=OUTV)

    # 最新监测卡
    cy = pyy + px(52)
    d.rectangle([pxx + px(2), cy, W - pm - px(2), cy + px(196)], fill=SURF_CH2)
    d.ellipse([pxx + px(12), cy + px(11), pxx + px(18), cy + px(17)], fill=PRIM)
    d.text((pxx + px(23), cy + px(8)), "最新监测 · 32s 前", font=font(px(7.5), True), fill=PRIM)
    d.text((W - pm - px(48), cy + px(8)), "CENC", font=font(px(7.5), True), fill=ON_VAR)
    d.rounded_rectangle([pxx + px(12), cy + px(28), pxx + px(66), cy + px(82)], radius=px(4), fill=(46, 38, 20))
    d.rounded_rectangle([pxx + px(12), cy + px(28), pxx + px(66), cy + px(82)], radius=px(4), outline=(240, 152, 75))
    d.text((pxx + px(22), cy + px(38)), "5.4", font=font(px(13), True), fill=(240, 152, 75))
    d.text((pxx + px(38), cy + px(66)), "M", font=font(px(6.5), True), fill=(190, 160, 130))
    d.text((pxx + px(76), cy + px(28)), "广西 河池 巴马县", font=font(px(10), True), fill=ON_SURF)
    d.text((pxx + px(76), cy + px(48)), "M5.4 · 深 10 km · 06:11:40", font=font(px(7.5), True), fill=ON_VAR)
    d.text((pxx + px(76), cy + px(62)), "24.90N 107.60E · 距你 240 km", font=font(px(7.5), True), fill=ON_VAR)
    bx = W - pm - px(66)
    d.rounded_rectangle([bx, cy + px(28), bx + px(54), cy + px(82)], radius=px(4), fill=(255, 153, 0))
    d.text((bx + px(14), cy + px(32)), "推定", font=font(px(7)), fill=(46, 26, 2))
    d.text((bx + px(11), cy + px(44)), "5弱", font=font(px(12), True), fill=(30, 16, 2))
    d.text((bx + px(9), cy + px(66)), "M5.4", font=font(px(6.5), True), fill=(46, 26, 2))

    yy = cy + px(92)
    d.rectangle([pxx + px(12), yy, pxx + px(26), yy + px(14)], fill=mix(C2, SURF_CH2, 0.22))
    d.text((pxx + px(15), yy + px(1)), "P", font=font(px(7), True), fill=C2)
    d.text((pxx + px(30), yy + px(1)), "7s 后", font=font(px(7.5), True), fill=C2)
    d.rectangle([pxx + px(96), yy, pxx + px(110), yy + px(14)], fill=mix(C5U, SURF_CH2, 0.22))
    d.text((pxx + px(99), yy + px(1)), "S", font=font(px(7), True), fill=C5U)
    d.text((pxx + px(114), yy + px(1)), "37s 后", font=font(px(7.5), True), fill=C5U)
    d.text((W - pm - px(128), yy + px(1)), "此处推定 3 · 2gal", font=font(px(7.5), True), fill=(0, 65, 255))

    # P/S 进度条
    by = cy + px(114)
    d.rectangle([pxx + px(12), by, W - pm - px(12), by + px(6)], fill=SURF_CH)
    d.rectangle([pxx + px(12), by, pxx + px(12) + (W - pm - pxx - px(24)) * 0.72, by + px(6)], fill=mix(C2, SURF_CH2, 0.5))
    d.line([(pxx + px(12) + (W - pm - pxx - px(24)) * 0.78, by),
            (pxx + px(12) + (W - pm - pxx - px(24)) * 0.78, by + px(6))], fill=(220, 226, 224), width=2)

    # 列表
    yy = cy + px(134)
    d.line([(pxx, yy), (W - pm, yy)], fill=OUTV)
    d.text((pxx + px(12), yy + px(10)), "实时观测", font=font(px(11), bold=True), fill=ON_SURF)
    d.text((pxx + px(12), yy + px(30)), "最后同步 06:12 · 60s · 212 条", font=font(px(7.5)), fill=ON_VAR)
    yy += px(52)
    rows = [(5.4, "广西 河池 巴马县", "06:11", "烈Ⅵ"), (6.8, "日本 本州东岸近海", "05:40", "震度6弱"),
            (5.6, "爪哇岛以南", "05:41", None),
            (5.1, "四川阿坝州", "05:42", None), (4.8, "台湾花莲", "05:43", "烈Ⅳ"),
            (4.4, "千叶县东方海域", "05:44", None), (3.9, "北海道东部", "05:45", "震度3")]
    for m, name, ts, badge in rows:
        if yy > H - px(60):
            break
        d.text((pxx + px(12), yy + px(4)), "%.1f" % m, font=font(px(11), True), fill=magcol(m))
        d.text((pxx + px(48), yy + px(3)), name, font=font(px(9)), fill=ON_SURF)
        d.text((pxx + px(48), yy + px(19)), ts + " · 32km", font=font(px(7.5), True), fill=ON_VAR)
        if badge:
            fs = font(px(7), True)
            tw = d.textlength(badge, font=fs) + px(8)
            d.rounded_rectangle([W - pm - px(16) - tw, yy + px(9), W - pm - px(16), yy + px(24)],
                                radius=px(3), outline=TER)
            d.text((W - pm - px(16) - tw + px(4), yy + px(11)), badge, font=fs, fill=TER)
        yy += px(38)
        d.line([(pxx + px(10), yy), (W - pm - px(10), yy)], fill=OUTV)

    for i in range(9):
        d.ellipse([pxx - px(13), pyy + (H - pm * 2) / 2 - px(18) + i * px(4),
                   pxx - px(10), pyy + (H - pm * 2) / 2 - px(15) + i * px(4)], fill=OUT)

    out = ROOT / ("tools/out/preview.png" if zoom <= 1.0 else "tools/out/preview_zoom.png")
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out)
    print(out)


if __name__ == "__main__":
    main()