"""Export the 225 officers and the 42+10+8 site list. Read-only on Content.kt."""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CONTENT = ROOT / "app/src/main/java/com/example/threeking/domain/Content.kt"
STORE = Path(r"C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files")

LAND = [
    (0.04, 0.20), (0.12, 0.08), (0.26, 0.04), (0.42, 0.05), (0.58, 0.06), (0.72, 0.08),
    (0.80, 0.12), (0.88, 0.16), (0.84, 0.24), (0.90, 0.32), (0.84, 0.40), (0.90, 0.50),
    (0.86, 0.58), (0.93, 0.66), (0.96, 0.74), (0.90, 0.84), (0.76, 0.92), (0.60, 0.98),
    (0.46, 1.00), (0.32, 0.96), (0.18, 0.88), (0.08, 0.76), (0.03, 0.60), (0.02, 0.44),
    (0.03, 0.30),
]


def on_land(x: float, y: float) -> bool:
    poly = LAND
    inside = False
    j = len(poly) - 1
    for i in range(len(poly)):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi) + xi:
            inside = not inside
        j = i
    return inside


def force_of(token: str):
    return None if token == "null" else token.strip('"')


def main() -> None:
    text = CONTENT.read_text(encoding="utf-8")
    officers = []
    officer_re = re.compile(
        r'officer\(\s*"([^"]+)"\s*,\s*"([^"]*)"\s*,\s*"([^"]*)"\s*,\s*'
        r"(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*"
        r"Troop\.(\w+)\s*,\s*(null|\"[^\"]*\")\s*,\s*\"([^\"]+)\"\s*,\s*(\d+)\s*,\s*"
        r'"([^"]*)"\s*(?:,\s*listOf\(([^)]*)\))?\s*\)'
    )
    for m in officer_re.finditer(text):
        skills = re.findall(r'"([^"]+)"', m.group(14) or "")
        officers.append({
            "id": m.group(1),
            "name": m.group(2),
            "courtesy": m.group(3),
            "lead": int(m.group(4)),
            "war": int(m.group(5)),
            "intellect": int(m.group(6)),
            "politics": int(m.group(7)),
            "charm": int(m.group(8)),
            "troop": m.group(9),
            "forceId": force_of(m.group(10)),
            "cityId": m.group(11),
            "loyalty": int(m.group(12)),
            "bio": m.group(13),
            "skillIds": skills,
        })
    if len(officers) != 225:
        raise SystemExit(f"expected 225 officers, got {len(officers)}")
    if len({o["id"] for o in officers}) != 225:
        raise SystemExit("duplicate officer id")

    cities = []
    city_re = re.compile(
        r'city\("([^"]+)", "([^"]+)", ([0-9.]+)f, ([0-9.]+)f, (null|"[^"]*"), '
        r'\d+, \d+, \d+, \d+, \d+, \d+, "([^"]+)"(?:, tier = (\d+))?\)'
    )
    for m in city_re.finditer(text):
        cities.append({
            "id": m.group(1),
            "name": m.group(2),
            "kind": "CITY",
            "x": float(m.group(3)),
            "y": float(m.group(4)),
            "region": m.group(6),
            "tier": int(m.group(7) or 2),
            "startForce": force_of(m.group(5)),
            "note": "",
        })
    passes = []
    pass_re = re.compile(
        r'pass\("([^"]+)", "([^"]+)", ([0-9.]+)f, ([0-9.]+)f, (null|"[^"]*"), '
        r'\d+, \d+, \d+, \d+, \d+, \d+, "([^"]+)", \d+\)'
    )
    for m in pass_re.finditer(text):
        passes.append({
            "id": m.group(1),
            "name": m.group(2),
            "kind": "PASS",
            "x": float(m.group(3)),
            "y": float(m.group(4)),
            "region": m.group(6),
            "tier": 3,
            "startForce": force_of(m.group(5)),
            "note": "",
        })
    if len(cities) != 33 or len(passes) != 7:
        raise SystemExit(f"parsed cities={len(cities)} passes={len(passes)}")

    extra_cities = [
        ("xiangping", "襄平", 0.84, 0.18, "liaodong", 2, "辽东"),
        ("beiping", "北平", 0.68, 0.10, "you", 2, "幽州北境"),
        ("wuwei", "武威", 0.10, 0.27, "liang", 3, "河西"),
        ("chaisang", "柴桑", 0.64, 0.66, "yang", 2, "江州上游"),
        ("wuling", "武陵", 0.46, 0.80, "jing", 2, "荆南"),
        ("lingling", "零陵", 0.48, 0.90, "jing", 3, "荆南"),
        ("zitong", "梓潼", 0.18, 0.68, "yi", 3, "入蜀"),
        ("jiangzhou", "江州", 0.26, 0.78, "yi", 2, "巴地"),
        ("yunnan", "云南", 0.24, 0.88, "nanzhong", 3, "南中"),
    ]
    extra_passes = [
        ("sanguan", "散关", 0.22, 0.44, "sili", "陈仓道口"),
        ("qishan", "祁山", 0.18, 0.46, "liang", "陇右入汉中"),
        ("yiling", "夷陵", 0.42, 0.75, "jing", "三峡东口"),
    ]
    ports = [
        ("baima", "白马", 0.63, 0.30, "ji", "黄河渡口"),
        ("mengjin", "孟津", 0.42, 0.34, "sili", "黄河渡口"),
        ("guandu", "官渡", 0.55, 0.33, "yan", "黄河渡口"),
        ("xiakou", "夏口", 0.60, 0.76, "jing", "汉水入江"),
        ("chibi", "赤壁", 0.56, 0.78, "jing", "长江江防"),
        ("baqiu", "巴丘", 0.50, 0.81, "jing", "洞庭入口"),
        ("caishi", "采石", 0.72, 0.68, "yang", "长江渡口"),
        ("jingkou", "京口", 0.80, 0.64, "yang", "江口"),
    ]

    def city_row(row):
        i, name, x, y, region, tier, note = row
        return {"id": i, "name": name, "kind": "CITY", "x": x, "y": y, "region": region, "tier": tier, "startForce": None, "note": note}

    def pass_row(row):
        i, name, x, y, region, note = row
        return {"id": i, "name": name, "kind": "PASS", "x": x, "y": y, "region": region, "tier": 3, "startForce": None, "note": note}

    def port_row(row):
        i, name, x, y, region, note = row
        return {"id": i, "name": name, "kind": "PORT", "x": x, "y": y, "region": region, "tier": 2, "startForce": None, "note": note}

    sites = cities + [city_row(r) for r in extra_cities] + passes + [pass_row(r) for r in extra_passes] + [port_row(r) for r in ports]
    ids = [s["id"] for s in sites]
    if len(ids) != len(set(ids)):
        raise SystemExit("duplicate site id")
    kind_count = {k: sum(1 for s in sites if s["kind"] == k) for k in ("CITY", "PASS", "PORT")}
    if kind_count != {"CITY": 42, "PASS": 10, "PORT": 8}:
        raise SystemExit(kind_count)

    off = []
    for s in sites:
        if not on_land(s["x"], s["y"]):
            off.append(s["id"])
        for dx, dy in ((0.016, 0), (-0.016, 0), (0, 0.016), (0, -0.016)):
            if not on_land(s["x"] + dx, s["y"] + dy):
                off.append(s["id"] + f"@{dx},{dy}")
    if off:
        raise SystemExit("off land or too close to coast: " + ", ".join(off))

    links: dict[str, set[str]] = {s["id"]: set() for s in sites}
    for left, right in re.findall(r'"([a-z_]+)" to "([a-z_]+)"', text):
        if left not in links or right not in links:
            raise SystemExit(f"unknown road {left}-{right}")
        links[left].add(right)
        links[right].add(left)
    extra_links = [
        ("beiping", "ye"), ("beiping", "nanpi"), ("xiangping", "beiping"), ("xiangping", "beihai"),
        ("wuwei", "anding"), ("wuwei", "tianshui"),
        ("sanguan", "changan"), ("sanguan", "tianshui"),
        ("qishan", "tianshui"), ("qishan", "yangping"),
        ("zitong", "jianmen"), ("zitong", "chengdu"),
        ("jiangzhou", "chengdu"), ("jiangzhou", "yongan"),
        ("yiling", "yongan"), ("yiling", "jiangling"),
        ("wuling", "jiangling"), ("wuling", "changsha"),
        ("lingling", "changsha"), ("lingling", "guiyang"), ("lingling", "yunnan"),
        ("yunnan", "jiangzhou"), ("yunnan", "hepu"),
        ("chaisang", "jiangxia"), ("chaisang", "lujiang"), ("chaisang", "jianye"),
        ("baima", "pingyuan"), ("baima", "puyang"),
        ("mengjin", "luoyang"), ("mengjin", "hulao"),
        ("guandu", "xuchang"), ("guandu", "chenliu"),
        ("xiakou", "jiangxia"), ("xiakou", "chibi"),
        ("chibi", "jiangling"), ("chibi", "jiangxia"),
        ("baqiu", "jiangling"), ("baqiu", "changsha"),
        ("caishi", "jianye"), ("caishi", "chaisang"),
        ("jingkou", "jianye"), ("jingkou", "wu"),
    ]
    for left, right in extra_links:
        links[left].add(right)
        links[right].add(left)
    orphans = [i for i, v in links.items() if not v]
    if orphans:
        raise SystemExit("orphans " + ",".join(orphans))
    for s in sites:
        s["links"] = sorted(links[s["id"]])

    payload = {
        "scenario": "guandu-200",
        "year": 200,
        "coord": "与旧版同一套 0..1，西小东大，北小南大。",
        "counts": kind_count,
        "sites": sites,
    }
    raw = json.dumps(payload, ensure_ascii=False, indent=2)
    repo_path = ROOT / "assets" / "map" / "sites.json"
    store_path = STORE / "internal" / "map" / "sites.json"
    repo_path.parent.mkdir(parents=True, exist_ok=True)
    store_path.parent.mkdir(parents=True, exist_ok=True)
    repo_path.write_text(raw + "\n", encoding="utf-8")
    store_path.write_text(raw + "\n", encoding="utf-8")

    officer_payload = {
        "source": "app/src/main/java/com/example/threeking/domain/Content.kt",
        "commit": "9bd096a0d7c9cdca7299ce6ebce4605479bd0194",
        "count": 225,
        "note": "原样导出，未改数值。forceId 为 null 表示在野。这一份只作底稿，第 1 期地图不读取它。",
        "officers": officers,
    }
    officer_path = STORE / "internal" / "officers" / "legacy-225.json"
    officer_path.parent.mkdir(parents=True, exist_ok=True)
    officer_path.write_text(json.dumps(officer_payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"officers {len(officers)} -> {officer_path}")
    print(f"sites {kind_count} -> {store_path}")


if __name__ == "__main__":
    main()
