# -*- coding: utf-8 -*-
import csv
import re
from pathlib import Path

csv_path = Path(
    r"C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores"
    r"\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files\internal\sanguoyanyi-officers-batch.csv"
)
content_path = Path(r"e:\android\ThreeKing\app\src\main\java\com\example\threeking\domain\Content.kt")
out_csv = Path(
    r"C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores"
    r"\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files\internal\sanguoyanyi-officers-applied.csv"
)

female = {"貂蝉", "孙尚香", "祝融", "吴国太", "黄月英", "大乔", "小乔", "蔡夫人", "甘夫人", "糜夫人"}
female_ids = {"diao_chan", "sun_shangxiang", "zhu_rong", "wu_guotai", "da_qiao", "xiao_qiao"}

text = content_path.read_text(encoding="utf-8")
existing = set(re.findall(r'officer\("([^"]+)"', text))
existing_names = set(re.findall(r'officer\("[^"]+",\s*"([^"]+)"', text))

rows = list(csv.DictReader(csv_path.open(encoding="utf-8-sig")))
kept, skipped_f, skipped_dup = [], [], []
for r in rows:
    if r["name"] in female or r["id"] in female_ids:
        skipped_f.append(r["name"])
        continue
    if r["id"] in existing or r["name"] in existing_names:
        skipped_dup.append(r["name"])
        continue
    for k in ("lead", "war", "intellect", "politics", "charm", "loyalty"):
        r[k] = str(max(20, min(96, int(r[k]))))
    if r["troop"] not in ("CAVALRY", "SPEAR", "BOW"):
        r["troop"] = "SPEAR"
    kept.append(r)

with out_csv.open("w", encoding="utf-8", newline="") as f:
    w = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
    w.writeheader()
    w.writerows(kept)


def esc(s: str) -> str:
    return s.replace("\\", "\\\\").replace('"', '\\"')


lines = []
for r in kept:
    force = "null" if not r["forceId"] else f'"{r["forceId"]}"'
    courtesy = esc(r.get("courtesy") or "")
    bio = esc(r["bio"])
    lines.append(
        f'        officer("{r["id"]}", "{esc(r["name"])}", "{courtesy}", '
        f'{r["lead"]}, {r["war"]}, {r["intellect"]}, {r["politics"]}, {r["charm"]}, '
        f'Troop.{r["troop"]}, {force}, "{r["cityId"]}", {r["loyalty"]}, "{bio}"),'
    )

marker = 'officer("pang_tong"'
idx = text.find(marker)
if idx < 0:
    raise SystemExit("marker not found")
end = text.find("\n", idx)
pline = text[idx:end]
if pline.rstrip().endswith(","):
    new_text = text[:end] + "\n" + "\n".join(lines) + text[end:]
else:
    new_text = text[:end] + ",\n" + "\n".join(lines) + text[end:]

new_total = 52 + len(kept)
new_text = new_text.replace("require(officers.size == 52)", f"require(officers.size == {new_total})")
content_path.write_text(new_text, encoding="utf-8")

ids = re.findall(r'officer\("([^"]+)"', new_text)
print("added", len(kept))
print("total", len(ids), "unique", len(set(ids)))
print("assert", new_total)
print("female_skipped", ",".join(skipped_f))
print("dup_skipped", ",".join(skipped_dup))
dups = sorted({i for i in ids if ids.count(i) > 1})
print("dup_ids", dups)
