---
cursor:
  subagentId: "bc-fb2012c5-dfc6-55d1-a549-fd9d8a4bf504"
---

# 第 1 期：水墨大地图

200 年官渡的横屏大地图已经能在 Windows 上打开。这一期只有看地图：缩放、拖动、开关六角格、换三种程序画的水墨、点格子看地形、点城关港看名字。没有战斗，没有头像，没有第 2 期。

安卓安装包打出来了，但这一轮没有手机，也没有模拟器，**没有在手机上跑过**。下面说的画面都来自 Windows 桌面版，我打开六张截图看过。

## 你现在能做什么

- 拖动平移，滚轮缩放，也可以双指缩放。
- 右上角或键盘切换画风：`1` 纯墨、`2` 淡彩、`3` 焦墨。`H` 开关格线，`R` 复位。
- 点空格子，左下角写出地形。点城、关或港，写出名字、州、归属和所在格子的地形。
- 城是城墙加屋顶，关是城门，港是小船。旗帜颜色是 200 年的势力。新加的城没有归属，旗帜是灰的。

三种画风是同一张地形换墨色，不是三张不同的地图：

| 截图 | 画风 | 格线 |
|---|---|---|
| `style-a.png` | 纯墨 | 开 |
| `style-b.png` | 淡彩 | 关 |
| `style-c.png` | 焦墨，大城下有朱印 | 开 |
| `map-overview.png` | 淡彩，整张图 | 开 |
| `map-zoom.png` | 淡彩，放大到中原到荆襄 | 开 |
| `map-site.png` | 淡彩，点中襄阳 | 开 |

襄阳的面板写的是：城池、荆州、州府、刘表、地形「道路」。北方在上：晋阳、北平、襄平在画面上方，云南、合浦在下方。黄河在北，长江在南。

## 图上有什么

- 42 城、10 关、8 港，共 60 处。清单在 `internal/map/sites.json`，游戏读的是仓库里的 `assets/map/sites.json`，两份内容相同。
- 原有城关仍按 200 年归属。新加的襄平、北平、武威、柴桑、武陵、零陵、梓潼、江州、云南，以及新关和新港，`startForce` 是空的，因为公孙度、士燮这些势力还没做。
- 陆地六角格 2957 个，横向大约 64 列。地形有平原、道路、森林、丘陵、高山、水域、渡口、栈道、海洋。
- 底图 1600×1600，程序绘制。桌面版启动时三张底图大约 1.7 秒画完。格子和名字是矢量，放大后仍然清楚。
- 现有 225 名武将已原样导出到 `internal/officers/legacy-225.json`（来源提交 `9bd096a`）。地图不读取这份名单，画面上没有武将。人数和女将范围仍未拍。

全图名字会互相躲开，离得太近的小城在缩小的时候不写名字，图标还在。放大后名字会多出来。

## 我看过画面之后仍在的问题

海岸还是旧地图那条折线，只加了一点抖动，远看仍像一块多边形，不是手绘的曲折海岸。山是墨点皴，河是留白的色带，缩小并打开格线时，格子会盖住水墨。关掉格线的 `style-b.png` 更能看出淡彩。这些都等你看过再决定要不要改画法。

## 怎么自己打开

在仓库 `E:\android\ThreeKing`，分支 `cursor/ink-hex-map-f504`：

```
.\gradlew.bat :desktop:run
```

窗口标题是「三国 · 水墨大地图」，1600×900。截图就是这个窗口的画面，每张 1600×900。

debug 安装包：

`E:\android\ThreeKing\out\threeking-debug.apk`

约 20.2 MB（21,137,437 字节）。里面有 `assets/map/sites.json`、霞鹜文楷子集和它的 OFL 许可证，以及 arm64-v8a、armeabi-v7a、x86、x86_64 的 libGDX 原生库。清单指定横屏。装到手机上会变成新地图，但这一轮没有装过，手感和帧率都没测。

旧的 Compose 界面和 24 个原有单元测试还在，这一轮 `:app:testDebugUnitTest` 通过（22 个引擎测试、1 个地形测试、1 个示例）。另有 1 个地图数据测试通过。启动入口已经换成 libGDX，安装包里打开的是这张地图，不是旧界面。

## 代码在哪

分支 `cursor/ink-hex-map-f504` 已推到 GitHub，提交 `27060fc`，基于 `cursor/map-terrain-art-1679`。这一轮没能代开 Pull Request：仓库 `dxm312312/threeking` 没有装 Cursor 的 GitHub 应用，创建被拒绝。可以自己开，基线选 `cursor/map-terrain-art-1679`：

https://github.com/dxm312312/threeking/compare/cursor/map-terrain-art-1679...cursor/ink-hex-map-f504

准备期要备份的两个旧分支此前已经在远程：`cursor/tactical-map-battle-eef9`、`cursor/map-terrain-art-1679`。

## 截图位置

`C:\Users\dxm44\AppData\Local\Cursor\AgentStores\cursor_agent_stores\bc-f423456e-19f6-44a6-8d8d-4ccc9d6eda32\files\media\phase1\`

- map-overview.png
- map-zoom.png
- map-site.png
- style-a.png
- style-b.png
- style-c.png
