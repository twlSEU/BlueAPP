package com.example.blue.feature.diary

// Localized indices of the bundled image labeler. Store stable IDs, not localized strings.
// https://developers.google.com/ml-kit/vision/image-labeling/label-map
internal object PhotoLabels {
    private val names = """
        团队 篝火 漫画 雪山 冰山 便当 - 水槽 玩具 雕像
        芝士汉堡 拖拉机 雪橇 水族馆 马戏团 - 坐姿 胡须 桥 紧身裤
        鸟 漂流 公园 - 工厂 毕业 瓷器 树枝 花瓣 靠垫
        太阳镜 基础设施 摩天轮 海鱼 潜水服 牧羊犬 帆船 水彩画 比赛 悬崖
        羽毛球 野生动物 自行车 体育场 - 船 微笑 冲浪板 快餐 日落
        热狗 短裤 公交车 斗牛 天空 沙鼠 岩石 互动 连衣裙 脚趾
        - 熊 吃饭 塔 砖墙 杂物 人物 帆板 泳装 滚轮
        露营 游乐场 浴室 欢笑 气球 演唱会 舞会 施工 商品 礁石
        野餐 花环 手推车 拳击 项链 手链 娱乐场 挡风玻璃 楼梯 电脑
        厨具 黑白照片 椅子 海报 酒吧 沉船 码头 社区 洞穴探险 洞穴
        领带 橱柜 水下 小丑 夜店 骑行 彗星 学士帽 跑道 圣诞节
        教堂 时钟 人物 牛 丛林 书桌 冰壶 美食 猫 果汁
        粗麦粉 截图 团队 天际线 - 毛绒玩具 饼干 瓷砖 光明节 钩织
        滑板运动 帆船 指甲 可乐 餐具 菜单 - 纱丽 绒毛 口袋
        霓虹灯 冰柱 糕点 链条 舞蹈 沙丘 圣诞老人 感恩节 礼服 嘴巴
        沙漠 恐龙 便装 火焰 卧室 护目镜 龙 沙发 雪橇 帽子
        白板 帽子 冰淇淋 骑士 针织帽 球衣 围巾 度假 球场 黑板
        音乐 纪念碑 保险杠 长板 水鸟 皮肤 网 糖霜 斑点狗 快艇
        树干 咖啡 足球 布偶猫 美食 站姿 虚构作品 水果 河粉 仙女棒
        演示 秋千 梗犬 森林 旗帜 军舰 脚 夹克 - 枕头
        - 洗澡 冰川 体操 耳朵 植物 贝壳 祖辈 遗迹 睫毛
        双层床 平衡 徒步 马 闪光 茶碟 头发 微缩模型 人群 窗帘
        图标 猫 兽群 昆虫 冰 手镯 翻盖 首饰 编织 桌饰
        外套 爱 肌肉 摩托车 金钱 清真寺 餐具 舞厅 皮划艇 休闲
        小票 湖泊 灯塔 马具 皮革 角 肩带 乐高 潜水 紧身裤
        泳池 乐器 音乐剧 金属 月亮 西装 婚姻 手机 民兵 桌布
        聚会 星云 新闻 报纸 - 钢琴 植物 护照 企鹅 四国犬
        宫殿 花垫 马球 纸张 流行音乐 小船 披萨 宠物 拼布 笼子
        滑板 冲浪 橄榄球 口红 河流 比赛 划船 道路 跑步 房间
        屋顶 星星 运动 鞋 漂流 太空 睡眠 皮肤 游泳 学校
        寿司 双人沙发 超人 酷 滑雪 潜艇 歌曲 课堂 摩天大楼 火山
        电视 缰绳 纹身 火车 扶手 杯子 车辆 手提包 灯罩 活动
        葡萄酒 翅膀 车轮 滑水 网页 - - 牧场 钓鱼 爱心
        棉花 卡布奇诺 面包 沙子 - 博物馆 直升机 山 鸭子 土壤
        乌龟 鳄鱼 音乐家 运动鞋 羊毛 戒指 歌手 嘉年华 单板滑雪 滑水
        墙壁 火箭 台面 海滩 彩虹 树枝 胡子 花园 礼服 田野
        狗 超级英雄 花 餐垫 音箱 大教堂 建筑 飞机 皮毛 公牛
        长椅 寺庙 蝴蝶 模特 马拉松 针线活 厨房 城堡 极光 幼虫
        赛车 - 客机 大坝 纺织品 新郎 玩乐 蒸汽 蔬菜 独轮车
        牛仔裤 花盆 抽屉 蛋糕 扶手 航空 - 雾 烟花 农场
        海豹 架子 刘海 闪电 厢式车 无毛猫 轮胎 牛仔布 草原 浮潜
        雨伞 沥青 帆船 猎犬 图案 晚餐 头纱 瀑布 - 午餐
        里程表 宝宝 眼镜 汽车 飞行器 手 牛仔竞技 峡谷 餐食 垒球
        酒 新娘 沼泽 馅饼 包 小丑 反派 军队 独木舟 自拍
        人力车 谷仓 射箭 航天 - 风暴 头盔
    """.trim().split(Regex("\\s+"))

    private val groups = mapOf(
        "动物" to "猫 狗 鸟 马 企鹅 牛 鸭子 海鱼 蝴蝶 乌龟 宠物 牧羊犬 布偶猫 梗犬 斑点狗 熊",
        "美食" to "餐食 吃饭 便当 菜单 面包 寿司 披萨 午餐 晚餐 糕点 火锅 蛋糕 河粉 快餐 水果 冰淇淋 热狗 饼干 蔬菜",
        "风景" to "天空 海滩 田野 森林 日落 湖泊 河流 山 彩虹 草原 冰川 瀑布 星空 悬崖 极光",
        "运动" to "跑步 骑行 游泳 足球 滑雪 体操 羽毛球 滑板 马拉松 冲浪",
        "人物" to "自拍 人群 宝宝 祖辈 新娘 新郎",
        "植物" to "花 花瓣 树枝 森林 树干 丛林",
        "饮品" to "咖啡 卡布奇诺 可乐 果汁 酒 葡萄酒",
    ).mapValues { it.value.split(' ').toSet() }
    private val aliases = mapOf(
        "天空" to "蓝天 白云 云朵 云彩 sky", "日落" to "夕阳 晚霞 黄昏 落日 傍晚 sunset",
        "自拍" to "自拍照 自拍像 selfie", "人物" to "人像 人物照 人脸 人物肖像 portrait",
        "海滩" to "沙滩 海边 大海 海岸 beach", "截图" to "截屏 屏幕截图 screenshot",
        "猫" to "猫咪 小猫 喵星人 cat", "狗" to "狗狗 小狗 狗子 汪星人 dog",
        "美食" to "饭菜 食物 美餐 food", "花" to "鲜花 花朵 花卉 flower",
        "山" to "高山 山峰 山川", "汽车" to "轿车 小汽车 car", "风景" to "景色 自然风光",
        "宝宝" to "小孩 婴儿 宝贝", "毕业" to "毕业照", "小票" to "收据 票据",
    )

    // Require stronger evidence for incidental detail (e.g. a hand in a flower photo).
    private val incidental = setOf(17, 57, 59, 78, 149, 175, 196, 204, 209, 216, 297, 356, 402, 425)
    fun keep(id: Int, confidence: Float): Boolean =
        names.getOrNull(id)?.let { it != "-" } == true && (id !in incidental || confidence >= .92f)

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrEmpty() || raw == "!") return emptyList()
        val labels = raw.split(',').mapNotNull { it.toIntOrNull()?.let(names::getOrNull) }
            .filterNot { it == "-" }.toMutableSet()
        if (labels.any { it.endsWith("猫") }) labels.add("猫")
        if (labels.any { it.endsWith("狗") || it.endsWith("犬") }) labels.add("狗")
        for ((group, related) in groups) if (labels.any { it in related }) labels.add(group)
        return labels.toList()
    }

    fun matches(tags: List<String>, keyword: String): Boolean {
        if (keyword.isBlank()) return true
        return keyword.trim().lowercase().split(Regex("\\s+")).all { term ->
            tags.any { it.contains(term) || aliases[it]?.contains(term) == true }
        }
    }
}
