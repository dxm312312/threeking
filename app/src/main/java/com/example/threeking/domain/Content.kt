package com.example.threeking.domain

object Content {
    val forces: List<ForceDef> = listOf(
        ForceDef("cao", "曹操", "cao_cao", 0xFF8C2F2F.toInt(), AiStyle.STRIKE, "yuan", "据有中原，宿敌是袁绍。"),
        ForceDef("yuan", "袁绍", "yuan_shao", 0xFF2C4A7A.toInt(), AiStyle.STRIKE, "cao", "河北兵多粮足，宿敌是曹操。"),
        ForceDef("liu", "刘备", "liu_bei", 0xFF2F6B4F.toInt(), AiStyle.GROW, "cao", "小沛兵少，宿敌是曹操。"),
        ForceDef("sun", "孙权", "sun_quan", 0xFFB86E2A.toInt(), AiStyle.HOLD, null, "江东初定，宜先站稳再图荆州。"),
        ForceDef("biao", "刘表", "liu_biao", 0xFF6B5A8E.toInt(), AiStyle.GROW, null, "荆州富庶，不宜轻开战端。"),
        ForceDef("zhang", "刘璋", "liu_zhang", 0xFF8C6A3E.toInt(), AiStyle.GROW, null, "益州封闭，出门先过汉中。"),
        ForceDef("ma", "马腾", "ma_teng", 0xFF7A2E4A.toInt(), AiStyle.STRIKE, null, "西凉骑兵强，离中原远。"),
        ForceDef("lu", "张鲁", "zhang_lu", 0xFF3F6B3A.toInt(), AiStyle.HOLD, null, "汉中易守，可徐图四周。"),
    )

    val cities: List<CityDef> = buildCities()

    val officers: List<OfficerDef> = listOf(
        officer("cao_cao", "曹操", "孟德", 92, 72, 91, 94, 96, Troop.CAVALRY, "cao", "xuchang", 100, "治军严明，善用人才，志在扫平北方。", listOf("mu_bing")),
        officer("xun_yu", "荀彧", "文若", 52, 28, 95, 98, 90, Troop.SPEAR, "cao", "xuchang", 92, "为曹操筹划粮饷与用人。", listOf("nei_zheng")),
        officer("guo_jia", "郭嘉", "奉孝", 48, 24, 97, 82, 88, Troop.SPEAR, "cao", "xuchang", 90, "料敌往往先中要害。", listOf("shen_suan")),
        officer("xun_you", "荀攸", "公达", 58, 36, 94, 86, 78, Troop.SPEAR, "cao", "xuchang", 88, "多奇计，言语不多。"),
        officer("dian_wei", "典韦", "", 78, 95, 28, 22, 48, Troop.SPEAR, "cao", "xuchang", 86, "护卫曹操，力大善战。", listOf("du_zhan")),
        officer("xiahou_dun", "夏侯惇", "元让", 84, 88, 62, 58, 72, Troop.CAVALRY, "cao", "chenliu", 90, "曹操宗亲，冲锋在前。"),
        officer("xiahou_yuan", "夏侯渊", "妙才", 86, 90, 58, 48, 66, Troop.CAVALRY, "cao", "chenliu", 88, "曹营疾驰骑将，行军往往先到。"),
        officer("xu_chu", "许褚", "仲康", 80, 94, 32, 24, 55, Troop.SPEAR, "cao", "puyang", 86, "人称虎侯，常在阵前。", listOf("hu_chi")),
        officer("cao_ren", "曹仁", "子孝", 88, 84, 62, 70, 74, Troop.SPEAR, "cao", "puyang", 90, "善守城池，临阵不乱。", listOf("tie_bi")),
        officer("zhang_liao", "张辽", "文远", 88, 90, 76, 62, 80, Troop.CAVALRY, "cao", "luoyang", 84, "驻在洛阳，临战冷静。", listOf("qi_tu")),
        officer("yuan_shao", "袁绍", "本初", 70, 66, 62, 78, 90, Troop.SPEAR, "yuan", "ye", 100, "四世三公之后，河北兵多粮足。"),
        officer("yan_liang", "颜良", "", 82, 92, 36, 28, 50, Troop.CAVALRY, "yuan", "ye", 78, "袁绍帐下猛将。"),
        officer("ju_shou", "沮授", "", 64, 30, 88, 84, 70, Troop.SPEAR, "yuan", "ye", 74, "屡劝袁绍持重。"),
        officer("tian_feng", "田丰", "元皓", 62, 34, 92, 80, 58, Troop.SPEAR, "yuan", "jinyang", 72, "屡进直言，河北少有人敢压他。"),
        officer("wen_chou", "文丑", "", 80, 90, 34, 26, 48, Troop.CAVALRY, "yuan", "nanpi", 76, "与颜良齐名的河北大将。"),
        officer("shen_pei", "审配", "正南", 70, 48, 78, 88, 62, Troop.SPEAR, "yuan", "nanpi", 86, "忠耿守邺，内政一把硬手。"),
        officer("zhang_he", "张郃", "儁乂", 88, 86, 72, 58, 68, Troop.CAVALRY, "yuan", "pingyuan", 76, "善变阵，此时尚在袁绍帐下。", listOf("qiang_zhen")),
        officer("liu_bei", "刘备", "玄德", 76, 68, 74, 78, 99, Troop.SPEAR, "liu", "xiaopei", 100, "信义著于当世，目前兵少势微。"),
        officer("guan_yu", "关羽", "云长", 92, 97, 75, 62, 90, Troop.CAVALRY, "liu", "xiaopei", 96, "忠勇，使一口长刀。", listOf("wu_sheng")),
        officer("zhang_fei", "张飞", "益德", 86, 98, 34, 26, 42, Troop.SPEAR, "liu", "xiaopei", 94, "勇猛暴烈，少有人敢当其锋。", listOf("wan_ren")),
        officer("zhao_yun", "赵云", "子龙", 90, 96, 78, 70, 88, Troop.CAVALRY, "liu", "xiaopei", 94, "枪法精熟，进退有度。", listOf("chang_sheng")),
        officer("jian_yong", "简雍", "宪和", 58, 36, 78, 82, 90, Troop.SPEAR, "liu", "xiaopei", 88, "言语圆转，常替刘备周旋人事。"),
        officer("mi_zhu", "糜竺", "子仲", 54, 28, 72, 90, 84, Troop.SPEAR, "liu", "xiaopei", 90, "倾资助军，专管粮饷。"),
        officer("sun_quan", "孙权", "仲谋", 78, 70, 80, 86, 90, Troop.SPEAR, "sun", "wu", 100, "年轻坐镇江东，倚靠群臣。"),
        officer("zhou_yu", "周瑜", "公瑾", 96, 72, 96, 86, 94, Troop.BOW, "sun", "wu", 92, "江东都督，意气风发。", listOf("jiangdong")),
        officer("lu_su", "鲁肃", "子敬", 78, 46, 90, 88, 92, Troop.SPEAR, "sun", "wu", 88, "主张稳住江东，再联荆州。"),
        officer("cheng_pu", "程普", "德谋", 84, 82, 68, 70, 76, Troop.SPEAR, "sun", "wu", 90, "江东老将，稳重能统军。", listOf("mu_bing")),
        officer("taishi_ci", "太史慈", "子义", 82, 90, 62, 48, 74, Troop.BOW, "sun", "kuaiji", 84, "弓马娴熟。", listOf("shen_she")),
        officer("huang_gai", "黄盖", "公覆", 80, 82, 68, 60, 72, Troop.BOW, "sun", "kuaiji", 86, "老将，熟悉水战。"),
        officer("han_dang", "韩当", "义公", 80, 84, 58, 52, 68, Troop.BOW, "sun", "kuaiji", 86, "江东宿将，水战陆地都肯上。"),
        officer("liu_biao", "刘表", "景升", 68, 52, 76, 84, 82, Troop.SPEAR, "biao", "xiangyang", 100, "据有荆州，不愿轻启战端。"),
        officer("cai_mao", "蔡瑁", "德珪", 70, 62, 58, 64, 48, Troop.BOW, "biao", "xiangyang", 72, "刘表外戚，掌荆州水军。"),
        officer("wen_pin", "文聘", "仲业", 82, 86, 60, 58, 66, Troop.BOW, "biao", "xiangyang", 84, "荆州陆战守将，少有人破他的阵。"),
        officer("kuai_yue", "蒯越", "异度", 60, 36, 86, 90, 74, Troop.SPEAR, "biao", "jiangling", 80, "为刘表经营江陵一带。"),
        officer("huang_zhong", "黄忠", "汉升", 84, 93, 64, 52, 70, Troop.BOW, "biao", "changsha", 78, "长沙老将，箭无虚发。", listOf("shen_she")),
        officer("liu_zhang", "刘璋", "季玉", 58, 42, 62, 70, 74, Troop.SPEAR, "zhang", "chengdu", 100, "益州之主，性情宽缓。"),
        officer("zhang_ren", "张任", "", 82, 86, 64, 48, 66, Troop.SPEAR, "zhang", "chengdu", 88, "忠于刘璋，善守城。", listOf("qiang_zhen")),
        officer("fa_zheng", "法正", "孝直", 68, 40, 95, 82, 60, Troop.SPEAR, "zhang", "chengdu", 54, "有才智，对益州现状并不满意。"),
        officer("li_yan", "李严", "正方", 80, 78, 74, 76, 68, Troop.SPEAR, "zhang", "chengdu", 78, "益州能臣，文武都能上手。"),
        officer("ma_teng", "马腾", "寿成", 82, 86, 58, 52, 74, Troop.CAVALRY, "ma", "tianshui", 100, "西凉军阀，骑兵强悍。"),
        officer("ma_chao", "马超", "孟起", 88, 96, 52, 36, 78, Troop.CAVALRY, "ma", "tianshui", 90, "马腾之子，勇冠西凉。", listOf("qi_tu")),
        officer("ma_dai", "马岱", "", 78, 86, 60, 48, 66, Troop.CAVALRY, "ma", "anding", 86, "随马超征战。"),
        officer("zhang_lu", "张鲁", "公祺", 74, 54, 78, 80, 76, Troop.SPEAR, "lu", "hanzhong", 100, "以道教聚众，汉中地势易守。"),
        officer("yan_pu", "阎圃", "", 55, 28, 82, 84, 68, Troop.SPEAR, "lu", "hanzhong", 78, "张鲁谋士。"),
        officer("yang_song", "杨松", "", 48, 30, 62, 78, 42, Troop.SPEAR, "lu", "hanzhong", 48, "掌汉中钱粮，贪婪好利，人心不服。"),
        officer("yang_ang", "杨昂", "", 80, 86, 48, 40, 54, Troop.SPEAR, "lu", "yangping", 80, "汉中战将，替张鲁守关。"),
        officer("xu_huang", "徐晃", "公明", 86, 88, 64, 55, 62, Troop.SPEAR, null, "changan", 40, "暂居洛阳，尚未选定明主。", listOf("qiang_zhen")),
        officer("gan_ning", "甘宁", "兴霸", 80, 92, 66, 32, 58, Troop.CAVALRY, null, "lujiang", 40, "江上豪杰，眼下在江陵一带游荡。", listOf("du_zhan")),
        officer("sima_yi", "司马懿", "仲达", 78, 42, 96, 88, 64, Troop.SPEAR, null, "xuchang", 40, "河内少年，藏锋于许昌乡里。", listOf("shen_suan")),
        officer("pang_de", "庞德", "令明", 84, 91, 58, 42, 60, Troop.CAVALRY, null, "anding", 40, "西凉骑将，暂未归入马氏帐下。"),
        officer("jia_xu", "贾诩", "文和", 72, 44, 96, 86, 58, Troop.SPEAR, null, "wan", 40, "人称毒士，暂居襄阳观望明主。", listOf("du_shi")),
        officer("pang_tong", "庞统", "士元", 74, 42, 97, 80, 70, Troop.SPEAR, null, "jiangling", 40, "人称凤雏，眼下在江陵一带隐居。", listOf("feng_chu")),
        officer("cheng_yu", "程昱", "仲德", 68, 42, 86, 84, 62, Troop.SPEAR, "cao", "xuchang", 88, "老谋深算，屡为曹操定策。"),
        officer("yue_jin", "乐进", "文谦", 82, 82, 58, 48, 64, Troop.SPEAR, "cao", "qiao", 86, "五子良将之一，冲锋敢先。"),
        officer("yu_jin", "于禁", "文则", 84, 78, 66, 60, 58, Troop.SPEAR, "cao", "wan", 82, "治军严整，临阵少有退意。"),
        officer("li_dian", "李典", "曼成", 78, 76, 80, 72, 70, Troop.SPEAR, "cao", "runan", 84, "好学问，善与诸将协和。"),
        officer("cao_hong", "曹洪", "子廉", 80, 84, 52, 58, 66, Troop.CAVALRY, "cao", "runan", 90, "宗亲骑将，曾舍命护主。"),
        officer("cao_chun", "曹纯", "子和", 78, 82, 54, 50, 62, Troop.CAVALRY, "cao", "hulao", 74, "统虎豹骑，奔袭迅疾。"),
        officer("cao_xiu", "曹休", "文烈", 76, 80, 58, 54, 68, Troop.CAVALRY, "cao", "qiao", 72, "宗室后进，能领偏师。"),
        officer("man_chong", "满宠", "伯宁", 74, 68, 82, 86, 64, Troop.SPEAR, "cao", "wan", 74, "明法察狱，亦能守城。"),
        officer("liu_ye", "刘晔", "子扬", 62, 36, 86, 80, 66, Troop.SPEAR, "cao", "qiao", 72, "多智善谋，常参机密。"),
        officer("dong_zhao", "董昭", "公仁", 58, 32, 84, 88, 70, Troop.SPEAR, "cao", "luoyang", 78, "献迁都许昌之议。"),
        officer("mao_jie", "毛玠", "孝先", 55, 28, 78, 90, 72, Troop.SPEAR, "cao", "runan", 86, "典选举，清俭自守。"),
        officer("zhong_yao", "钟繇", "元常", 56, 30, 82, 88, 74, Troop.SPEAR, "cao", "changan", 80, "善书能政，坐镇关中文书。"),
        officer("hua_xin", "华歆", "子鱼", 52, 28, 76, 86, 68, Troop.SPEAR, "cao", "wan", 62, "名士入仕，长于朝议。"),
        officer("zang_ba", "臧霸", "宣高", 80, 84, 56, 48, 60, Troop.SPEAR, "cao", "qiao", 76, "泰山豪帅，归曹后守徐边。"),
        officer("han_hao", "韩浩", "元嗣", 72, 70, 64, 58, 56, Troop.SPEAR, "cao", "wan", 80, "倡屯田，亦能统军。"),
        officer("niu_jin", "牛金", "", 74, 82, 42, 36, 50, Troop.SPEAR, null, "wan", 40, "曹仁部将，悍猛敢战。"),
        officer("zhang_xiu", "张绣", "", 78, 80, 62, 58, 64, Troop.CAVALRY, "cao", "wan", 58, "宛城降将，骑术娴熟。"),
        officer("cao_pi", "曹丕", "子桓", 72, 58, 82, 86, 80, Troop.SPEAR, "cao", "xuchang", 88, "曹操世子，能文亦预军国。"),
        officer("cao_zhi", "曹植", "子建", 48, 30, 88, 70, 92, Troop.SPEAR, "cao", "xuchang", 64, "才高八斗，却少军政历练。"),
        officer("cao_zhang", "曹彰", "子文", 80, 88, 48, 40, 62, Troop.CAVALRY, null, "jinyang", 40, "黄须儿，好勇善骑射。"),
        officer("cao_zhen", "曹真", "子丹", 82, 78, 66, 70, 72, Troop.CAVALRY, null, "changan", 40, "宗亲统帅，调度尚稳。"),
        officer("hao_zhao", "郝昭", "伯道", 84, 76, 72, 68, 60, Troop.SPEAR, null, "tongguan", 40, "善守险城，陈仓成名。"),
        officer("guo_huai", "郭淮", "伯济", 82, 78, 76, 74, 66, Troop.SPEAR, null, "anding", 40, "久镇西北，临敌少慌。"),
        officer("jiang_ji", "蒋济", "子通", 64, 40, 84, 86, 68, Troop.SPEAR, null, "qiao", 40, "曹魏智囊，多参军国。"),
        officer("chen_qun", "陈群", "长文", 56, 30, 82, 90, 74, Troop.SPEAR, null, "wan", 40, "定九品官人之法。"),
        officer("li_tong", "李通", "文达", 76, 82, 50, 46, 60, Troop.CAVALRY, null, "xinye", 40, "汝南猛将，忠勇事曹。"),
        officer("xu_you", "许攸", "子远", 58, 34, 88, 62, 48, Troop.SPEAR, "yuan", "ye", 46, "机变多智，心性浮躁难驭。"),
        officer("guo_tu", "郭图", "公则", 62, 38, 78, 72, 54, Troop.SPEAR, "yuan", "ye", 74, "袁绍谋士，好争论攻守。"),
        officer("pang_ji", "逢纪", "元图", 60, 36, 80, 76, 50, Troop.SPEAR, "yuan", "ye", 78, "与审配同掌机要。"),
        officer("gao_lan", "高览", "", 82, 86, 54, 42, 58, Troop.CAVALRY, "yuan", "beihai", 68, "河北猛将，阵前少怯。"),
        officer("chunyu_qiong", "淳于琼", "仲简", 74, 72, 48, 40, 52, Troop.SPEAR, "yuan", "pingyuan", 60, "督运军粮，酒后常疏防。"),
        officer("xin_ping", "辛评", "仲治", 58, 32, 76, 82, 68, Troop.SPEAR, "yuan", "jinyang", 80, "袁氏文臣，调和诸子。"),
        officer("xin_pi", "辛毗", "佐治", 60, 34, 82, 84, 70, Troop.SPEAR, "yuan", "beihai", 78, "直言敢谏，后见用于他方。"),
        officer("yuan_tan", "袁谭", "显思", 72, 74, 58, 62, 66, Troop.SPEAR, "yuan", "nanpi", 82, "袁绍长子，争位之心甚重。"),
        officer("yuan_shang", "袁尚", "显甫", 70, 76, 54, 58, 72, Troop.CAVALRY, "yuan", "ye", 84, "袁绍幼子，得宠少历练。"),
        officer("yuan_xi", "袁熙", "显奕", 68, 70, 56, 60, 64, Troop.SPEAR, "yuan", "beihai", 80, "镇守幽州的袁氏子弟。"),
        officer("gao_gan", "高干", "元才", 74, 72, 62, 58, 60, Troop.SPEAR, "yuan", "jinyang", 78, "袁绍外甥，能领并州兵。"),
        officer("qu_yi", "麴义", "", 80, 88, 46, 34, 48, Troop.SPEAR, "yuan", "jinyang", 62, "先破公孙瓒，后因骄被诛。"),
        officer("chen_lin", "陈琳", "孔璋", 48, 24, 86, 78, 74, Troop.SPEAR, "yuan", "beihai", 76, "笔锋犀利，草檄辱敌。"),
        officer("han_meng", "韩猛", "", 72, 80, 40, 32, 46, Troop.CAVALRY, "yuan", "beihai", 74, "袁军粮道骑将。"),
        officer("sun_qian", "孙乾", "公祐", 56, 30, 76, 84, 82, Troop.SPEAR, "liu", "xiaopei", 88, "随刘备奔走，专司出使。"),
        officer("yi_ji", "伊籍", "机伯", 54, 28, 78, 82, 80, Troop.SPEAR, "liu", "xinye", 84, "荆州名士，后入幕府。"),
        officer("mi_fang", "糜芳", "子方", 62, 58, 56, 64, 60, Troop.SPEAR, "liu", "xiapi", 68, "糜竺之弟，守城志不坚。"),
        officer("guan_ping", "关平", "", 78, 84, 62, 52, 72, Troop.CAVALRY, "liu", "xiaopei", 90, "关羽义子，忠勇随征。"),
        officer("zhou_cang", "周仓", "", 74, 86, 36, 28, 48, Troop.SPEAR, "liu", "xiaopei", 86, "黄巾余部，执刀护关羽。"),
        officer("liu_feng", "刘封", "", 76, 82, 50, 44, 58, Troop.SPEAR, "liu", "xiapi", 72, "刘备义子，勇而少谋。"),
        officer("chen_deng", "陈登", "元龙", 70, 58, 84, 86, 76, Troop.SPEAR, "liu", "xiapi", 78, "湖海之士，善结徐州人心。"),
        officer("chen_zhen", "陈震", "孝起", 58, 34, 74, 82, 78, Troop.SPEAR, "liu", "xiapi", 82, "随军文职，常出使江东。"),
        officer("liao_hua", "廖化", "元俭", 76, 80, 58, 52, 60, Troop.SPEAR, "liu", "xiangyang", 80, "关羽部曲，能战能守。"),
        officer("ma_liang", "马良", "季常", 58, 32, 86, 84, 80, Troop.SPEAR, "liu", "jiangling", 84, "眉间白毛，善交邻结援。"),
        officer("fu_shiren", "傅士仁", "", 62, 60, 50, 54, 52, Troop.SPEAR, "liu", "jiangxia", 55, "关羽部下，守公安而动摇。"),
        officer("zhang_zhao", "张昭", "子布", 62, 34, 88, 92, 78, Troop.SPEAR, "sun", "wu", 90, "江东重臣，主稳守少浪战。"),
        officer("zhang_hong", "张纮", "子纲", 58, 30, 86, 88, 80, Troop.SPEAR, "sun", "wu", 86, "与张昭齐名，长于文告。"),
        officer("zhou_tai", "周泰", "幼平", 80, 90, 48, 40, 62, Troop.BOW, "sun", "jianye", 88, "护主多创，忠勇过人。"),
        officer("jiang_qin", "蒋钦", "公奕", 78, 84, 54, 48, 64, Troop.BOW, "sun", "lujiang", 84, "水陆军皆能，江东宿将。"),
        officer("chen_wu", "陈武", "子烈", 76, 86, 46, 38, 56, Troop.SPEAR, "sun", "jianye", 84, "江东猛将，临阵身先。"),
        officer("dong_xi", "董袭", "元代", 78, 88, 50, 42, 58, Troop.BOW, "sun", "lujiang", 84, "力大善水战。"),
        officer("ling_tong", "凌统", "公绩", 80, 88, 60, 52, 70, Troop.BOW, "sun", "jianye", 86, "少有仇勇，水陆敢战。"),
        officer("xu_sheng", "徐盛", "文向", 82, 84, 66, 58, 64, Troop.BOW, "sun", "jianye", 84, "疑城疑兵，常能慑敌。"),
        officer("ding_feng", "丁奉", "承渊", 80, 86, 58, 50, 62, Troop.BOW, "sun", "kuaiji", 82, "弓马精熟，后起之秀。"),
        officer("lu_fan", "吕范", "子衡", 72, 58, 78, 86, 74, Troop.SPEAR, "sun", "jianye", 86, "掌财赋军纪，孙氏心腹。"),
        officer("zhuge_jin", "诸葛瑾", "子瑜", 64, 38, 84, 88, 86, Troop.SPEAR, "sun", "jianye", 88, "孔明之兄，温厚善外交。"),
        officer("kan_ze", "阚泽", "德润", 58, 32, 86, 80, 76, Troop.SPEAR, "sun", "kuaiji", 82, "饱学之士，能草诈降书。"),
        officer("pan_zhang", "潘璋", "文珪", 76, 84, 52, 44, 50, Troop.SPEAR, "sun", "ruxu", 76, "悍将，追击索敌颇猛。"),
        officer("zhu_ran", "朱然", "义封", 80, 78, 70, 68, 66, Troop.SPEAR, "sun", "jianye", 84, "周瑜荐拔，能守能攻。"),
        officer("gu_yong", "顾雍", "元叹", 55, 28, 82, 90, 76, Troop.SPEAR, "sun", "jianye", 86, "沉静寡言，后为吴相。"),
        officer("lu_meng", "吕蒙", "子明", 88, 82, 86, 78, 74, Troop.SPEAR, "sun", "jianye", 84, "勤学成才，终成名督。", listOf("jiangdong")),
        officer("bu_zhi", "步骘", "子山", 66, 48, 80, 84, 74, Troop.SPEAR, "sun", "hepu", 82, "镇抚交州，政声尚稳。"),
        officer("yu_fan", "虞翻", "仲翔", 56, 34, 88, 72, 52, Troop.SPEAR, "sun", "kuaiji", 58, "经学深厚，刚而好直谏。"),
        officer("kuai_liang", "蒯良", "子柔", 58, 32, 86, 84, 72, Troop.SPEAR, "biao", "xinye", 82, "蒯越之兄，献拒袁术之策。"),
        officer("huang_zu", "黄祖", "", 74, 78, 50, 48, 46, Troop.BOW, "biao", "jiangxia", 80, "江夏太守，弓弩手颇众。"),
        officer("liu_qi", "刘琦", "", 62, 48, 68, 70, 74, Troop.SPEAR, "biao", "jiangxia", 78, "刘表长子，为后母所忌。"),
        officer("liu_cong", "刘琮", "", 48, 30, 56, 62, 58, Troop.SPEAR, "biao", "xiangyang", 70, "刘表次子，少主事而懦。"),
        officer("cai_he", "蔡和", "", 60, 58, 52, 54, 48, Troop.BOW, "biao", "jiangxia", 68, "蔡瑁族弟，水军偏将。"),
        officer("cai_zhong", "蔡中", "", 58, 56, 50, 52, 46, Troop.BOW, "biao", "jiangxia", 68, "与蔡和同掌水寨。"),
        officer("zhang_yun", "张允", "", 64, 62, 54, 56, 50, Troop.BOW, "biao", "xinye", 70, "与蔡瑁共典水军。"),
        officer("han_song", "韩嵩", "德高", 52, 28, 76, 80, 74, Troop.SPEAR, "biao", "xinye", 76, "劝刘表结曹，奔走使命。"),
        officer("zhang_song", "张松", "永年", 50, 26, 90, 72, 48, Troop.SPEAR, "zhang", "chengdu", 44, "暗献西川图，心向明主。"),
        officer("yan_yan", "严颜", "", 82, 86, 62, 54, 66, Troop.SPEAR, "zhang", "jiameng", 88, "巴郡老将，宁死不屈。"),
        officer("huang_quan", "黄权", "公衡", 72, 58, 84, 82, 70, Troop.SPEAR, "zhang", "yongan", 62, "劝刘璋慎迎客军。"),
        officer("wu_yi", "吴懿", "子远", 76, 78, 60, 64, 68, Troop.SPEAR, "zhang", "yongan", 82, "刘璋姻亲，能统益州兵。"),
        officer("ling_bao", "泠苞", "", 74, 82, 48, 40, 52, Troop.SPEAR, "zhang", "yongan", 80, "雒城守将，性烈敢战。"),
        officer("deng_xian", "邓贤", "", 72, 80, 46, 38, 50, Troop.SPEAR, "zhang", "yongan", 78, "与泠苞同守雒城。"),
        officer("liu_kui", "刘璝", "", 70, 76, 50, 46, 54, Troop.SPEAR, "zhang", "jianmen", 78, "刘璋族将，镇守关隘。"),
        officer("meng_da", "孟达", "子度", 72, 70, 74, 68, 62, Troop.SPEAR, "zhang", "yongan", 48, "与法正同道，志不专一。"),
        officer("li_hui", "李恢", "德昂", 66, 52, 80, 78, 72, Troop.SPEAR, "zhang", "yongan", 76, "建宁人士，能说能战。"),
        officer("wu_lan", "吴兰", "", 74, 82, 44, 36, 50, Troop.SPEAR, "zhang", "jiameng", 80, "益州战将，常为先锋。"),
        officer("lei_tong", "雷铜", "", 72, 80, 42, 34, 48, Troop.SPEAR, "zhang", "jianmen", 78, "与吴兰并称勇将。"),
        officer("xu_jing", "许靖", "文休", 48, 24, 78, 86, 80, Troop.SPEAR, "zhang", "chengdu", 74, "名士清誉，掌礼仪人事。"),
        officer("qin_mi", "秦宓", "子敕", 52, 28, 88, 76, 74, Troop.SPEAR, "zhang", "chengdu", 76, "辩才无碍，益州文学之士。"),
        officer("han_sui", "韩遂", "文约", 84, 80, 66, 62, 68, Troop.CAVALRY, "ma", "anding", 70, "西凉联军首领，与马腾齐名。"),
        officer("ma_xiu", "马休", "", 70, 76, 44, 38, 54, Troop.CAVALRY, "ma", "anding", 84, "马腾之子，随父征战。"),
        officer("ma_tie", "马铁", "", 68, 74, 42, 36, 52, Troop.CAVALRY, "ma", "anding", 84, "马腾幼子，西凉骑从。"),
        officer("cheng_yi", "成宜", "", 72, 82, 40, 32, 46, Troop.CAVALRY, "ma", "anding", 76, "韩遂部将，阵前猛进。"),
        officer("yang_qiu", "杨秋", "", 70, 76, 48, 44, 52, Troop.CAVALRY, "ma", "anding", 70, "西凉余部，后曾降曹。"),
        officer("yang_ren", "杨任", "", 78, 86, 50, 42, 54, Troop.CAVALRY, "lu", "yangping", 82, "汉中守关猛将。"),
        officer("zhuge_liang", "诸葛亮", "孔明", 90, 48, 94, 92, 88, Troop.SPEAR, null, "xiangyang", 40, "卧龙先生，隐居襄阳观势。", listOf("shen_suan")),
        officer("xu_shu", "徐庶", "元直", 72, 46, 92, 78, 76, Troop.SPEAR, null, "xinye", 40, "走马荐诸葛，智计不凡。"),
        officer("sima_hui", "司马徽", "德操", 48, 22, 90, 70, 86, Troop.SPEAR, null, "xiangyang", 40, "水镜先生，善识英才。"),
        officer("wei_yan", "魏延", "文长", 84, 90, 62, 48, 58, Troop.SPEAR, null, "changsha", 42, "长沙部将，勇而有傲气。", listOf("qiang_zhen")),
        officer("ma_su", "马谡", "幼常", 66, 48, 86, 70, 68, Troop.SPEAR, null, "xinye", 40, "马良之弟，好论军计。"),
        officer("jiang_wan", "蒋琬", "公琰", 64, 36, 84, 90, 78, Troop.SPEAR, null, "xinye", 40, "社稷才器，可托政务。"),
        officer("fei_yi", "费祎", "文伟", 66, 40, 86, 88, 84, Troop.SPEAR, null, "jiangxia", 40, "敏捷善应对，可当大任。"),
        officer("dong_yun", "董允", "休昭", 58, 32, 80, 86, 76, Troop.SPEAR, null, "yongan", 40, "正色立朝之才，尚在历练。"),
        officer("wang_ping", "王平", "子均", 82, 80, 72, 64, 62, Troop.BOW, null, "shangyong", 40, "识地形，能独立领军。"),
        officer("jiang_wei", "姜维", "伯约", 86, 84, 88, 74, 72, Troop.SPEAR, null, "tianshui", 40, "天水少年，文武兼资。"),
        officer("deng_zhi", "邓芝", "伯苗", 68, 52, 82, 86, 80, Troop.SPEAR, null, "chengdu", 40, "能言善使，可联江东。"),
        officer("zhang_yi", "张翼", "伯恭", 78, 76, 64, 60, 62, Troop.SPEAR, null, "yongan", 40, "益州后进武将。"),
        officer("zhang_ni", "张嶷", "伯岐", 76, 78, 66, 68, 70, Troop.BOW, null, "yongan", 40, "恩威并济，能抚南中。"),
        officer("guan_xing", "关兴", "安国", 78, 86, 60, 52, 70, Troop.CAVALRY, null, "xiaopei", 40, "关羽之子，少负锐气。"),
        officer("zhang_bao", "张苞", "", 78, 88, 48, 40, 58, Troop.SPEAR, null, "xiaopei", 40, "张飞之子，有乃父之风。"),
        officer("liu_shan", "刘禅", "公嗣", 42, 28, 48, 56, 70, Troop.SPEAR, null, "xiaopei", 40, "刘备幼子，尚在垂髫。"),
        officer("yang_yi", "杨仪", "威公", 62, 40, 80, 78, 48, Troop.SPEAR, null, "xiangyang", 40, "长于后勤文书，性狷狭。"),
        officer("huo_jun", "霍峻", "仲邈", 78, 74, 70, 66, 64, Troop.SPEAR, null, "yangping", 40, "孤城固守，胆略可观。"),
        officer("peng_yang", "彭羕", "永年", 58, 36, 84, 60, 46, Troop.SPEAR, null, "yongan", 45, "才高性傲，言语常过。"),
        officer("liu_ba", "刘巴", "子初", 52, 28, 86, 82, 58, Troop.SPEAR, null, "yongan", 40, "清俭谋国，不喜交游。"),
        officer("ma_zhong", "马忠", "德信", 78, 80, 68, 72, 66, Troop.BOW, null, "hepu", 40, "南征得力，能抚夷汉。"),
        officer("lu_xun", "陆逊", "伯言", 92, 62, 93, 86, 80, Troop.BOW, null, "kuaiji", 40, "江东后进，深沉有大略。"),
        officer("zhuge_ke", "诸葛恪", "元逊", 74, 48, 88, 76, 70, Troop.SPEAR, null, "jianye", 40, "诸葛瑾之子，少以才辩闻。"),
        officer("zhu_huan", "朱桓", "休穆", 80, 84, 62, 54, 58, Troop.BOW, null, "jianye", 40, "性烈善战，江东骁将。"),
        officer("zhou_fang", "周鲂", "子昭", 68, 52, 84, 78, 66, Troop.SPEAR, null, "jianye", 40, "善用间计，能扰敌军心。"),
        officer("sun_huan", "孙桓", "叔武", 76, 80, 58, 54, 66, Troop.SPEAR, null, "jianye", 40, "宗室子弟，夷陵露头角。"),
        officer("sun_jian", "孙坚", "文台", 86, 90, 64, 60, 76, Troop.SPEAR, null, "wu", 40, "江东奠基者，勇烈过人。"),
        officer("sun_ce", "孙策", "伯符", 90, 92, 70, 66, 88, Troop.CAVALRY, null, "jianye", 40, "小霸王，拓定江东基业。"),
        officer("lu_bu", "吕布", "奉先", 78, 96, 42, 28, 72, Troop.CAVALRY, null, "xiapi", 40, "人中吕布，反复难羁。", listOf("ba_wang")),
        officer("chen_gong", "陈宫", "公台", 70, 44, 90, 76, 62, Troop.SPEAR, null, "xiapi", 45, "刚直谋士，择主屡失算。"),
        officer("gao_shun", "高顺", "", 86, 90, 60, 48, 56, Troop.SPEAR, null, "xiapi", 50, "陷阵营主将，军令如山。"),
        officer("wang_yun", "王允", "子师", 58, 32, 84, 88, 74, Troop.SPEAR, null, "changan", 40, "司徒，谋除董卓。"),
        officer("dong_zhuo", "董卓", "仲颖", 72, 78, 52, 48, 28, Troop.CAVALRY, null, "changan", 40, "西凉军阀，专权残暴。"),
        officer("li_ru", "李儒", "", 60, 34, 88, 70, 42, Troop.SPEAR, null, "changan", 48, "董卓谋主，计毒。"),
        officer("hua_xiong", "华雄", "", 80, 90, 40, 30, 48, Troop.CAVALRY, null, "hulao", 50, "董卓上将，关东闻名。"),
        officer("li_su", "李肃", "", 64, 62, 72, 58, 66, Troop.SPEAR, null, "hulao", 52, "说吕布降董，能言善诱。"),
        officer("li_jue", "李傕", "", 74, 80, 46, 38, 36, Troop.CAVALRY, null, "changan", 48, "董卓余党，祸乱长安。"),
        officer("guo_si", "郭汜", "", 72, 78, 44, 36, 34, Troop.CAVALRY, null, "changan", 48, "与李傕争权劫掠。"),
        officer("yuan_shu", "袁术", "公路", 64, 58, 54, 60, 62, Troop.SPEAR, null, "shouchun", 40, "僭号仲家，兵粮难继。"),
        officer("ji_ling", "纪灵", "", 76, 84, 42, 34, 50, Troop.SPEAR, null, "shouchun", 70, "袁术大将，与刘备对阵。"),
        officer("gongsun_zan", "公孙瓒", "伯圭", 80, 86, 58, 54, 68, Troop.CAVALRY, null, "beihai", 40, "白马义从，称雄幽州。"),
        officer("tao_qian", "陶谦", "恭祖", 66, 48, 72, 84, 80, Troop.SPEAR, null, "xiapi", 40, "徐州牧，宽厚得民。"),
        officer("kong_rong", "孔融", "文举", 52, 28, 86, 78, 88, Troop.SPEAR, null, "beihai", 40, "孔门之后，名重北海。"),
        officer("he_jin", "何进", "遂高", 68, 62, 48, 56, 58, Troop.SPEAR, null, "changan", 40, "大将军，谋诛宦官失策。"),
        officer("huangfu_song", "皇甫嵩", "义真", 86, 82, 74, 78, 76, Troop.SPEAR, null, "qiao", 40, "破黄巾名将，军纪严明。"),
        officer("zhu_jun", "朱儁", "公伟", 82, 78, 70, 74, 72, Troop.SPEAR, null, "runan", 40, "与皇甫嵩同定黄巾。"),
        officer("lu_zhi", "卢植", "子干", 74, 64, 88, 84, 80, Troop.SPEAR, null, "jinyang", 40, "大儒名将，刘备之师。"),
        officer("zhang_jiao", "张角", "", 70, 48, 78, 72, 84, Troop.SPEAR, null, "ye", 40, "黄巾首领，以道聚众。"),
        officer("liu_yan", "刘焉", "君郎", 62, 46, 70, 80, 72, Troop.SPEAR, null, "chengdu", 40, "益州牧，刘璋之父。"),
        officer("liu_yao", "刘繇", "正礼", 66, 58, 64, 70, 68, Troop.SPEAR, null, "lujiang", 40, "扬州刺史，与孙策争地。"),
        officer("yan_baihu", "严白虎", "", 70, 76, 40, 36, 44, Troop.SPEAR, null, "wu", 40, "吴郡土豪，自称东吴德王。"),
        officer("wang_lang", "王朗", "景兴", 56, 34, 80, 84, 70, Troop.SPEAR, null, "kuaiji", 40, "会稽太守，后入魏为名臣。"),
        officer("mi_heng", "祢衡", "正平", 40, 24, 86, 48, 42, Troop.SPEAR, null, "jinyang", 40, "击鼓骂曹，才高而傲。"),
        officer("yang_xiu", "杨修", "德祖", 52, 30, 90, 68, 64, Troop.SPEAR, null, "beihai", 50, "聪颖过人，好卖弄聪明。"),
        officer("hua_tuo", "华佗", "元化", 38, 22, 92, 56, 70, Troop.SPEAR, null, "wan", 40, "神医，能刮骨疗毒。"),
        officer("dong_cheng", "董承", "", 64, 60, 62, 70, 66, Troop.SPEAR, null, "changan", 45, "国舅，受衣带诏谋曹。"),
        officer("han_xuan", "韩玄", "", 58, 48, 52, 60, 46, Troop.SPEAR, null, "guiyang", 70, "长沙太守，多疑少恩。"),
        officer("meng_huo", "孟获", "", 76, 80, 54, 58, 70, Troop.SPEAR, null, "hepu", 40, "南中渠帅，屡叛屡战。"),
        officer("deng_ai", "邓艾", "士载", 88, 82, 90, 80, 64, Troop.SPEAR, null, "anding", 40, "口吃有奇谋，善出阴平。"),
        officer("zhong_hui", "钟会", "士季", 84, 72, 90, 82, 66, Troop.SPEAR, null, "changan", 40, "钟繇之子，才高野心大。"),
        officer("sima_zhao", "司马昭", "子上", 80, 58, 88, 90, 70, Troop.SPEAR, null, "changan", 40, "司马懿次子，渐掌魏柄。"),
        officer("sima_shi", "司马师", "子元", 82, 64, 90, 88, 68, Troop.SPEAR, null, "changan", 40, "司马懿长子，刚毅能断。"),
        officer("chen_tai", "陈泰", "玄伯", 80, 74, 82, 78, 66, Troop.SPEAR, null, "anding", 40, "陈群之子，善拒姜维。"),
        officer("xiahou_ba", "夏侯霸", "仲权", 78, 84, 60, 52, 62, Troop.CAVALRY, null, "anding", 45, "夏侯渊之子，后奔蜀汉。"),
        officer("yang_hu", "羊祜", "叔子", 78, 56, 88, 90, 86, Troop.SPEAR, null, "jiangxia", 40, "以德怀吴，镇襄阳得民。"),
        officer("du_yu", "杜预", "元凯", 84, 62, 90, 88, 76, Troop.SPEAR, null, "guiyang", 40, "左传癖，后成灭吴主帅。"),
        officer("qiao_zhou", "谯周", "允南", 48, 24, 82, 84, 66, Troop.SPEAR, null, "shangyong", 40, "蜀中大儒，主降之议。"),
        officer("zhuge_zhan", "诸葛瞻", "思远", 70, 68, 76, 74, 72, Troop.SPEAR, null, "shangyong", 40, "诸葛亮之子，绵竹死战。"),
        officer("ding_yuan", "丁原", "建阳", 76, 80, 52, 56, 60, Troop.SPEAR, null, "jinyang", 40, "并州刺史，吕布义父。"),
        officer("chen_gui", "陈珪", "汉瑜", 54, 28, 80, 84, 74, Troop.SPEAR, null, "xiapi", 40, "陈登之父，设计间吕布。"),
        officer("bao_xin", "鲍信", "", 74, 76, 62, 60, 66, Troop.SPEAR, null, "qiao", 40, "兖州义士，助曹操起兵。"),
        officer("zu_mao", "祖茂", "大荣", 72, 78, 46, 40, 54, Troop.SPEAR, null, "wu", 40, "孙坚亲随，赤帻欺敌。"),
        officer("zhu_zhi", "朱治", "君理", 74, 72, 64, 70, 68, Troop.SPEAR, null, "wu", 40, "孙氏旧将，镇抚吴郡。"),
        // 第三批女将（D1：孙尚香入孙营，其余在野）
        officer("sun_shangxiang", "孙尚香", "", 78, 84, 62, 58, 88, Troop.BOW, "sun", "jianye", 86, "江东英雌，弓马娴熟，能战而不超模。", listOf("ying_ci")),
        officer("xiao_qiao", "小乔", "", 42, 28, 68, 72, 98, Troop.SPEAR, null, "jianye", 40, "国色天香，人物厚度与外交感；不宜上阵。", listOf("qing_mei")),
        officer("zhen_ji", "甄姬", "", 48, 30, 78, 86, 94, Troop.SPEAR, null, "ye", 40, "河北才媛，政魅见长，可作挖角叙事钩子。", listOf("cai_hua")),
        officer("zhu_rong", "祝融", "", 72, 80, 48, 36, 70, Troop.CAVALRY, null, "hepu", 40, "南中风味骑将，弱能战，与孟获同城叙事。", listOf("nan_zhong")),
    )

    val skills: List<SkillDef> = listOf(
        SkillDef("wu_sheng", "武圣", SkillHook.BATTLE_POWER_PCT, pct = 0.08, blurb = "主将战力+8%"),
        SkillDef("wan_ren", "万人敌", SkillHook.BATTLE_POWER_PCT, pct = 0.07, blurb = "主将战力+7%"),
        SkillDef("chang_sheng", "常胜", SkillHook.BATTLE_POWER_PCT, pct = 0.07, blurb = "主将战力+7%"),
        SkillDef("ba_wang", "霸王", SkillHook.BATTLE_POWER_PCT, pct = 0.09, blurb = "主将战力+9%"),
        SkillDef("qi_tu", "骑突", SkillHook.BATTLE_VS_TROOP, pct = 0.10, troop = Troop.BOW, blurb = "对弓兵额外+10%"),
        SkillDef("shen_she", "神射", SkillHook.BATTLE_VS_TROOP, pct = 0.10, troop = Troop.SPEAR, blurb = "对枪兵额外+10%"),
        SkillDef("qiang_zhen", "枪阵", SkillHook.BATTLE_VS_TROOP, pct = 0.10, troop = Troop.CAVALRY, blurb = "对骑兵额外+10%"),
        SkillDef("tie_bi", "铁壁", SkillHook.BATTLE_POWER_PCT, pct = 0.06, defendOnly = true, blurb = "守城主将战力+6%（仅防守）"),
        SkillDef("du_zhan", "勇冠", SkillHook.DUEL_WAR_BONUS, flat = 8, blurb = "单挑武力+8"),
        SkillDef("shen_suan", "神算", SkillHook.DEVELOP_GAIN, flat = 1, blurb = "开发额外+1"),
        SkillDef("nei_zheng", "治国", SkillHook.DEVELOP_GAIN, flat = 1, blurb = "开发额外+1"),
        SkillDef("mu_bing", "募兵", SkillHook.CONSCRIPT_GAIN, flat = 40, blurb = "征兵额外+40"),
        SkillDef("ying_ci", "英雌", SkillHook.BATTLE_POWER_PCT, pct = 0.05, blurb = "主将战力+5%"),
        SkillDef("qing_mei", "倾国", SkillHook.DEVELOP_GAIN, flat = 1, blurb = "开发额外+1（魅力向）"),
        SkillDef("cai_hua", "才媛", SkillHook.DEVELOP_GAIN, flat = 1, blurb = "开发额外+1"),
        SkillDef("nan_zhong", "南中", SkillHook.BATTLE_POWER_PCT, pct = 0.04, blurb = "主将战力+4%"),
        SkillDef("du_shi", "毒士", SkillHook.DEVELOP_GAIN, flat = 1, blurb = "开发额外+1"),
        SkillDef("feng_chu", "凤雏", SkillHook.DEVELOP_GAIN, flat = 1, blurb = "开发额外+1"),
        SkillDef("hu_chi", "虎痴", SkillHook.DUEL_WAR_BONUS, flat = 6, blurb = "单挑武力+6"),
        SkillDef("jiangdong", "江东", SkillHook.BATTLE_POWER_PCT, pct = 0.05, blurb = "主将战力+5%"),
    )

    val equips: List<EquipDef> = listOf(
        EquipDef("qinglong", "青龙偃月刀", EquipSlot.WEAPON, war = 8, uniqueOwnerId = "guan_yu", blurb = "关羽专属兵刃"),
        EquipDef("zhangba", "丈八蛇矛", EquipSlot.WEAPON, war = 8, uniqueOwnerId = "zhang_fei", blurb = "张飞专属兵刃"),
        EquipDef("longdan", "龙胆亮银枪", EquipSlot.WEAPON, war = 7, uniqueOwnerId = "zhao_yun", blurb = "赵云专属长枪"),
        EquipDef("fangtian", "方天画戟", EquipSlot.WEAPON, war = 9, uniqueOwnerId = "lu_bu", blurb = "吕布专属戟"),
        EquipDef("yitian", "倚天剑", EquipSlot.WEAPON, war = 6, uniqueOwnerId = "cao_cao", blurb = "曹操佩剑"),
        EquipDef("shuanggu", "双股剑", EquipSlot.WEAPON, war = 5, uniqueOwnerId = "liu_bei", blurb = "刘备佩剑"),
        EquipDef("shuangdao", "鸳鸯刀", EquipSlot.WEAPON, war = 5, uniqueOwnerId = "sun_shangxiang", blurb = "孙尚香双刀"),
        EquipDef("liannu", "诸葛连弩", EquipSlot.WEAPON, war = 4, intellect = 3, uniqueOwnerId = "zhuge_liang", blurb = "孔明机关弩"),
        EquipDef("chitu", "赤兔马", EquipSlot.HORSE, lead = 4, war = 4, uniqueOwnerId = "lu_bu", blurb = "人中吕布，马中赤兔"),
        EquipDef("jueying", "绝影", EquipSlot.HORSE, lead = 5, uniqueOwnerId = "cao_cao", blurb = "曹操坐骑"),
        EquipDef("dilu", "的卢", EquipSlot.HORSE, lead = 3, charm = 2, uniqueOwnerId = "liu_bei", blurb = "刘备坐骑"),
        EquipDef("halou", "乌骓", EquipSlot.HORSE, lead = 3, war = 2, uniqueOwnerId = "zhao_yun", blurb = "赵云坐骑"),
        EquipDef("jinhuang", "黄骠马", EquipSlot.HORSE, lead = 3, war = 2, uniqueOwnerId = "ma_chao", blurb = "马超坐骑"),
        EquipDef("baiyu", "白羽扇", EquipSlot.TREASURE, intellect = 6, uniqueOwnerId = "zhuge_liang", blurb = "孔明羽扇"),
        EquipDef("mengde_shu", "孟德新书", EquipSlot.TREASURE, politics = 5, intellect = 3, uniqueOwnerId = "cao_cao", blurb = "曹操兵书"),
        EquipDef("zhouyu_pao", "大都督印", EquipSlot.TREASURE, lead = 4, intellect = 3, uniqueOwnerId = "zhou_yu", blurb = "周瑜印信"),
        EquipDef("sima_tao", "韬略册", EquipSlot.TREASURE, intellect = 5, politics = 2, uniqueOwnerId = "sima_yi", blurb = "司马懿秘册"),
        EquipDef("guojia_ce", "十胜十败册", EquipSlot.TREASURE, intellect = 5, uniqueOwnerId = "guo_jia", blurb = "郭嘉奇策摘要"),
    )

    init {
        val ids = cities.map { it.id }.toSet()
        val forceIds = forces.map { it.id }.toSet()
        require(ids.size == 40) { "cities ${ids.size} $ids" }
        require(cities.count { it.isPass } == 7) { "passes ${cities.count { it.isPass }}" }
        require(forces.size == 8) { "forces ${forces.size}" }
        require(officers.size == 225) { "officers ${officers.size}" }
        require(officers.map { it.id }.toSet().size == officers.size) { "duplicate officer" }
        require(skills.map { it.id }.toSet().size == skills.size) { "duplicate skill" }
        require(equips.map { it.id }.toSet().size == equips.size) { "duplicate equip" }
        val skillIds = skills.map { it.id }.toSet()
        for (city in cities) {
            if (city.startForce != null) require(city.startForce in forceIds) { city.startForce }
            require(city.tier in 1..3) { "${city.id} tier ${city.tier}" }
            require(city.regionId.isNotBlank()) { "${city.id} region" }
            require(city.incomeScale in 0.2f..1.0f) { "${city.id} incomeScale" }
            if (city.isPass) {
                require(city.passBonus > 0) { "${city.id} passBonus" }
                require(city.links.size in 1..3) { "${city.id} pass degree ${city.links.size}" }
            }
            require(city.links.all { it in ids && it != city.id }) { "${city.id} -> ${city.links}" }
            for (link in city.links) {
                val back = cities.first { it.id == link }.links
                require(city.id in back) { "${city.id} -> $link back=$back" }
            }
        }
        for (force in forces) {
            require(officers.any { it.id == force.rulerId && it.forceId == force.id })
            require(cities.any { it.startForce == force.id }) { "force ${force.id} has no city" }
        }
        for (officer in officers) {
            require(officer.cityId in ids) { "${officer.id} city ${officer.cityId}" }
            if (officer.forceId != null) require(forces.any { it.id == officer.forceId })
            require(officer.skillIds.all { it in skillIds }) { "${officer.id} skill ${officer.skillIds}" }
        }
        for (equip in equips) {
            if (equip.uniqueOwnerId != null) require(officers.any { it.id == equip.uniqueOwnerId }) { equip.id }
        }
    }

    fun force(id: String): ForceDef = forces.first { it.id == id }

    fun city(id: String): CityDef = cities.first { it.id == id }

    fun officer(id: String): OfficerDef = officers.first { it.id == id }

    fun skill(id: String): SkillDef = skills.first { it.id == id }

    fun equip(id: String): EquipDef = equips.first { it.id == id }

    fun skillsOf(officerId: String): List<SkillDef> =
        officer(officerId).skillIds.map { skill(it) }

    fun uniqueEquipsFor(officerId: String): List<EquipDef> =
        equips.filter { it.uniqueOwnerId == officerId }
}

private fun officer(
    id: String,
    name: String,
    courtesy: String,
    lead: Int,
    war: Int,
    intellect: Int,
    politics: Int,
    charm: Int,
    troop: Troop,
    forceId: String?,
    cityId: String,
    loyalty: Int,
    bio: String,
    skillIds: List<String> = emptyList(),
) = OfficerDef(id, name, courtesy, lead, war, intellect, politics, charm, troop, forceId, cityId, loyalty, bio, skillIds)

private fun city(
    id: String,
    name: String,
    x: Float,
    y: Float,
    startForce: String?,
    gold: Int,
    food: Int,
    troops: Int,
    agri: Int,
    commerce: Int,
    defense: Int,
    regionId: String,
    tier: Int = 2,
) = CityDef(
    id = id,
    name = name,
    x = x,
    y = y,
    startForce = startForce,
    gold = gold,
    food = food,
    troops = troops,
    agri = agri,
    commerce = commerce,
    defense = defense,
    kind = CityKind.CITY,
    tier = tier,
    regionId = regionId,
)

private fun pass(
    id: String,
    name: String,
    x: Float,
    y: Float,
    startForce: String?,
    gold: Int,
    food: Int,
    troops: Int,
    agri: Int,
    commerce: Int,
    defense: Int,
    regionId: String,
    passBonus: Int,
) = CityDef(
    id = id,
    name = name,
    x = x,
    y = y,
    startForce = startForce,
    gold = gold,
    food = food,
    troops = troops,
    agri = agri,
    commerce = commerce,
    defense = defense,
    kind = CityKind.PASS,
    tier = 3,
    regionId = regionId,
    passBonus = passBonus,
    incomeScale = 0.4f,
)

private fun buildCities(): List<CityDef> {
    val base = listOf(
        // 冀 / 幽 / 并
        city("ye", "邺", 0.58f, 0.14f, "yuan", 900, 2600, 5200, 62, 58, 48, "ji", tier = 1),
        city("nanpi", "南皮", 0.68f, 0.18f, "yuan", 480, 1400, 2400, 50, 42, 36, "ji"),
        city("pingyuan", "平原", 0.60f, 0.26f, "yuan", 420, 1200, 2000, 44, 36, 32, "ji"),
        city("beihai", "北海", 0.76f, 0.22f, "yuan", 360, 1000, 1600, 40, 38, 30, "you"),
        city("jinyang", "晋阳", 0.48f, 0.10f, "yuan", 380, 1100, 1800, 42, 34, 40, "bing"),
        // 兖 / 豫 / 徐
        city("puyang", "濮阳", 0.56f, 0.34f, "cao", 360, 1100, 1800, 42, 40, 40, "yan"),
        city("chenliu", "陈留", 0.52f, 0.42f, "cao", 420, 1300, 2200, 48, 44, 36, "yan"),
        city("xuchang", "许昌", 0.54f, 0.50f, "cao", 800, 2000, 4000, 55, 60, 50, "yu", tier = 1),
        city("xiaopei", "小沛", 0.68f, 0.38f, "liu", 280, 800, 1600, 32, 30, 34, "xu"),
        city("xiapi", "下邳", 0.78f, 0.40f, null, 260, 700, 900, 34, 32, 36, "xu"),
        city("shouchun", "寿春", 0.70f, 0.52f, null, 340, 1000, 1200, 44, 40, 38, "yang"),
        city("qiao", "谯", 0.62f, 0.46f, "cao", 300, 900, 1400, 40, 36, 34, "yu"),
        city("runan", "汝南", 0.58f, 0.56f, "cao", 320, 950, 1300, 42, 38, 34, "yu"),
        // 司隶 / 南阳
        city("luoyang", "洛阳", 0.40f, 0.40f, "cao", 220, 700, 1200, 26, 22, 34, "sili", tier = 1),
        city("changan", "长安", 0.28f, 0.42f, null, 280, 800, 1100, 30, 28, 42, "sili", tier = 1),
        city("wan", "宛", 0.48f, 0.56f, "cao", 360, 1100, 1600, 44, 42, 40, "nanyang"),
        // 凉
        city("tianshui", "天水", 0.16f, 0.34f, "ma", 320, 900, 2000, 34, 24, 36, "liang"),
        city("anding", "安定", 0.22f, 0.28f, "ma", 240, 700, 1200, 28, 20, 34, "liang"),
        // 益 / 汉中
        city("hanzhong", "汉中", 0.30f, 0.58f, "lu", 400, 1100, 1600, 40, 30, 62, "hanzhong", tier = 1),
        city("chengdu", "成都", 0.16f, 0.74f, "zhang", 860, 2400, 2100, 66, 52, 55, "yi", tier = 1),
        city("yongan", "永安", 0.34f, 0.72f, "zhang", 320, 900, 1200, 38, 34, 48, "yi"),
        city("shangyong", "上庸", 0.38f, 0.62f, null, 220, 650, 800, 30, 26, 40, "jing"),
        // 荆
        city("xiangyang", "襄阳", 0.48f, 0.64f, "biao", 720, 1900, 2500, 58, 60, 46, "jing", tier = 1),
        city("jiangling", "江陵", 0.52f, 0.74f, "biao", 420, 1300, 1500, 50, 48, 38, "jing"),
        city("changsha", "长沙", 0.56f, 0.84f, "biao", 300, 900, 1100, 42, 36, 30, "jing"),
        city("guiyang", "桂阳", 0.54f, 0.90f, "biao", 220, 650, 800, 34, 30, 26, "jing"),
        city("xinye", "新野", 0.50f, 0.58f, "biao", 260, 750, 1000, 36, 34, 32, "jing"),
        city("jiangxia", "江夏", 0.60f, 0.68f, "biao", 300, 850, 1100, 38, 36, 36, "jing"),
        // 扬 / 江东
        city("wu", "吴郡", 0.82f, 0.68f, "sun", 520, 1400, 2000, 48, 64, 40, "yang", tier = 1),
        city("kuaiji", "会稽", 0.88f, 0.78f, "sun", 360, 1000, 1300, 40, 52, 30, "yang"),
        city("jianye", "建业", 0.74f, 0.62f, "sun", 400, 1200, 1600, 44, 50, 42, "yang"),
        city("lujiang", "庐江", 0.66f, 0.60f, null, 280, 800, 900, 36, 34, 34, "yang"),
        // 交
        city("hepu", "合浦", 0.46f, 0.96f, null, 200, 600, 700, 28, 34, 24, "jiao"),
        // 关隘
        pass("hulao", "虎牢关", 0.46f, 0.42f, "cao", 80, 400, 1400, 12, 10, 72, "sili", 18),
        pass("tongguan", "潼关", 0.34f, 0.40f, null, 70, 350, 1300, 10, 8, 78, "sili", 22),
        pass("yangping", "阳平关", 0.28f, 0.52f, "lu", 90, 450, 1500, 14, 10, 80, "hanzhong", 24),
        pass("jianmen", "剑阁", 0.22f, 0.66f, null, 60, 300, 1400, 8, 6, 84, "yi", 26),
        pass("jiameng", "葭萌关", 0.26f, 0.68f, null, 60, 280, 1200, 8, 6, 76, "yi", 20),
        pass("wuguan", "武关", 0.40f, 0.52f, null, 70, 320, 1100, 10, 8, 74, "nanyang", 18),
        pass("ruxu", "濡须口", 0.70f, 0.58f, null, 90, 400, 1300, 12, 14, 70, "yang", 16),
    )
    val roads = listOf(
        // 河北走廊
        "ye" to "nanpi",
        "ye" to "pingyuan",
        "ye" to "jinyang",
        "nanpi" to "pingyuan",
        "nanpi" to "beihai",
        "pingyuan" to "beihai",
        "pingyuan" to "puyang",
        "jinyang" to "anding",
        // 兖豫徐
        "puyang" to "chenliu",
        "puyang" to "xiaopei",
        "chenliu" to "xuchang",
        "chenliu" to "qiao",
        "chenliu" to "hulao",
        "xuchang" to "qiao",
        "xuchang" to "runan",
        "xuchang" to "xiaopei",
        "xuchang" to "wan",
        "xiaopei" to "xiapi",
        "xiapi" to "beihai",
        "xiapi" to "shouchun",
        "qiao" to "shouchun",
        "runan" to "xinye",
        "runan" to "wan",
        // 司隶关中
        "hulao" to "luoyang",
        "luoyang" to "tongguan",
        "tongguan" to "changan",
        "changan" to "anding",
        "anding" to "tianshui",
        "tianshui" to "yangping",
        "changan" to "yangping",
        "changan" to "wuguan",
        "wan" to "wuguan",
        "wuguan" to "xinye",
        // 汉中入蜀
        "yangping" to "hanzhong",
        "hanzhong" to "jianmen",
        "jianmen" to "chengdu",
        "hanzhong" to "jiameng",
        "jiameng" to "yongan",
        "jiameng" to "chengdu",
        "chengdu" to "yongan",
        "hanzhong" to "shangyong",
        "shangyong" to "xiangyang",
        // 荆襄
        "xinye" to "xiangyang",
        "xiangyang" to "jiangling",
        "xiangyang" to "jiangxia",
        "jiangling" to "changsha",
        "jiangling" to "jiangxia",
        "changsha" to "guiyang",
        "guiyang" to "hepu",
        "changsha" to "hepu",
        "jiangxia" to "lujiang",
        "yongan" to "jiangling",
        // 江淮江东
        "shouchun" to "ruxu",
        "ruxu" to "lujiang",
        "ruxu" to "jianye",
        "lujiang" to "jianye",
        "jianye" to "wu",
        "wu" to "kuaiji",
        "jiangxia" to "jianye",
    )
    val linksOf = mutableMapOf<String, MutableSet<String>>()
    for ((left, right) in roads) {
        linksOf.getOrPut(left) { linkedSetOf() }.add(right)
        linksOf.getOrPut(right) { linkedSetOf() }.add(left)
    }
    return base.map { node ->
        val links = linksOf[node.id].orEmpty().toList()
        require(links.isNotEmpty()) { "orphan ${node.id}" }
        node.copy(links = links)
    }
}
