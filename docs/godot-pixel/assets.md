# 像素缩小版素材

下载前以作品页上的许可证为准。CC0 可以随游戏分发，署名不是必须的。

## 城、树、地面图块

Kenney《Tiny Town》1.1，CC0。16×16 俯视像素图，含草地、土路、树、房屋、石墙和城门。

- 作品页：https://kenney.nl/assets/tiny-town
- OpenGameArt：https://opengameart.org/content/tiny-town
- 仓库文件：`godot/assets/tiles/tiny_town.png`
- 许可证原文：`godot/assets/tiles/KENNEY-TINY-TOWN-LICENSE.txt`

全国图上的城用房屋图块拼成，关隘用石墙城门，港口用同一套图里的水井，再加一圈水色，表示码头靠水。树点在森林格上。

## 字体

霞鹜文楷子集，SIL Open Font License 1.1。沿用旧工程的 `assets/fonts/LXGWWenKai-Subset.ttf`。

- 仓库文件：`godot/assets/fonts/LXGWWenKai-Subset.ttf`
- 许可证：`godot/assets/fonts/OFL.txt`

## 地图数据

城关坐标、道路连接、陆海轮廓沿用旧工程，没有另画一套中国轮廓。

- 城关：`godot/data/sites.json`，来自 `assets/map/sites.json`
- 陆地：`godot/data/land_mask.txt`
- 邻境：`godot/data/neighbor_mask.txt`

后两份由 `godot/tools/export_masks.py` 从 `LandMask.kt` 导出。`#` 表示该格为陆地或邻境。
