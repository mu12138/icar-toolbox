#!/usr/bin/env python3
"""生成岁岁长安工具箱的启动图标（黑底 + 白色 SSc 车标齿轮）。"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
SRC = Path(__file__).resolve().parent / "icon_source.webp"
SIZES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}
FG_SIZES = {
    "mipmap-mdpi": 108,
    "mipmap-hdpi": 162,
    "mipmap-xhdpi": 216,
    "mipmap-xxhdpi": 324,
    "mipmap-xxxhdpi": 432,
}


def load_logo():
    """从原图提取白色标志区域为透明底白色 RGBA。"""
    gray = Image.open(SRC).convert("L")
    a = np.asarray(gray).astype(np.float32)
    alpha = np.clip((a - 32.0) * 255.0 / (215.0 - 32.0), 0, 255).astype(np.uint8)
    ys, xs = np.where(alpha > 8)
    alpha = alpha[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    rgba = np.zeros((alpha.shape[0], alpha.shape[1], 4), dtype=np.uint8)
    rgba[..., 0:3] = 255
    rgba[..., 3] = alpha
    return Image.fromarray(rgba, "RGBA")


def scale_logo(logo, width):
    height = max(1, round(logo.height * width / logo.width))
    return logo.resize((width, height), Image.LANCZOS)


def make_icon(logo, size, round_icon=False):
    scale = 4
    big = size * scale
    canvas = Image.new("RGBA", (big, big), (0, 0, 0, 255))

    mark = scale_logo(logo, int(round(big * 0.84)))
    canvas.alpha_composite(mark, ((big - mark.width) // 2, (big - mark.height) // 2))

    mask = Image.new("L", (big, big), 0)
    draw = ImageDraw.Draw(mask)
    if round_icon:
        draw.ellipse((0, 0, big - 1, big - 1), fill=255)
    else:
        draw.rounded_rectangle((0, 0, big - 1, big - 1), radius=int(big * 0.22), fill=255)
    canvas.putalpha(mask)
    return canvas.resize((size, size), Image.LANCZOS)


def make_foreground(logo, size):
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    mark = scale_logo(logo, max(1, int(round(size * 64.0 / 108.0))))
    canvas.alpha_composite(mark, ((size - mark.width) // 2, (size - mark.height) // 2))
    return canvas


def main():
    logo = load_logo()
    for folder, size in SIZES.items():
        out_dir = RES / folder
        out_dir.mkdir(parents=True, exist_ok=True)
        make_icon(logo, size, False).save(out_dir / "ic_launcher.png")
        make_icon(logo, size, True).save(out_dir / "ic_launcher_round.png")
    for folder, size in FG_SIZES.items():
        out_dir = RES / folder
        out_dir.mkdir(parents=True, exist_ok=True)
        make_foreground(logo, size).save(out_dir / "ic_launcher_foreground.png")
    print("icons generated:", ", ".join(str(v) for v in SIZES.values()))


if __name__ == "__main__":
    main()
