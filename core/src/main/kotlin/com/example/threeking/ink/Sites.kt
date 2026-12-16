package com.example.threeking.ink

import org.json.JSONObject

enum class SiteKind(val label: String) {
    CITY("城池"),
    PASS("关隘"),
    PORT("港口"),
}

data class Site(
    val id: String,
    val name: String,
    val kind: SiteKind,
    val x: Float,
    val y: Float,
    val region: String,
    val tier: Int,
    val startForce: String?,
    val note: String,
    val links: List<String>,
)

object SiteIO {
    fun parse(text: String): List<Site> {
        val array = JSONObject(text).getJSONArray("sites")
        val sites = ArrayList<Site>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val links = item.getJSONArray("links")
            sites += Site(
                id = item.getString("id"),
                name = item.getString("name"),
                kind = SiteKind.valueOf(item.getString("kind")),
                x = item.getDouble("x").toFloat(),
                y = item.getDouble("y").toFloat(),
                region = item.getString("region"),
                tier = item.getInt("tier"),
                startForce = if (item.isNull("startForce")) null else item.getString("startForce"),
                note = item.optString("note"),
                links = List(links.length()) { links.getString(it) },
            )
        }
        return sites
    }
}

object Names {
    val region: Map<String, String> = mapOf(
        "ji" to "冀州",
        "you" to "幽州",
        "bing" to "并州",
        "yan" to "兖州",
        "yu" to "豫州",
        "xu" to "徐州",
        "sili" to "司隶",
        "nanyang" to "南阳",
        "liang" to "凉州",
        "hanzhong" to "汉中",
        "yi" to "益州",
        "jing" to "荆州",
        "yang" to "扬州",
        "jiao" to "交州",
        "liaodong" to "辽东",
        "nanzhong" to "南中",
    )

    val force: Map<String, String> = mapOf(
        "cao" to "曹操",
        "yuan" to "袁绍",
        "liu" to "刘备",
        "sun" to "孙权",
        "biao" to "刘表",
        "zhang" to "刘璋",
        "ma" to "马腾",
        "lu" to "张鲁",
    )

    fun regionOf(id: String): String = region[id] ?: id
    fun forceOf(id: String?): String = if (id == null) "无主" else force[id] ?: id
}
