package dev.minkoi.app.data

import kotlin.math.floor
import kotlin.random.Random

data class BannerPick(
    val src: String,
    val cycle: Int,
)

object MinkoiBannerMasters {
    private val pairs: List<Pair<String, String>> = listOf(
        "alya/pc/02" to "alya/phone/05",
        "alya/pc/03" to "alya/phone/16",
        "alya/pc/04" to "alya/phone/17",
        "alya/pc/05" to "alya/phone/18",
        "alya/pc/06" to "alya/phone/12",
        "alya/pc/07" to "alya/phone/08",
        "alya/pc/08" to "alya/phone/01",
        "alya/pc/09" to "alya/phone/06",
        "alya/pc/10" to "alya/phone/11",
        "alya/pc/11" to "alya/phone/13",
        "alya/pc/13" to "alya/phone/07",
        "hinako/pc/03" to "hinako/phone/03",
        "hinako/pc/04" to "hinako/phone/04",
        "hinako/pc/05" to "hinako/phone/09",
        "hinako/pc/06" to "hinako/phone/05",
        "hinako/pc/07" to "hinako/phone/06",
        "hinako/pc/08" to "hinako/phone/07",
        "hinako/pc/09" to "hinako/phone/10",
        "kaoruko/pc/01" to "kaoruko/phone/04",
        "kaoruko/pc/02" to "kaoruko/phone/05",
        "kaoruko/pc/03" to "kaoruko/phone/06",
        "kaoruko/pc/04" to "kaoruko/phone/07",
        "kaoruko/pc/05" to "kaoruko/phone/08",
        "kaoruko/pc/06" to "kaoruko/phone/09",
        "kaoruko/pc/07" to "kaoruko/phone/03",
        "kaoruko/pc/08" to "kaoruko/phone/10",
        "mahiru/pc/02" to "mahiru/phone/03",
        "mahiru/pc/03" to "mahiru/phone/04",
        "mahiru/pc/04" to "mahiru/phone/05",
        "mahiru/pc/05" to "mahiru/phone/06",
        "mahiru/pc/06" to "mahiru/phone/07",
        "mahiru/pc/07" to "mahiru/phone/08",
        "mahiru/pc/08" to "mahiru/phone/09",
        "mahiru/pc/09" to "mahiru/phone/11",
        "mahiru/pc/12" to "mahiru/phone/10",
        "nakanomiku/pc/01" to "nakanomiku/phone/02",
        "nakanomiku/pc/02" to "nakanomiku/phone/06",
        "nakanomiku/pc/03" to "nakanomiku/phone/07",
        "nakanomiku/pc/04" to "nakanomiku/phone/08",
        "nakanomiku/pc/05" to "nakanomiku/phone/01",
        "nakanomiku/pc/06" to "nakanomiku/phone/05",
        "nakanomiku/pc/08" to "nakanomiku/phone/13",
        "nakanomiku/pc/10" to "nakanomiku/phone/03",
        "hoshinoruby/pc/03" to "hoshinoruby/phone/11",
        "sakuramiku/pc/02" to "sakuramiku/phone/03",
        "sakuramiku/pc/03" to "sakuramiku/phone/04",
        "sakuramiku/pc/04" to "sakuramiku/phone/05",
        "sakuramiku/pc/05" to "sakuramiku/phone/02",
        "sakuramiku/pc/06" to "sakuramiku/phone/06",
        "sakuramiku/pc/07" to "sakuramiku/phone/07",
        "sakuramiku/pc/08" to "sakuramiku/phone/08",
        "sakuramiku/pc/09" to "sakuramiku/phone/01",
        "shinobu/pc/02" to "shinobu/phone/05",
        "shinobu/pc/03" to "shinobu/phone/02",
        "shinobu/pc/04" to "shinobu/phone/03",
        "shinobu/pc/05" to "shinobu/phone/01",
        "umi/pc/03" to "umi/phone/02",
        "umi/pc/04" to "umi/phone/03",
        "umi/pc/05" to "umi/phone/06",
        "umi/pc/06" to "umi/phone/09",
        "umi/pc/07" to "umi/phone/11",
        "umi/pc/08" to "umi/phone/05",
        "umi/pc/09" to "umi/phone/07",
        "umi/pc/10" to "umi/phone/08",
        "umi/pc/11" to "umi/phone/10",
        "umi/pc/12" to "umi/phone/04",
        "chinatsu/pc/01" to "chinatsu/phone/01",
        "chinatsu/pc/02" to "chinatsu/phone/03",
        "chinatsu/pc/03" to "chinatsu/phone/04",
        "chinatsu/pc/04" to "chinatsu/phone/05",
        "chinatsu/pc/05" to "chinatsu/phone/06",
        "chinatsu/pc/06" to "chinatsu/phone/07",
        "chinatsu/pc/07" to "chinatsu/phone/08",
        "chinatsu/pc/08" to "chinatsu/phone/09",
        "chinatsu/pc/10" to "chinatsu/phone/10",
        "chinatsu/pc/11" to "chinatsu/phone/11",
        "chinatsu/pc/12" to "chinatsu/phone/12",
        "chinatsu/pc/13" to "chinatsu/phone/13",
        "chinatsu/pc/14" to "chinatsu/phone/14",
        "chinatsu/pc/15" to "chinatsu/phone/15",
        "chinatsu/pc/16" to "chinatsu/phone/16",
        "chinatsu/pc/17" to "chinatsu/phone/17",
        "chinatsu/pc/18" to "chinatsu/phone/18",
        "chinatsu/pc/19" to "chinatsu/phone/19",
        "chinatsu/pc/20" to "chinatsu/phone/20",
        "chinatsu/pc/21" to "chinatsu/phone/21",
        "chinatsu/pc/22" to "chinatsu/phone/22",
        "chinatsu/pc/23" to "chinatsu/phone/23",
        "chinatsu/pc/24" to "chinatsu/phone/24",
        "chinatsu/pc/25" to "chinatsu/phone/25",
        "chinatsu/pc/26" to "chinatsu/phone/26",
        "chinatsu/pc/27" to "chinatsu/phone/27",
        "chinatsu/pc/28" to "chinatsu/phone/28",
        "chinatsu/pc/29" to "chinatsu/phone/29",
        "chinatsu/pc/30" to "chinatsu/phone/30",
        "chinatsu/pc/31" to "chinatsu/phone/31",
        "chinatsu/pc/32" to "chinatsu/phone/32",
        "chinatsu/pc/33" to "chinatsu/phone/33",
        "chinatsu/pc/34" to "chinatsu/phone/34",
        "chinatsu/pc/35" to "chinatsu/phone/35",
        "chinatsu/pc/36" to "chinatsu/phone/36",
        "chinatsu/pc/37" to "chinatsu/phone/37",
        "chinatsu/pc/38" to "chinatsu/phone/38",
        "chinatsu/pc/39" to "chinatsu/phone/39",
        "chinatsu/pc/40" to "chinatsu/phone/40",
        "chinatsu/pc/41" to "chinatsu/phone/41",
        "chinatsu/pc/42" to "chinatsu/phone/42",
        "chinatsu/pc/43" to "chinatsu/phone/43",
        "chinatsu/pc/44" to "chinatsu/phone/44",
        "chinatsu/pc/45" to "chinatsu/phone/45",
        "chinatsu/pc/46" to "chinatsu/phone/46",
        "chinatsu/pc/47" to "chinatsu/phone/47",
        "chinatsu/pc/48" to "chinatsu/phone/48",
        "chinatsu/pc/49" to "chinatsu/phone/49",
        "chinatsu/pc/50" to "chinatsu/phone/50",
        "chinatsu/pc/51" to "chinatsu/phone/51",
        "chinatsu/pc/52" to "chinatsu/phone/52",
        "chinatsu/pc/53" to "chinatsu/phone/53",
        "chinatsu/pc/54" to "chinatsu/phone/54",
        "chinatsu/pc/55" to "chinatsu/phone/55",
        "chinatsu/pc/56" to "chinatsu/phone/56",
        "chinatsu/pc/57" to "chinatsu/phone/57",
        "chinatsu/pc/58" to "chinatsu/phone/58",
        "chinatsu/pc/59" to "chinatsu/phone/59",
        "kubo/pc/01" to "kubo/phone/01",
        "kubo/pc/02" to "kubo/phone/02",
        "kubo/pc/03" to "kubo/phone/03",
        "kubo/pc/04" to "kubo/phone/04",
        "kubo/pc/05" to "kubo/phone/05",
        "kubo/pc/12" to "kubo/phone/06",
        "kubo/pc/14" to "kubo/phone/11",
        "kubo/pc/19" to "kubo/phone/07",
        "kubo/pc/21" to "kubo/phone/08",
        "kubo/pc/24" to "kubo/phone/09",
        "kubo/pc/27" to "kubo/phone/10",
    )

    private val masterByUrl: Map<String, String> = buildMap(pairs.size * 2) {
        for ((pc, phone) in pairs) {
            put("assets/banners/$pc.webp", pc)
            put("assets/banners/$phone.webp", pc)
        }
    }

    fun masterOf(url: String): String = masterByUrl[url] ?: url
}

class BannerShuffleBag(
    pool: List<String>,
    private val masterOf: (String) -> String,
    private val random: () -> Double = Random.Default::nextDouble,
) {
    private val urls: List<String> = pool.filter { it.isNotBlank() }.distinct()
    private val recent = ArrayList<String>(3)
    private val remaining = ArrayList<String>(urls.size)
    private var cycle: Int = 0

    private fun refill() {
        remaining.clear()
        remaining.addAll(urls)
        for (i in remaining.lastIndex downTo 1) {
            val r = random().coerceIn(0.0, 0.9999999999999999)
            val j = floor(r * (i + 1)).toInt().coerceIn(0, i)
            val tmp = remaining[i]
            remaining[i] = remaining[j]
            remaining[j] = tmp
        }
        cycle++
    }

    fun peek(
        recentMasters: List<String> = emptyList(),
        excluded: Set<String> = emptySet(),
    ): BannerPick? {
        if (urls.isEmpty()) return null
        if (remaining.isEmpty()) refill()
        val avoidCount = minOf(3, (urls.size - 1).coerceAtLeast(0))
        val avoid = recent.take(avoidCount).toSet()
        val eligible = remaining.filter { src -> src !in avoid && src !in excluded }
        if (eligible.isEmpty()) return null

        // Keep shuffle order as the tiebreaker; relax oldest master first.
        for (n in recentMasters.size downTo 0) {
            val masters = recentMasters.take(n).toSet()
            val src = eligible.firstOrNull { url -> masterOf(url) !in masters }
            if (src != null) return BannerPick(src = src, cycle = cycle)
        }
        return null
    }

    fun commit(pick: BannerPick): Boolean {
        if (pick.cycle != cycle) return false
        val index = remaining.indexOf(pick.src)
        if (index < 0) return false
        remaining.removeAt(index)
        recent.add(0, pick.src)
        if (recent.size > 3) {
            recent.subList(3, recent.size).clear()
        }
        return true
    }
}
