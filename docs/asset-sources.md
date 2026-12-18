# 素材从哪里找

以后找方格地图、城墙、兵牌，先看这些站。下载前看清该页写的许可证。CC0 或写明可商用、可修改的优先。不要用光荣《三国志》原画，不要为了凑数下付费包。

- Kenney：https://kenney.nl/assets
- OpenGameArt：https://opengameart.org
- itch.io：https://itch.io/game-assets
- Quaternius：https://quaternius.com
- KayKit：https://kaylousberg.com
- Poly Pizza：https://poly.pizza

OpenGameArt 和 itch.io 的授权不统一。同一站上有 CC0，也有 CC-BY、自定义条款和付费包。下之前打开具体作品页，以页面上写的许可证为准。看不清就不要下。

`assets/map/city.png` 和 `assets/map/pass.png` 是按用户给的参考样子在项目里自绘的，没有把参考图或游戏截图放进仓库。城是一座等距土色方城：城墙围一圈，四边有城门和角楼，城里是十字街、厅堂和几座灰瓦房，点缀树。大城和普通城是同一座城，只是大小不同。城墙画在这张图里，不再在城外另贴一圈墙。关隘是一截横在主路上的城墙加城门，不是整座城。港口不画城墙。势力颜色只画在城上的小旗和部队上。

地面也是按用户给的地面参考自绘的贴法，不是那张截图。草地、耕地、树林、丘陵、山、河湖用不同的纹理，海、黄河、长江、汉水和山脊仍走原来的位置。建安五年八方颜色不再染地形。

找城池图标时看过这些 CC0 包，都没有用：

- Kenney《Roguelike Modern City》：https://opengameart.org/content/roguelike-modern-city-pack 现代街道和楼块。
- Kenney《RPG Urban Pack》：https://opengameart.org/content/rpg-urban-pack 同样是现代城市。
- Kenney《Isometric City》和《Isometric Buildings》：https://kenney.nl/assets/isometric-city 等距楼，不是这张方格地图的画法。

这些是现代城或等距积木，放进方格策略图会对不上，也不是要避开的欧洲城堡包。没有用《三国志》原画，也没有用水墨印章。

出征部队用 Kenney《Board Game Icons》里的 `character.png`，一个白色小人，画的时候按势力着色。这套是 CC0，可以随游戏分发，署名不是必须的。页面：

- https://kenney.nl/assets/board-game-icons
- https://opengameart.org/content/board-game-icons
- https://kenney-assets.itch.io/board-game-icons

仓库里的 `assets/map/soldier.png` 是这张图裁掉四周空白后的样子。同一格里按兵力排成一队，每满 1000 人一个小人，不满 1000 仍是 1 个，最多 10 个。将领名字写在格子右下角。

后勤不用小人。Kenney 这套里没有车，Quaternius 和 Poly Pizza 上的车是三维模型，没有现成的平面图标。OpenGameArt 上 zwonky 的《Frontier Wagons》是 CC0，但是北美篷车，不像运粮的敞车。用的是 Hansjörg Malthaner（Varkalandar）的《Isometric Simple Wooden Cart》，页面同时给了 CC-BY 4.0、CC-BY 3.0 和 CC-BY-SA，这里按 CC-BY 4.0 使用。可以随游戏分发，要署名。

- 作品：https://opengameart.org/content/isometric-simple-wooden-cart
- 作者：Hansjörg Malthaner，https://opengameart.org/users/varkalandar

`assets/map/cart.png` 只留了停放那张图里的一个斜视角，其余角度没有放进仓库。运粮车的辆数按民夫加兵马计，不按车上的粮，也不按固定为 0 的兵力：每满 1000 一辆，不满 1000 仍是 1 辆，最多 10 辆。没有将领就只有民夫，格子右下角仍写「后勤」。点开后勤牌才看到民夫、兵马、粮草、将领，写在左下信息牌里。车保持木头颜色，格左下角另竖一面势力色的小旗，和着色小人的出征队分开。
