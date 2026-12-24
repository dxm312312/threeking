# 素材从哪里找

以后找方格地图、城墙、兵牌，先看这些站。下载前看清该页写的许可证。CC0 或写明可商用、可修改的优先。不要用光荣《三国志》原画，不要为了凑数下付费包。

- Kenney：https://kenney.nl/assets
- OpenGameArt：https://opengameart.org
- itch.io：https://itch.io/game-assets
- Quaternius：https://quaternius.com
- KayKit：https://kaylousberg.com
- Poly Pizza：https://poly.pizza

OpenGameArt 和 itch.io 的授权不统一。同一站上有 CC0，也有 CC-BY、自定义条款和付费包。下之前打开具体作品页，以页面上写的许可证为准。看不清就不要下。

## 城关贴图和其余记号

城和关重新铺用户提供的原图。地图仍是现在的方格俯视地面，贴图按原图宽高比缩放，大城更大，普通城和小城更小。没有把整张地图改成等距，因为格子、点选和底图都按方格来。

| 记号 | 画面内容 | 势力色 |
| --- | --- | --- |
| 大城 | `assets/map/city.png`，铺开占地 | 城上小旗 |
| 普通城、小城 | 同一张城图，尺寸更小 | 城上小旗 |
| 关隘 | `assets/map/pass.png`，山口城门 | 门上小旗 |
| 港口 | 俯视码头，有木板、木桩，旁边一条带舱、桅和帆的船 | 码头小旗 |
| 出征部队 | 着色小牌。剑有刃和护手，枪有杆和尖，戟另有横刃，骑兵有马身和骑手，弩有两翼、弦和箭 | 记号本身着色 |
| 后勤 | 俯视粮车，有车斗、边栏、粮堆、车辕和四个带轴心的轮 | 格角小旗 |
| 山 | 全图用底图山影。放大后继续贴现有木刻山形，染色靠近地面 | 不着色 |

港口、部队、后勤仍由 `MapMarks` 来画，细部比先前的矩形和三角更多，没有新下载图片。

`assets/map/city.png` 和 `assets/map/pass.png` 是用户提供的等距城池、关隘图，进仓库前去掉了底和水印。城是一座等距土城：城墙围一圈，四角有城楼，城里是街巷和灰瓦房。关隘是山口里的城门和城楼，两边是山崖。港口不画城墙。

地面是程序自绘的贴法，底图 2048×2048。草原、平原、森林、丘陵、高山、河湖用不同的纹理。城关之间的土路也烘进这张底图，路边淡进周围地面，不再另画连线。山峰用 K. M. Alexander 的 Zuodong 山形，来源是清康熙《广东舆图》木刻山水，CC0，可随游戏分发，署名不是必须的。页面：https://kmalexander.com/2023/01/19/zuodong-a-free-17th-century-brush-set-for-fantasy-maps/ 。仓库里的 `assets/map/mountain-1.png` 到 `mountain-8.png` 是从这套山形里挑出的八张。全图不贴这些山形，放大后才铺上。大地图轮廓按《中国史稿地图集》所收 262 年三国地图：陆地接到西、北、南三边，只有东面是海，渤海、山东半岛和辽东能看出来；黄河入渤海。塞北、羌地、交趾和朝鲜是灰地。建安五年八方颜色不再染地形。没有把该历史地图的图砖或原画放进仓库。

找城池图标时看过这些 CC0 包，都没有用：

- Kenney《Roguelike Modern City》：https://opengameart.org/content/roguelike-modern-city-pack 现代街道和楼块。
- Kenney《RPG Urban Pack》：https://opengameart.org/content/rpg-urban-pack 同样是现代城市。
- Kenney《Isometric City》和《Isometric Buildings》：https://kenney.nl/assets/isometric-city 等距楼，不是这张方格地图的画法。

这些是现代城或等距积木，放进方格策略图会对不上，也不是要避开的欧洲城堡包。没有用《三国志》原画，也没有用水墨印章。

原先出征部队用 Kenney《Board Game Icons》里的 `character.png`，一个白色小人，画的时候按势力着色。这套是 CC0，可以随游戏分发，署名不是必须的。当前默认画面改用俯视兵牌，这张小人图留在仓库里备份。页面：

- https://kenney.nl/assets/board-game-icons
- https://opengameart.org/content/board-game-icons
- https://kenney-assets.itch.io/board-game-icons

仓库里的 `assets/map/soldier.png` 是这张图裁掉四周空白后的样子，现在只作备份。当前画面同一格里按兵力排开俯视兵牌，每满 1000 人一个，不满 1000 仍是 1 个，最多 10 个。将领名字写在格子右下角。

后勤不用小人。Kenney 这套里没有车，Quaternius 和 Poly Pizza 上的车是三维模型，没有现成的平面图标。OpenGameArt 上 zwonky 的《Frontier Wagons》是 CC0，但是北美篷车，不像运粮的敞车。用的是 Hansjörg Malthaner（Varkalandar）的《Isometric Simple Wooden Cart》，页面同时给了 CC-BY 4.0、CC-BY 3.0 和 CC-BY-SA，这里按 CC-BY 4.0 使用。可以随游戏分发，要署名。

- 作品：https://opengameart.org/content/isometric-simple-wooden-cart
- 作者：Hansjörg Malthaner，https://opengameart.org/users/varkalandar

`assets/map/cart.png` 只留了停放那张图里的一个斜视角，其余角度没有放进仓库。当前默认画面改用俯视粮车，这张斜视木车留在仓库里备份。运粮车的辆数按民夫加兵马计，不按车上的粮，也不按固定为 0 的兵力：每满 1000 一辆，不满 1000 仍是 1 辆，最多 10 辆。没有将领就只有民夫，格子右下角仍写「后勤」。点开后勤牌才看到民夫、兵马、粮草、将领，写在左侧信息牌里。车保持木头颜色，格左下角另竖一面势力色的小旗，和着色兵牌的出征队分开。

## 头像

名册、将领牌和点开的部队信息左侧用淡彩水墨胸像，宣纸底。没有用光荣《三国志》原画，也没有用旧安卓工程里的油画像和圆圈占位。图在 `assets/portraits/`，一共 56 张：50 张独像，6 张通用像。

独像给八方主公，以及 `internal/officers/officers.json` 里外貌不是「原文未写容貌」开头的人。文件名和武将 `id` 相同，例如 `cao_cao.jpg`。`portrait` 写成这个文件名。

其余人 `portrait` 仍是空的，画面按下面落到通用像：

| 文件 | 谁用 |
| --- | --- |
| `generic-woman-war.jpg` | 女子，武力满 70 |
| `generic-woman.jpg` | 其他女子 |
| `generic-old.jpg` | 男子，按 200 年计算满 55 岁 |
| `generic-youth.jpg` | 男子，按 200 年计算 22 岁及以下 |
| `generic-war.jpg` | 其他男子，武力比政治高 8 及以上 |
| `generic-civil.jpg` | 其余男子 |

## 音效

第一版只有五声，没有背景乐。文件都是 Kenney 的 CC0 OGG，可以随游戏分发，署名不是必须的。许可证原文放在 `assets/sfx/`。

| 声音 | 仓库文件 | 原文件 | 来源 |
| --- | --- | --- | --- |
| 点按钮 | `assets/sfx/click.ogg` | `click_002.ogg` | Kenney《Interface Sounds》 |
| 行军落地 | `assets/sfx/march.ogg` | `footstep03.ogg` | Kenney《50 RPG sound effects》 |
| 交战 | `assets/sfx/strike.ogg` | `knifeSlice.ogg` | Kenney《50 RPG sound effects》 |
| 占城 | `assets/sfx/capture.ogg` | `doorOpen_1.ogg` | Kenney《50 RPG sound effects》 |
| 结束回合 | `assets/sfx/turn.ogg` | `confirmation_001.ogg` | Kenney《Interface Sounds》 |

- Interface Sounds：https://kenney.nl/assets/interface-sounds 和 https://opengameart.org/content/interface-sounds
- RPG Audio：https://kenney.nl/assets/rpg-audio 和 https://opengameart.org/content/50-rpg-sound-effects
