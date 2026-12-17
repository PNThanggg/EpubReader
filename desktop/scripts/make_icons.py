"""Draws the app icon (cinnabar seal with 書 on paper) and writes icon.png, icon-256.png, icon.ico, AppIcon.icns.

Needs Pillow; AppIcon.icns needs macOS `iconutil`. Run from anywhere:
    python3 desktop/scripts/make_icons.py
"""
import pathlib
import shutil
import subprocess
import tempfile

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "app" / "assets" / "icon"
FONT = ROOT / "app" / "assets" / "fonts" / "noto_serif_cjk_subset.otf"
PAPER = (241, 235, 223, 255)
CINNABAR = (168, 56, 42, 255)
SEAL_PAPER = (250, 243, 230, 255)
S = 1024


def draw() -> Image.Image:
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # macOS-style rounded square of paper (824 px body inside a 1024 canvas).
    m = 100
    d.rounded_rectangle([m, m, S - m, S - m], radius=185, fill=PAPER)
    # Seal, drawn upright on its own layer then tilted −4°.
    seal = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(seal)
    side = 560
    x0 = (S - side) // 2
    sd.rounded_rectangle([x0, x0, x0 + side, x0 + side], radius=int(side * 0.06), fill=CINNABAR)
    inset = int(side * 0.07)
    sd.rounded_rectangle(
        [x0 + inset, x0 + inset, x0 + side - inset, x0 + side - inset],
        radius=int(side * 0.03),
        outline=SEAL_PAPER,
        width=int(side * 0.025),
    )
    font = ImageFont.truetype(str(FONT), int(side * 0.62))
    sd.text((S / 2, S / 2), "書", font=font, fill=SEAL_PAPER, anchor="mm")
    seal = seal.rotate(4, resample=Image.BICUBIC, center=(S / 2, S / 2))
    img.alpha_composite(seal)
    return img


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    icon = draw()
    icon.save(OUT / "icon.png")
    icon.resize((256, 256), Image.LANCZOS).save(OUT / "icon-256.png")
    icon.save(OUT / "icon.ico", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
    if shutil.which("iconutil"):
        with tempfile.TemporaryDirectory() as tmp:
            iconset = pathlib.Path(tmp) / "AppIcon.iconset"
            iconset.mkdir()
            for size in (16, 32, 128, 256, 512):
                icon.resize((size, size), Image.LANCZOS).save(iconset / f"icon_{size}x{size}.png")
                icon.resize((size * 2, size * 2), Image.LANCZOS).save(iconset / f"icon_{size}x{size}@2x.png")
            subprocess.run(["iconutil", "-c", "icns", str(iconset), "-o", str(OUT / "AppIcon.icns")], check=True)
    print("icons written to", OUT)


if __name__ == "__main__":
    main()
