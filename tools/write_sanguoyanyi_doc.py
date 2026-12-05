# -*- coding: utf-8 -*-
from pathlib import Path

docs = Path(
    r"C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores"
    r"\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files\docs\wujiang-sanguoyanyi-expansion.md"
)
table = Path(
    r"C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores"
    r"\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files\internal\applied-ids.md"
).read_text(encoding="utf-8")

body = f"""---
cursor:
  subagentId: "bc-57df87b6-6caa-5c70-934f-fbeb7100920c"
---

# 《三国演义》武将大批量入册 · 落地说明

> 来源文本：`uploads/三国演义.txt`  
> 改动仓库：`e:\\android\\ThreeKing`  
> 状态：**已写入 Content.kt 并跑通 EngineTest**

## 结果摘要

| 项 | 数值 |
|---|---|
| 扩充前 | 52 |
| 本次新增 | **169** |
| 扩充后总数 | **221** |
| 在野 | 79 |
| 女将 | 按先前拍板 **未加入**（CSV 中抽到的 孙尚香/貂蝉/祝融/吴国太 已剔除） |

### 阵营分布（扩后）

| 势力 | 人数 |
|---|---|
| 在野 FREE | 79 |
| 曹操 cao | 36 |
| 孙权 sun | 25 |
| 袁绍 yuan | 21 |
| 刘备 liu | 17 |
| 刘璋 zhang | 17 |
| 刘表 biao | 13 |
| 马腾 ma | 8 |
| 张鲁 lu | 5 |

兵种：枪 169 / 骑 39 / 弓 13。

## 跳过规则

1. **已在册 52 人**：按中文名 / id 去重，不重复写入。  
2. **异名合并**：云长/玄德/孔明等字号不单列，归入本名。  
3. **女将不做**：尊重先前拍板；文本中抽到的女将从落地名单剔除。  
4. **纯路人 / 一笔带过**：决斗炮灰、门官过场、南中一次性洞主、太监弄权工具人等不入册（详见 `internal/sanguoyanyi-skipped.md`）。  
5. **不新增势力 / 城**：只能挂现有 8 势力或在野，城 ∈ 现有 16。  
6. **后期人物**：诸葛亮、陆逊、姜维、邓艾、司马昭等多放在野，数值克制（顶尖少超 94）。  
7. **不入册但仍显著**：汉献帝、大乔/小乔（婚盟符号）、公孙渊/陆抗等为控体量裁剪——见跳过表。

### 刻意未入册的显著人名（摘录）

大乔、小乔、孙尚香、貂蝉、祝融、吴国太、黄皓、左慈、于吉、汉献帝、潘凤、俞涉、木鹿大王、关索、曹爽、司马炎、公孙渊、陆抗、全琮，以及大量一笔带过门将/洞主（完整列表见 internal 跳过文档）。

## 代码改动

| 文件 | 内容 |
|---|---|
| `app/src/main/java/com/example/threeking/domain/Content.kt` | +169 OfficerDef；断言 52→221 |
| `app/src/main/java/com/example/threeking/domain/Engine.kt` | +短事件 `wolong_word`(t7)、`lu_bu_word`(t8) |
| `app/src/test/java/com/example/threeking/EngineTest.kt` | 人数/关键人物/新事件断言 |

未做：技能、装备、头像。

辅助产物（internal，非用户主文档）：

- `internal/sanguoyanyi-officers-batch.csv`（抽取原稿 173 行）  
- `internal/sanguoyanyi-officers-applied.csv`（落地 169 行）  
- `internal/sanguoyanyi-skipped.md`  
- `tools/apply_sanguoyanyi_officers.py`

## 新短事件

| id | 回合 | 说明 |
|---|---|---|
| `wolong_word` | 7 | 诸葛亮在野/入仕短文案 |
| `lu_bu_word` | 8 | 吕布在野/归属短文案（与 `yuan_death` 同回合可并存） |

## 测试结果

```text
.\\gradlew.bat testDebugUnitTest --tests com.example.threeking.EngineTest
BUILD SUCCESSFUL
```

## 本次新增 id 表（169）

{table}
"""

docs.write_text(body, encoding="utf-8")
print("wrote", docs, "bytes", docs.stat().st_size)
print("exists", docs.exists())
