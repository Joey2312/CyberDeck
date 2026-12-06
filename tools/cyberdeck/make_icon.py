"""CyberDeck adaptive launcher icon: void tile, chamfered handheld outline in cyan, D-pad, screen, one magenta button.
Usage: python make_cyberdeck_icon.py <res dir>"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

RES = Path(sys.argv[1])
SS = 8  # supersampling per dp-unit at xxxhdpi
UNIT = 4 * SS  # px per icon unit (108 units) at xxxhdpi, supersampled
DENS = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

THEMES = {
    "": dict(bg=(5, 1, 13, 255), ink=(0, 240, 255, 255), dim=(0, 240, 255, 64), hot=(255, 42, 109, 255)),
    "_light": dict(bg=(242, 247, 250, 255), ink=(0, 120, 134, 255), dim=(0, 120, 134, 46), hot=(214, 22, 86, 255)),
}


def u(v):
    return round(v * UNIT)


def chamfer(x0, y0, x1, y1, c):
    """Cyber chamfer: top-left and bottom-right corners cut by c."""
    return [(u(x0 + c), u(y0)), (u(x1), u(y0)), (u(x1), u(y1 - c)), (u(x1 - c), u(y1)), (u(x0), u(y1)), (u(x0), u(y0 + c))]


def foreground(t):
    im = Image.new("RGBA", (u(108), u(108)), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Handheld body, inside the 66-unit safe circle.
    body = chamfer(25, 37, 83, 71, 8)
    d.polygon(body, fill=t["dim"], outline=t["ink"], width=u(2.6))
    # Screen.
    d.rectangle([u(44), u(45), u(64), u(63)], fill=t["ink"])
    d.rectangle([u(46.4), u(47.4), u(61.6), u(60.6)], fill=t["bg"])
    d.rectangle([u(48.5), u(49.5), u(56), u(51.5)], fill=t["ink"])
    # D-pad.
    d.rectangle([u(31), u(52.6), u(39), u(55.4)], fill=t["ink"])
    d.rectangle([u(33.6), u(50), u(36.4), u(58)], fill=t["ink"])
    # Buttons: one magenta, one accent (squares, not circles).
    d.rectangle([u(70), u(48.5), u(74), u(52.5)], fill=t["hot"])
    d.rectangle([u(70), u(56), u(74), u(60)], fill=t["ink"])
    return im


for suffix, t in THEMES.items():
    fg = foreground(t)
    bg = Image.new("RGBA", fg.size, t["bg"])
    for dens, px in DENS.items():
        out = RES / f"mipmap-{dens}"
        fg.resize((px, px), Image.LANCZOS).save(out / f"ic_launcher_foreground{suffix}.png")
        bg.resize((px, px), Image.LANCZOS).save(out / f"ic_launcher_background{suffix}.png")
    preview = Image.alpha_composite(bg, fg).resize((432, 432), Image.LANCZOS)
    preview.save(Path(__file__).with_name(f"cyberdeck_icon{suffix or '_dark'}.png"))
print("ok")
