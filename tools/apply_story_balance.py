# -*- coding: utf-8 -*-
"""Balance pass on Content.kt officer lines. Does not add/remove officers."""
import re
from pathlib import Path

path = Path(r"e:/android/ThreeKing/app/src/main/java/com/example/threeking/domain/Content.kt")
text = path.read_text(encoding="utf-8")

# id -> field patches. Fields: lead,war,intellect,politics,charm,troop,forceId,cityId,loyalty
# forceId None means null in source; omit keys to leave unchanged.
PATCHES = {
    # --- Cao thickness: late/frontier out of starting cao, secondary loyalty down ---
    "hao_zhao": {"forceId": None, "loyalty": 40},
    "guo_huai": {"forceId": None, "loyalty": 40},
    "jiang_ji": {"forceId": None, "cityId": "chenliu", "loyalty": 40},
    "chen_qun": {"forceId": None, "loyalty": 40},
    "cao_zhen": {"forceId": None, "loyalty": 40},
    "cao_zhang": {"forceId": None, "cityId": "ye", "loyalty": 40},
    "niu_jin": {"forceId": None, "loyalty": 40},
    "li_tong": {"forceId": None, "loyalty": 40},
    "cao_xiu": {"loyalty": 72},
    "cao_chun": {"loyalty": 74},
    "hua_xin": {"loyalty": 62},
    "cao_zhi": {"loyalty": 64},
    "zhang_xiu": {"loyalty": 58},
    "man_chong": {"loyalty": 74},
    "liu_ye": {"loyalty": 72, "intellect": 86},
    "yue_jin": {"war": 82},
    "yu_jin": {"war": 78},
    "cheng_yu": {"intellect": 86},
    # --- Yuan: xu_you already low; gao_lan diggable-ish; chunyu softer ---
    "xu_you": {"loyalty": 46},
    "gao_lan": {"loyalty": 68},
    "chunyu_qiong": {"loyalty": 60, "war": 72},
    "qu_yi": {"loyalty": 62},
    # --- Free pool redistribute away from luoyang/chengdu piles ---
    "dong_zhuo": {"cityId": "chenliu"},
    "ding_yuan": {"cityId": "nanpi"},
    "li_ru": {"cityId": "puyang"},
    "li_jue": {"cityId": "chenliu"},
    "guo_si": {"cityId": "puyang"},
    "fan_chou": {"cityId": "nanpi"},  # may not exist
    "yang_hu": {"cityId": "jiangling"},
    "du_yu": {"cityId": "changsha"},
    "qiao_zhou": {"cityId": "hanzhong"},
    "zhuge_zhan": {"cityId": "hanzhong"},
    "mi_heng": {"cityId": "ye"},
    "yang_xiu": {"cityId": "pingyuan"},
    "dong_cheng": {"cityId": "luoyang"},
    # --- Bow rebalance: suitable spear -> bow ---
    "xu_sheng": {"troop": "BOW"},
    "ding_feng": {"troop": "BOW"},
    "jiang_qin": {"troop": "BOW"},
    "ling_tong": {"troop": "BOW"},
    "zhu_huan": {"troop": "BOW"},
    "wang_ping": {"troop": "BOW"},
    "zhang_ni": {"troop": "BOW"},
    "ma_zhong": {"troop": "BOW"},
    "zhou_tai": {"troop": "BOW"},
    "chen_dao": {"troop": "BOW"},
    "huang_zu": {"troop": "BOW"},  # already
    "wen_pin": {"troop": "BOW"},  # jing defense can use bow; opens biao bow depth
    # --- Weak lu / ma ---
    "yang_ang": {"lead": 80, "war": 86},
    "yang_ren": {"lead": 78, "war": 86, "troop": "CAVALRY"},
    "zhang_lu": {"war": 54, "lead": 74},
    "yan_pu": {"loyalty": 78},
    "ma_dai": {"war": 86},
    "han_sui": {"loyalty": 70, "lead": 84},
    # --- Zhang dig hooks ---
    "huang_quan": {"loyalty": 62},
    "meng_da": {"loyalty": 48},
    "zhang_song": {"loyalty": 44},
    # --- Wei yan free hook ---
    "wei_yan": {"loyalty": 42, "cityId": "changsha"},
}

pat = re.compile(
    r'officer\("(?P<id>[^"]+)",\s*"(?P<name>[^"]+)",\s*"(?P<courtesy>[^"]*)",\s*'
    r"(?P<lead>\d+),\s*(?P<war>\d+),\s*(?P<intellect>\d+),\s*(?P<politics>\d+),\s*(?P<charm>\d+),\s*"
    r"Troop\.(?P<troop>\w+),\s*(?P<force>null|\"[^\"]+\"),\s*\"(?P<city>[^\"]+)\",\s*(?P<loyalty>\d+),\s*"
    r'"(?P<bio>[^"]*)"\)'
)

applied = []
missing = []


def repl(m: re.Match) -> str:
    oid = m.group("id")
    if oid not in PATCHES:
        return m.group(0)
    p = PATCHES[oid]
    lead = p.get("lead", int(m.group("lead")))
    war = p.get("war", int(m.group("war")))
    intellect = p.get("intellect", int(m.group("intellect")))
    politics = p.get("politics", int(m.group("politics")))
    charm = p.get("charm", int(m.group("charm")))
    troop = p.get("troop", m.group("troop"))
    if "forceId" in p:
        force = "null" if p["forceId"] is None else f'"{p["forceId"]}"'
    else:
        force = m.group("force")
    city = p.get("cityId", m.group("city"))
    loyalty = p.get("loyalty", int(m.group("loyalty")))
    applied.append(oid)
    return (
        f'officer("{oid}", "{m.group("name")}", "{m.group("courtesy")}", '
        f"{lead}, {war}, {intellect}, {politics}, {charm}, Troop.{troop}, "
        f'{force}, "{city}", {loyalty}, "{m.group("bio")}")'
    )


new_text, n = pat.subn(repl, text)
for oid in PATCHES:
    if oid not in applied:
        missing.append(oid)

path.write_text(new_text, encoding="utf-8")
print("patched", len(applied), sorted(applied))
print("missing_ids", missing)
# recount
force = re.findall(r'Troop\.\w+,\s*(null|"[^"]+")', new_text)
# crude: count null force in officers only via full parse
rows = list(pat.finditer(new_text))
from collections import Counter

fc = Counter("FREE" if m.group("force") == "null" else m.group("force").strip('"') for m in rows)
tc = Counter(m.group("troop") for m in rows)
print("total", len(rows), "forces", dict(fc), "troops", dict(tc))
print("cao", fc["cao"], "free", fc["FREE"], "bow", tc["BOW"])
