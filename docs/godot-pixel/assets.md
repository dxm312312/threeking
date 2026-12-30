# 像素缩小版素材

下载前以作品页上的许可证为准。CC0 可以随游戏分发，署名不是必须的。

## 城、树、地面图块

Kenney《Tiny Town》1.1，CC0。16×16 俯视像素图，含草地、土路、树、房屋、石墙和城门。

- 作品页：https://kenney.nl/assets/tiny-town
- OpenGameArt：https://opengameart.org/content/tiny-town
- 仓库文件：`godot/assets/tiles/tiny_town.png`
- 许可证原文：`godot/assets/tiles/KENNEY-TINY-TOWN-LICENSE.txt`

全国图上的城用房屋图块拼成，关隘用石墙城门，港口用同一套图里的水井，再加一圈水色，表示码头靠水。树点在森林格上。

## 兵和战场

Kenney《Tiny Dungeon》1.0，CC0。16×16 像素图，含角色、地面和墙。

- 作品页：https://kenney.nl/assets/tiny-dungeon
- OpenGameArt：https://opengameart.org/content/tiny-dungeon
- 仓库文件：`godot/assets/units/soldier.png`、`godot/assets/units/tiny_dungeon.png`、`godot/assets/battle/floor.png`、`godot/assets/battle/wall.png`
- 许可证原文：`godot/assets/units/KENNEY-TINY-DUNGEON-LICENSE.txt`

全国图和战场上的部队都用同一张步兵图，再按势力涂一小旗。战场地面和城内墙用这套图里的地砖和石墙。

## 按钮和面板

Kenney《UI Pack - Pixel Adventure》2.0，CC0。

- 作品页：https://kenney.nl/assets/ui-pack-pixel-adventure
- OpenGameArt：https://opengameart.org/content/ui-pack-pixel-adventure
- 仓库文件：`godot/assets/ui/panel.png`、`godot/assets/ui/button.png`、`godot/assets/ui/button_pressed.png`
- 许可证原文：`godot/assets/ui/KENNEY-UI-PIXEL-LICENSE.txt`

## 字体

霞鹜文楷子集，SIL Open Font License 1.1。沿用旧工程的 `assets/fonts/LXGWWenKai-Subset.ttf`。

- 仓库文件：`godot/assets/fonts/LXGWWenKai-Subset.ttf`
- 许可证：`godot/assets/fonts/OFL.txt`

## 音效

五声都是 Kenney 的 CC0 OGG，和旧分支同一套文件。没有背景乐。

| 声音 | 仓库文件 |
| --- | --- |
| 点按钮 | `godot/assets/sfx/click.ogg` |
| 行军 | `godot/assets/sfx/march.ogg` |
| 交战 | `godot/assets/sfx/strike.ogg` |
| 占城 | `godot/assets/sfx/capture.ogg` |
| 结束回合 | `godot/assets/sfx/turn.ogg` |

许可证原文：`godot/assets/sfx/KENNEY-INTERFACE-LICENSE.txt`、`godot/assets/sfx/KENNEY-RPG-LICENSE.txt`。

## 地图数据

城关坐标、道路连接、陆海轮廓沿用旧工程，没有另画一套中国轮廓。

- 城关：`godot/data/sites.json`，来自 `assets/map/sites.json`
- 守将：`godot/data/commanders.json`，按建安五年落位取一名在职的人；没有合适人选时写成守将
- 陆地：`godot/data/land_mask.txt`
- 邻境：`godot/data/neighbor_mask.txt`

后两份由 `godot/tools/export_masks.py` 从 `LandMask.kt` 导出。`#` 表示该格为陆地或邻境。
