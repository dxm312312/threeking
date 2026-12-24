# 素材从哪里找

以后找方格地图、城墙、兵牌，先看这些站。下载前看清该页写的许可证。CC0 或写明可商用、可修改的优先。不要用光荣《三国志》原画，不要为了凑数下付费包。

- Kenney：https://kenney.nl/assets
- OpenGameArt：https://opengameart.org
- itch.io：https://itch.io/game-assets
- Quaternius：https://quaternius.com
- KayKit：https://kaylousberg.com
- Poly Pizza：https://poly.pizza

OpenGameArt 和 itch.io 的授权不统一。同一站上有 CC0，也有 CC-BY、自定义条款和付费包。下之前打开具体作品页，以页面上写的许可证为准。看不清就不要下。

## 俯视记号

画面优化后，默认不再把等距城图、关图、小人和斜视木车铺到俯视地面上。城、关、港、部队、后勤改由 `MapMarks` 按俯视来画：大城是带角楼的方郭，普通城和小城同一座方郭、尺寸更小；关隘是门洞加两侧城台；港口是码头加一条船；出征是带兵种短划的兵牌；后勤是带四轮的车斗。势力色仍只出现在旗和部队上。

记号规格：

| 记号 | 视角 | 画面内容 | 势力色 |
| --- | --- | --- | --- |
| 大城 | 俯视 | 方形城郭，中间殿堂，比普通城大 | 城上小旗 |
| 普通城、小城 | 俯视 | 同一座普通城郭，小城略缩小 | 城上小旗 |
| 关隘 | 俯视 | 山口之间的城门，不自带大片山崖 | 门上小旗 |
| 港口 | 俯视 | 码头加一条船 | 码头小旗 |
| 出征部队 | 俯视 | 按兵种区分的小队记号，同一格内按现有规则排开 | 记号本身着色 |
| 后勤 | 俯视 | 俯视粮车，和部队记号分开 | 格角小旗 |
| 山 | 侧视剪影 | 继续用现有木刻山形，染色靠近地面 | 不着色 |

这些记号是代码画的，没有新下载图片，所以没有新的第三方许可证。

`assets/map/city.png` 和 `assets/map/pass.png` 仍是用户提供的等距城池、关隘图，进仓库前去掉了白底和水印。城是一座等距土城：城墙围一圈，四角有城楼，城里是街巷和灰瓦房。关隘是山口里的城门和城楼，两边是山崖。这两张图留在仓库里备份，当前默认画面不再铺它们。港口不画城墙。

地面是程序自绘的贴法。草原、平原、森林、丘陵、高山、河湖用不同的纹理。城关之间的土路也烘进这张底图，路边淡进周围地面，不再另画连线。山峰用 K. M. Alexander 的 Zuodong 山形，来源是清康熙《广东舆图》木刻山水，CC0，可随游戏分发，署名不是必须的。页面：https://kmalexander.com/2023/01/19/zuodong-a-free-17th-century-brush-set-for-fantasy-maps/ 。仓库里的 `assets/map/mountain-1.png` 到 `mountain-8.png` 是从这套山形里挑出的八张。大地图轮廓按《中国史稿地图集》所收 262 年三国地图：陆地接到西、北、南三边，只有东面是海，渤海、山东半岛和辽东能看出来；黄河入渤海。塞北、羌地、交趾和朝鲜是灰地。建安五年八方颜色不再染地形。没有把该历史地图的图砖或原画放进仓库。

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
