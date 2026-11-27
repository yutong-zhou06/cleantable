# -*- coding: utf-8 -*-
"""把真机截图整理成《执课课表软件 V1.0 用户手册》用的 16 张插图。

做三件事：
1. 按手册顺序重命名归档到 docs/软著/screenshots/；
2. 隐私脱敏：课程编辑窗口里的教师姓名 → 「X老师」；
3. 同一张周课表菜单截图复制两份，分别给「导入课表文件」「导出课表文件」加红框标记。

输入：C:\\Users\\yutongzhou\\Pictures\\手册\\*.jpg（13 张）
      C:\\Users\\yutongzhou\\Pictures\\Screenshots\\（2 张补充）
输出：docs/软著/screenshots/01_*.png ... 16_*.png
"""
import os
from PIL import Image, ImageDraw, ImageFont

HOME = os.path.expanduser("~")
SRC = os.path.join(HOME, "Pictures", "手册")
SHOTS = os.path.join(HOME, "Pictures", "Screenshots")
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "docs", "软著", "screenshots")
OUT = os.path.normpath(OUT)
os.makedirs(OUT, exist_ok=True)

# 手册序号 -> (来源目录, 源文件名, 输出文件名)
MAP = {
    1: (SRC, "6efb0d50a92c83c333745330af734390.jpg", "01_安装确认.png"),
    2: (SRC, "557195b945d12f7083254df75d5849bd.jpg", "02_周课表.png"),
    3: (SHOTS, "屏幕截图 2026-09-19 185552.png", "03_课表管理.png"),
    4: (SRC, "a71b477d953b4427e3440bfb70df4b99.jpg", "04_已添加课程.png"),
    5: (SRC, "1942b4f2c286ad8be943a4e89fbd7b28.jpg", "05_设置.png"),
    6: (SRC, "a8c2906b9681baaba3b03b747e1c65ce.jpg", "06_跳转周次.png"),
    7: (SRC, "4987d4b8efdd9e6bb98507ec14277d28.jpg", "07_添加课程.png"),
    8: (SRC, "43886c79b1c0b37ff4c30c61ffc615c1.jpg", "08_课程编辑.png"),
    9: (SRC, "618cbf6a7dc9f4a221552f8930ac3570.jpg", "09_学期设置.png"),
    10: (SRC, "2e9188a2d198816cff4bf215966854cf.jpg", "10_每节课时间.png"),
    11: (SRC, "fafca796feccefbe75884f8809077ddc.jpg", "11_课表背景.png"),
    12: (SRC, "adb36450a109fdf998305579a75e4f87.jpg", "12_主题切换.png"),
    13: (SRC, "37267682cab9e5eec7218eb4e4789614.jpg", "13_教务导入.png"),
    14: (SRC, "444d3ab93ae2708192727208cc2db4e0.jpg", "14_导入文件.png"),   # 加标记：导入课表文件
    15: (SRC, "444d3ab93ae2708192727208cc2db4e0.jpg", "15_导出文件.png"),   # 加标记：导出课表文件
    16: (SHOTS, "屏幕截图 2026-09-18 155356.png", "16_桌面小组件.png"),
}

FONT_PATH = "C:/Windows/Fonts/msyh.ttc"
RED = (217, 48, 37)
TARGET_W = 760          # 输出宽度上限（不放大）
MENU_X0, MENU_X1 = 700, 1015   # 菜单文字所在横向范围


def font(size):
    return ImageFont.truetype(FONT_PATH, size)


def text_bbox(img, box, thr=135):
    """在 box 内找深色文字的像素包围盒"""
    x0, y0, x1, y1 = box
    px = img.load()
    minx, miny, maxx, maxy = None, None, None, None
    for y in range(y0, y1):
        for x in range(x0, x1):
            r, g, b = px[x, y][:3]
            if r < thr and g < thr and b < thr:
                if minx is None or x < minx:
                    minx = x
                if maxx is None or x > maxx:
                    maxx = x
                if miny is None or y < miny:
                    miny = y
                if maxy is None or y > maxy:
                    maxy = y
    return (minx, miny, maxx, maxy)


def menu_bands(img):
    """返回菜单项的 (y_top, y_bottom, x0, x1)。

    注意：顶部工具栏的 ☰/⚙/⋮ 图标也落在扫描范围内，会被当成一行；
    菜单项文字至少 4 个汉字（≥140px 宽），据此过滤掉图标行。
    """
    px = img.load()
    rows = []
    for y in range(200, img.height - 100):
        dark = any(
            all(c < 135 for c in px[x, y][:3]) for x in range(MENU_X0, MENU_X1, 3)
        )
        rows.append(dark)
    bands, start, gap = [], None, 0
    for i, d_ in enumerate(rows):
        if d_:
            if start is None:
                start = i
            gap = 0
        else:
            if start is not None:
                gap += 1
                if gap > 26:
                    bands.append((start + 200, i + 200 - gap))
                    start = None
    if start is not None:
        bands.append((start + 200, len(rows) + 200))

    out = []
    for a, b in bands:
        if a < 340:            # 顶部工具栏（☰ ⚙ ⋮）在菜单面板之上，直接丢弃
            continue
        xs = [x for x in range(MENU_X0 - 60, MENU_X1 + 40)
              for y in range(a, b + 1) if all(c < 135 for c in px[x, y][:3])]
        if xs and max(xs) - min(xs) >= 140:       # 过滤掉窄的图标行
            out.append((a, b, min(xs), max(xs)))
    return out


def text_bands(img, box, thr=140, gap=6):
    """按行扫描 box，返回 [(y0, y1, x0, x1), ...] 每段文字的包围盒"""
    x0, y0, x1, y1 = box
    px = img.load()
    flags, bands, start, g = [], [], None, 0
    for y in range(y0, y1):
        dark = any(all(c < thr for c in px[x, y][:3]) for x in range(x0, x1, 2))
        flags.append((y, dark))
    for y, dark in flags:
        if dark:
            if start is None:
                start = y
            g = 0
        else:
            if start is not None:
                g += 1
                if g > gap:
                    bands.append((start, y - g))
                    start = None
    if start is not None:
        bands.append((start, y1))
    out = []
    for a, b in bands:
        xs = [x for x in range(x0, x1) for yy in range(a, b + 1)
              if all(c < thr for c in px[x, yy][:3])]
        if xs:
            out.append((a, b, min(xs), max(xs)))
    return out


def mask_teacher(img):
    """把课程编辑窗口里的教师姓名替换为 X老师"""
    bands = text_bands(img, (150, 540, 560, 720))
    print("  文本行带:", bands)
    if not bands:
        print("  !! 未定位到教师姓名，跳过脱敏")
        return img
    # 教师标签 2 字、姓名 3 字 → 取最宽的一带即姓名
    y0, y1, x0, x1 = max(bands, key=lambda b: b[3] - b[2])
    px = img.load()
    dark = [px[x, y][:3] for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)
            if all(c < 110 for c in px[x, y][:3])]
    ink = tuple(sum(c[i] for c in dark) // len(dark) for i in range(3)) if dark else (60, 60, 70)
    bg = px[x1 + 140, (y0 + y1) // 2][:3]          # 同行右侧背景色
    d = ImageDraw.Draw(img)
    d.rectangle([x0 - 12, y0 - 10, x1 + 12, y1 + 10], fill=bg)
    size = int((y1 - y0) / 0.70)
    f = font(size)
    new = "X老师"
    nb = d.textbbox((0, 0), new, font=f)
    d.text((x0 + ((x1 - x0) - (nb[2] - nb[0])) // 2, y0 - int(size * 0.14)),
           new, font=f, fill=ink)
    print("  脱敏完成 -> X老师（擦除 y%d-%d，字号 %d，字色 %s）" % (y0, y1, size, ink))
    return img


def mark(img, which):
    """给周课表菜单截图加红框标记 which='导入' / '导出'"""
    bands = menu_bands(img)
    names = ["学期设置", "每节课时间", "回到本周", "导入课表文件",
             "从教务网站导入", "导出课表文件", "更新桌面小组件"]
    for i, b in enumerate(bands):
        print("  菜单行[%d] %s y%d-%d x%d-%d"
              % (i, names[i] if i < len(names) else "?", b[0], b[1], b[2], b[3]))
    if len(bands) < 6:
        print("  !! 菜单项不足，跳过标记")
        return img
    idx = 3 if which == "导入" else 5
    y0, y1, mx0, mx1 = bands[idx]
    d = ImageDraw.Draw(img)
    rx0, rx1 = mx0 - 30, mx1 + 30
    ry0, ry1 = y0 - 26, y1 + 26
    d.rounded_rectangle([rx0, ry0, rx1, ry1], radius=18, outline=RED, width=7)

    label = "导入" if which == "导入" else "导出"
    f = font(58)
    tb = d.textbbox((0, 0), label, font=f)
    tw, th = tb[2] - tb[0], tb[3] - tb[1]
    bw, bh = tw + 60, th + 46
    bx1 = rx0 - 40
    bx0 = bx1 - bw
    by = (ry0 + ry1) // 2 - bh // 2
    if bx0 < 12:                       # 左边放不下就放到红框上方
        bx0, bx1 = rx0, rx0 + bw
        by = ry0 - bh - 16
    d.rounded_rectangle([bx0, by, bx1, by + bh], radius=18, fill=(255, 255, 255),
                        outline=RED, width=6)
    d.text((bx0 + 30 - tb[0], by + 23 - tb[1]), label, font=f, fill=RED)
    print("  标记完成:", label, "-> 红框 y%d-%d x%d-%d" % (ry0, ry1, rx0, rx1))
    return img


def save(img, name):
    if img.width > TARGET_W:
        h = round(img.height * TARGET_W / img.width)
        img = img.resize((TARGET_W, h), Image.LANCZOS)
    p = os.path.join(OUT, name)
    img.save(p, "PNG", optimize=True)
    print("  ->", os.path.basename(p), img.size, "%d KB" % (os.path.getsize(p) // 1024))


for n in sorted(MAP):
    src_dir, src_name, out_name = MAP[n]
    src = os.path.join(src_dir, src_name)
    print("[%02d] %s" % (n, src_name))
    img = Image.open(src).convert("RGB")
    if n == 8:
        img = mask_teacher(img)
    elif n in (14, 15):
        img = mark(img, "导入" if n == 14 else "导出")
    save(img, out_name)

print("\n完成，输出目录:", OUT)
