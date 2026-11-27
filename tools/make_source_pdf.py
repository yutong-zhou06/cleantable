# -*- coding: utf-8 -*-
"""生成软著登记用《源程序》鉴别材料 PDF。

规则（一般交存）：
  - 提交源程序「前连续的 30 页」和「后连续的 30 页」，共 60 页；
  - 每页不少于 50 行源代码；
  - 页眉：软件名称 + 版本号（如「执课课表软件 V1.0」）；页脚页码。

实现：把 app/src/main 下全部 .kt 源码按路径顺序拼接 → 按 50 行/页切页
→ 取前 30 页与后 30 页 → 生成自包含 HTML → 用 Edge 无头打印为 PDF。
"""
import os
import glob
import html
import subprocess

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
SOFT_NAME = "执课课表软件"
VERSION = "V1.0"
LINES_PER_PAGE = 50
FRONT_PAGES = 30
BACK_PAGES = 30
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"


def collect_lines():
    src_root = os.path.join(ROOT, "app", "src", "main")
    files = sorted(glob.glob(os.path.join(src_root, "**", "*.kt"), recursive=True))
    lines = []
    for p in files:
        rel = os.path.relpath(p, ROOT).replace("\\", "/")
        lines.append("// ===== " + rel + " =====")
        try:
            with open(p, "r", encoding="utf-8") as f:
                lines.extend(f.read().splitlines())
        except Exception as e:  # noqa
            lines.append("// (read error: %s)" % e)
        lines.append("")
    return files, lines


def paginate(lines):
    front = lines[: FRONT_PAGES * LINES_PER_PAGE]
    back = lines[-BACK_PAGES * LINES_PER_PAGE:]
    pages = [front[i:i + LINES_PER_PAGE] for i in range(0, len(front), LINES_PER_PAGE)]
    pages += [back[i:i + LINES_PER_PAGE] for i in range(0, len(back), LINES_PER_PAGE)]
    return pages


CSS = (
    "@page { size: A4; margin: 12mm 12mm 10mm 12mm; }"
    "* { box-sizing: border-box; }"
    "body { margin:0; background:#fff; }"
    ".page { height: 258mm; overflow: hidden; page-break-after: always; }"
    ".page:last-child { page-break-after: auto; }"
    ".hdr { text-align:center; font-size:11px; color:#333;"
    " font-family:'Microsoft YaHei','SimSun',serif; height:14mm; line-height:14mm;"
    " border-bottom:0.6px solid #999; margin-bottom:3mm; }"
    ".code { font-family:'Consolas','Courier New',monospace; font-size:9.5px;"
    " line-height:1.4; margin:0; white-space:pre-wrap; word-break:break-all; color:#111; }"
    ".ftr { text-align:center; font-size:9px; color:#666; margin-top:2mm; }"
)


def build_html(pages):
    parts = []
    total = len(pages)
    for idx, pg in enumerate(pages, 1):
        body = "\n".join(html.escape(l) if l.strip() else "&nbsp;" for l in pg)
        parts.append(
            '<div class="page"><div class="hdr">%s %s</div>'
            '<pre class="code">%s</pre>'
            '<div class="ftr">%d / %d</div></div>' % (SOFT_NAME, VERSION, body, idx, total)
        )
    return (
        "<!doctype html><html><head><meta charset='utf-8'><style>" + CSS +
        "</style></head><body>" + "".join(parts) + "</body></html>"
    )


def main():
    files, lines = collect_lines()
    pages = paginate(lines)
    out_dir = os.path.join(ROOT, "docs", "软著")
    os.makedirs(out_dir, exist_ok=True)
    html_path = os.path.join(out_dir, "_源程序_tmp.html")
    with open(html_path, "w", encoding="utf-8") as f:
        f.write(build_html(pages))
    out_pdf = os.path.join(out_dir, "%s%s-源程序.pdf" % (SOFT_NAME, VERSION))
    url = "file:///" + html_path.replace("\\", "/")
    subprocess.run(
        [EDGE, "--headless=new", "--disable-gpu", "--no-pdf-header-footer",
         "--print-to-pdf=" + out_pdf, url],
        check=True, capture_output=True,
    )
    print("files=%d lines=%d pages=%d" % (len(files), len(lines), len(pages)))
    print("PDF:", out_pdf)
    print("size:", os.path.getsize(out_pdf))


if __name__ == "__main__":
    main()
