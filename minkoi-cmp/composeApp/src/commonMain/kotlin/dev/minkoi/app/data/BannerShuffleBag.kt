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
