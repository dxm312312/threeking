# -*- coding: utf-8 -*-
import collections
import re
from pathlib import Path

text = Path(r"e:/android/ThreeKing/app/src/main/java/com/example/threeking/domain/Content.kt").read_text(
    encoding="utf-8"
)
pat = re.compile(
    r'officer\("([^"]+)",\s*"([^"]+)",\s*"([^"]*)",\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d+),\s*'
    r'Troop\.(\w+),\s*(null|"[^"]+"),\s*"([^"]+)",\s*(\d+),'
)
rows = []
for m in pat.finditer(text):
    force = "FREE" if m.group(10) == "null" else m.group(10).strip('"')
    rows.append(
        dict(
            id=m.group(1),
            name=m.group(2),
            lead=int(m.group(4)),
            war=int(m.group(5)),
            intel=int(m.group(6)),
            pol=int(m.group(7)),
            charm=int(m.group(8)),
            troop=m.group(9),
            force=force,
            city=m.group(11),
            loy=int(m.group(12)),
        )
    )
print("total", len(rows), "free", sum(1 for r in rows if r["force"] == "FREE"))
print("force", dict(collections.Counter(r["force"] for r in rows)))
print("troop", dict(collections.Counter(r["troop"] for r in rows)))
print("cao war>=85", [(r["id"], r["war"], r["loy"]) for r in rows if r["force"] == "cao" and r["war"] >= 85])
print("cao int>=88", [(r["id"], r["intel"], r["loy"]) for r in rows if r["force"] == "cao" and r["intel"] >= 88])
print("free by city")
for c, n in sorted(collections.Counter(r["city"] for r in rows if r["force"] == "FREE").items(), key=lambda x: -x[1]):
    print(f"  {c}: {n}")
for fid in ["lu", "ma", "zhang", "biao", "liu", "yuan"]:
    g = [r for r in rows if r["force"] == fid]
    print(fid, [(r["name"], r["troop"], r["war"], r["loy"]) for r in g])
for oid in ["xu_you", "wei_yan", "huang_quan", "zhang_song", "gao_lan", "cheng_yu", "yue_jin", "yu_jin"]:
    hit = [r for r in rows if r["id"] == oid]
    print(oid, hit)
