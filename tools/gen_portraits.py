"""Generate warm paper-tone portrait placeholders as portrait_{id}.jpg."""
from __future__ import annotations

import hashlib
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi"
SIZE = 512

# P1 missing + female core (existing 14 kept as-is)
TARGETS = [
    ("xun_yu", "荀彧"),
    ("guo_jia", "郭嘉"),
    ("dian_wei", "典韦"),
    ("xu_chu", "许褚"),
    ("xiahou_dun", "夏侯惇"),
    ("xiahou_yuan", "夏侯渊"),
    ("cao_ren", "曹仁"),
    ("jia_xu", "贾诩"),
    ("yan_liang", "颜良"),
    ("wen_chou", "文丑"),
    ("zhang_he", "张郃"),
    ("tian_feng", "田丰"),
    ("lu_su", "鲁肃"),
    ("taishi_ci", "太史慈"),
    ("huang_gai", "黄盖"),
    ("cheng_pu", "程普"),
    ("lu_meng", "吕蒙"),
    ("huang_zhong", "黄忠"),
    ("wei_yan", "魏延"),
    ("pang_tong", "庞统"),
    ("zhuge_liang", "诸葛亮"),
    ("ma_chao", "马超"),
    ("fa_zheng", "法正"),
    ("xu_huang", "徐晃"),
    ("gan_ning", "甘宁"),
    ("lu_bu", "吕布"),
    ("sun_shangxiang", "孙尚香"),
    ("xiao_qiao", "小乔"),
    ("zhen_ji", "甄姬"),
    ("zhu_rong", "祝融"),
]


def tone(oid: str) -> tuple[int, int, int]:
    h = hashlib.md5(oid.encode()).hexdigest()
    r = 140 + int(h[0:2], 16) % 60
    g = 110 + int(h[2:4], 16) % 50
    b = 90 + int(h[4:6], 16) % 40
    return r, g, b


def font(size: int) -> ImageFont.ImageFont:
    for path in (
        r"C:\Windows\Fonts\msyh.ttc",
        r"C:\Windows\Fonts\simhei.ttf",
        r"C:\Windows\Fonts\simsun.ttc",
    ):
        try:
            return ImageFont.truetype(path, size)
        except OSError:
            continue
    return ImageFont.load_default()


def make(oid: str, name: str) -> None:
    path = OUT / f"portrait_{oid}.jpg"
    if path.exists() and path.stat().st_size > 20_000:
        print(f"skip existing {path.name}")
        return
    base = tone(oid)
    img = Image.new("RGB", (SIZE, SIZE), (232, 214, 180))
    draw = ImageDraw.Draw(img)
    # paper texture stripes
    for y in range(0, SIZE, 8):
        shade = 220 - (y % 24)
        draw.line((0, y, SIZE, y), fill=(shade, shade - 12, shade - 30))
    # circular bust panel
    margin = 48
    draw.ellipse(
        (margin, margin, SIZE - margin, SIZE - margin),
        fill=base,
        outline=(90, 60, 40),
        width=6,
    )
    # inner ring
    draw.ellipse(
        (margin + 18, margin + 18, SIZE - margin - 18, SIZE - margin - 18),
        outline=(245, 230, 200),
        width=3,
    )
    title = font(96 if len(name) <= 2 else 72)
    # center name
    bbox = draw.textbbox((0, 0), name, font=title)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    draw.text(
        ((SIZE - tw) / 2, (SIZE - th) / 2 - 10),
        name,
        fill=(250, 240, 220),
        font=title,
    )
    sub = font(28)
    label = "三国 · 官渡"
    sb = draw.textbbox((0, 0), label, font=sub)
    sw = sb[2] - sb[0]
    draw.text(((SIZE - sw) / 2, SIZE - 70), label, fill=(120, 90, 60), font=sub)
    img.save(path, "JPEG", quality=85, optimize=True)
    print(f"wrote {path.name} ({path.stat().st_size} bytes)")


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for oid, name in TARGETS:
        make(oid, name)
    print(f"done, drawable-nodpi now has {len(list(OUT.glob('portrait_*.jpg')))} portraits")


if __name__ == "__main__":
    main()
