# -*- coding: utf-8 -*-
import collections
import csv
import re
from pathlib import Path

text = Path(r"e:\android\ThreeKing\app\src\main\java\com\example\threeking\domain\Content.kt").read_text(
    encoding="utf-8"
)
pat = re.compile(
    r'officer\("([^"]+)",\s*"([^"]+)",\s*"([^"]*)",\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d+),\s*'
    r'Troop\.(\w+),\s*(null|"[^"]+"),\s*"([^"]+)",\s*(\d+),'
)
rows = []
for m in pat.finditer(text):
    force = "FREE" if m.group(10) == "null" else m.group(10).strip('"')
    rows.append({"id": m.group(1), "name": m.group(2), "force": force, "troop": m.group(9), "city": m.group(11)})
print("total", len(rows))
print("by_force")
for k, v in sorted(collections.Counter(r["force"] for r in rows).items(), key=lambda x: -x[1]):
    print(f"  {k}: {v}")
print("by_troop", dict(collections.Counter(r["troop"] for r in rows)))

applied = list(
    csv.DictReader(
        open(
            r"C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores"
            r"\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files\internal\sanguoyanyi-officers-applied.csv",
            encoding="utf-8",
        )
    )
)
print("applied", len(applied))
out = Path(
    r"C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores"
    r"\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files\internal\applied-ids.md"
)
lines = ["| id | 名 | 势力 | 城 | 兵种 |", "|---|---|---|---|---|"]
for r in applied:
    force = r["forceId"] or "在野"
    lines.append(f"| `{r['id']}` | {r['name']} | {force} | {r['cityId']} | {r['troop']} |")
out.write_text("\n".join(lines), encoding="utf-8")
print("wrote", out)
