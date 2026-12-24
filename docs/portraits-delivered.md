# 头像交付

名册、将领牌和点开的部队信息左侧现在有头像。画风是淡彩水墨胸像，宣纸底。规则数字、城关坐标和存档格式没有改。地图上的部队仍用原来的兵种记号。

## 实际改了什么

- 八方主公，以及外貌不是「原文未写容貌」开头的人，各有一张独像，一共 50 张。文件名和武将 `id` 相同，写在 `internal/officers/officers.json` 的 `portrait` 里。
- 其余人 `portrait` 仍是空的。画面按性别、年纪和文武落到六张通用像：`generic-civil.jpg`、`generic-war.jpg`、`generic-old.jpg`、`generic-youth.jpg`、`generic-woman.jpg`、`generic-woman-war.jpg`。
- 图在 `assets/portraits/`。没有用光荣《三国志》原画，也没有用旧安卓工程里的油画像和圆圈占位。来源说明在 [素材说明](asset-sources.md)。
- 读图在 `Portraits.kt`。信息牌留出头像位置的是 `Hud.kt`，画出头像的是 `InkMapGame.kt`。

## 测试

`.\gradlew.bat :core:test --offline` 已通过。其中包括头像文件、通用像回落、读入 `portrait`，以及名册牌上的头像位置。

这一轮没有打开游戏窗口。安卓 debug 包打在 `out/threeking-debug.apk`，里面有这 56 张头像。还没有在手机上跑过。

## 怎么自己看

在仓库根目录：

```
.\gradlew.bat :desktop:run
```

选一方势力，点自己的城，打开人才里的名册，或点将领。信息牌左侧应出现头像。点城外部队，主将头像也应出现。
