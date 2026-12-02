package dev.minkoi.app.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class MinkoiPersona(
    val id: Int,
    val key: String,
    val name: String,
    val shortName: String,
    val role: String,
    val title: String,
    val avatarPath: String,
    val pcBannerCount: Int,
    val phoneBannerCount: Int,
    val defaultPcBannerIndex: Int = 1,
    val accent: Color,
    val accentSecondary: Color,
    val accentHex: String,
    val accentSecondaryHex: String,
    val particleTheme: String,
    val quote: String,
) {
    fun bannerPath(isDesktop: Boolean, oneBasedIndex: Int): String {
        val count = (if (isDesktop) pcBannerCount else phoneBannerCount).coerceAtLeast(1)
        val idx = ((oneBasedIndex - 1) % count + count) % count + 1
        val num = if (idx < 10) "0$idx" else "$idx"
        val role = if (isDesktop) "pc" else "phone"
        return "assets/banners/$key/$role/$num.webp"
    }
}

@Immutable
data class MinkoiTrack(
    val id: Int,
    val personaKey: String,
    val name: String,
    val artist: String,
    val filePath: String,
    val durationLabel: String,
    val durationSec: Float,
)

@Immutable
data class EqPreset(
    val id: String,
    val name: String,
    val description: String,
    val gains: List<Float>,
)

@Immutable
data class SpeedPreset(
    val rate: Float,
    val label: String,
    val subtitle: String,
)

@Immutable
data class SleepOption(
    val minutes: Int,
    val label: String,
    val subtitle: String,
)

@Immutable
data class SocialLink(
    val key: String,
    val name: String,
    val handle: String,
    val url: String,
)

/**
 * Exact 1-to-1 read-only mirror of MINKOI 5.5 `js/config.js` (8 Waifu personas with full banner pools,
 * exact `particleTheme` per persona, 34 tracks with Japanese + Romaji titles, 6 real 5-band EQ presets,
 * 7 speed presets, social links). Leaves all legacy 5.5 files completely untouched.
 */
object MinkoiCatalog {
    val personas: List<MinkoiPersona> = listOf(
        MinkoiPersona(
            id = 0, key = "alya", name = "Alya Kujou", shortName = "Alya",
            role = "Solitary Princess", title = "Alya Sometimes Hides Her Feelings in Russian",
            avatarPath = "assets/avatar_alya.png",
            pcBannerCount = 15, phoneBannerCount = 18, defaultPcBannerIndex = 1,
            accent = Color(0xFF38BDF8), accentSecondary = Color(0xFFF43F5E),
            accentHex = "#38bdf8", accentSecondaryHex = "#f43f5e",
            particleTheme = "snow",
            quote = "Было бы неплохо... (Nếu như vậy thì tốt biết mấy...)",
        ),
        MinkoiPersona(
            id = 1, key = "mahiru", name = "Shiina Mahiru", shortName = "Mahiru",
            role = "Angel of Light", title = "The Angel Next Door",
            avatarPath = "assets/avatar_mahiru.png",
            pcBannerCount = 12, phoneBannerCount = 11, defaultPcBannerIndex = 2,
            accent = Color(0xFFFBBF24), accentSecondary = Color(0xFFF59E0B),
            accentHex = "#fbbf24", accentSecondaryHex = "#f59e0b",
            particleTheme = "stardust",
            quote = "Một tách trà ấm và vài giai điệu dịu êm cho ngày dài nhé, Amane-kun.",
        ),
        MinkoiPersona(
            id = 2, key = "kaoruko", name = "Waguri Kaoruko", shortName = "Kaoruko",
            role = "Blooming Camellia", title = "The Fragrant Flower Blooms with Dignity",
            avatarPath = "assets/avatar_kaoruko.png",
            pcBannerCount = 10, phoneBannerCount = 10, defaultPcBannerIndex = 2,
            accent = Color(0xFFFB7185), accentSecondary = Color(0xFFFDA4AF),
            accentHex = "#fb7185", accentSecondaryHex = "#fda4af",
            particleTheme = "sakura",
            quote = "Bánh ngọt ở tiệm bánh của tớ thơm ngon lắm đấy! Cùng nghe một bản nhạc nhé.",
        ),
        MinkoiPersona(
            id = 3, key = "sakuramiku", name = "Sakura Miku", shortName = "Sakura Miku",
            role = "Blossoming Childhood Friend", title = "Aishiteru Game wo Owarasetai",
            avatarPath = "assets/avatar_sakuramiku.png",
            pcBannerCount = 9, phoneBannerCount = 8, defaultPcBannerIndex = 1,
            accent = Color(0xFFF472B6), accentSecondary = Color(0xFFFB7185),
            accentHex = "#f472b6", accentSecondaryHex = "#fb7185",
            particleTheme = "sakura",
            quote = "Chỉ cần ở cạnh cậu, ngày thường cũng hóa thành mùa xuân rồi.",
        ),
        MinkoiPersona(
            id = 4, key = "shinobu", name = "Shinobu Uzuki", shortName = "Shinobu",
            role = "Midnight Announcer", title = "Tune In to the Midnight Heart",
            avatarPath = "assets/avatar_shinobu.png",
            pcBannerCount = 5, phoneBannerCount = 5, defaultPcBannerIndex = 1,
            accent = Color(0xFFA855F7), accentSecondary = Color(0xFF818CF8),
            accentHex = "#a855f7", accentSecondaryHex = "#818cf8",
            particleTheme = "twilight",
            quote = "Moshi moshi~ Cậu có đang lắng nghe giai điệu đêm nay không?",
        ),
        MinkoiPersona(
            id = 5, key = "hinako", name = "Konohana Hinako", shortName = "Hinako",
            role = "Midnight Storyteller", title = "Saijo no Osewa",
            avatarPath = "assets/avatar_hinako.png",
            pcBannerCount = 9, phoneBannerCount = 10, defaultPcBannerIndex = 1,
            accent = Color(0xFFF9A8D4), accentSecondary = Color(0xFFFB7185),
            accentHex = "#f9a8d4", accentSecondaryHex = "#fb7185",
            particleTheme = "twilight",
            quote = "Hãy để sự tĩnh lặng và tách trà thảo mộc này xoa dịu tâm hồn cậu.",
        ),
        MinkoiPersona(
            id = 6, key = "umi", name = "Asanagi Umi", shortName = "Umi",
            role = "Tide of Dawn", title = "I Made Friends with the Second Prettiest Girl in My Class",
            avatarPath = "assets/avatar_umi.png",
            pcBannerCount = 12, phoneBannerCount = 11, defaultPcBannerIndex = 1,
            accent = Color(0xFF22D3EE), accentSecondary = Color(0xFF0EA5E9),
            accentHex = "#22d3ee", accentSecondaryHex = "#0ea5e9",
            particleTheme = "ocean",
            quote = "Từng đợt sóng sớm mai như đang ngân nga giai điệu của riêng nó vậy.",
        ),
        MinkoiPersona(
            id = 7, key = "nakanomiku", name = "Nakano Miku", shortName = "Nakano Miku",
            role = "No. 3 Sister · Headphones", title = "The Quintessential Quintuplets",
            avatarPath = "assets/avatar_nakanomiku.png",
            pcBannerCount = 10, phoneBannerCount = 15, defaultPcBannerIndex = 1,
            accent = Color(0xFF3B82F6), accentSecondary = Color(0xFF60A5FA),
            accentHex = "#3b82f6", accentSecondaryHex = "#60a5fa",
            particleTheme = "sakura",
            quote = "Đeo tai nghe, ngắm mây trôi và nghe lại giai điệu thân quen cũng bình yên lắm.",
        ),
    )

    val tracks: List<MinkoiTrack> = listOf(
        // Alya (4)
        MinkoiTrack(1, "alya", "可愛くてごめん (Kawaikute Gomen)", "Alya Kujou", "music/alya_01_Kawaikute_Gomen.mp3", "3:35", 215.7f),
        MinkoiTrack(2, "alya", "小さな恋のうた (Chiisana Koi no Uta)", "Alya Kujou", "music/alya_02_Chiisana_Koi_no_Uta.mp3", "4:09", 249.5f),
        MinkoiTrack(3, "alya", "ワールドイズマイン (World is Mine)", "Alya Kujou", "music/alya_03_World_is_Mine.mp3", "4:12", 252.6f),
        MinkoiTrack(4, "alya", "CHE.R.RY", "Alya Kujou", "music/CHE.R.RY.mp3", "3:29", 209.8f),
        // Mahiru (10)
        MinkoiTrack(5, "mahiru", "小さな恋のうた (Chiisana Koi no Uta)", "椎名真昼 (CV.石見舞菜香)", "music/angel_01_Chiisana_Koi_no_Uta.mp3", "5:00", 300.8f),
        MinkoiTrack(6, "mahiru", "うれしい! たのしい! 大好き!", "椎名真昼 (CV.石見舞菜香)", "music/angel_02_Ai_Uta.mp3", "3:35", 215.1f),
        MinkoiTrack(32, "mahiru", "ギフト (Gift)", "椎名真昼 (CV.石見舞菜香)", "music/ギフト 椎名真昼(CV.石見舞菜香).mp3", "5:33", 333.8f),
        MinkoiTrack(33, "mahiru", "バレンタイン・キッス (Valentine Kiss)", "椎名真昼 (CV.石見舞菜香)", "music/バレンタイン・キッス 椎名真昼(CV.石見舞菜香).mp3", "3:35", 215.2f),
        MinkoiTrack(34, "mahiru", "君に届け (Kimi ni Todoke)", "椎名真昼 (CV.石見舞菜香)", "music/君に届け 椎名真昼(CV.石見舞菜香).mp3", "5:10", 310.9f),
        MinkoiTrack(7, "mahiru", "小さな恋のうた (Inst.)", "椎名真昼 (CV.石見舞菜香)", "music/angel_03_Chiisana_Koi_no_Uta_Inst.mp3", "4:24", 264.8f),
        MinkoiTrack(8, "mahiru", "うれしい! たのしい! 大好き! (Inst.)", "椎名真昼 (CV.石見舞菜香)", "music/angel_04_Ai_Uta_Inst.mp3", "3:33", 213.2f),
        MinkoiTrack(9, "mahiru", "Kimi ni Todoke (Inst.)", "Iwami Manaka", "music/angel_05_Kimi_ni_Todoke_Inst.mp3", "5:10", 311.0f),
        MinkoiTrack(10, "mahiru", "Valentine Kiss (Inst.)", "Iwami Manaka", "music/angel_06_Valentine_Kiss_Inst.mp3", "3:35", 215.3f),
        MinkoiTrack(11, "mahiru", "Gift (Inst.)", "Iwami Manaka", "music/angel_07_Gift_Inst.mp3", "5:28", 328.8f),
        // Kaoruko (4)
        MinkoiTrack(12, "kaoruko", "ハレの日に (Hare no Hi ni)", "汐れいら (Reira Ushio)", "music/kaoruko_01_Hare_no_Hi_ni.mp3", "4:37", 277.4f),
        MinkoiTrack(13, "kaoruko", "まなざしは光 (Manazashi wa Hikari)", "キタニタツヤ (Tatsuya Kitani)", "music/kaoruko_02_Manazashi_wa_Hikari.mp3", "3:27", 207.5f),
        MinkoiTrack(14, "kaoruko", "ひとひら (Hitohira)", "原田萌喜 (Kaoru Hana OST)", "music/kaoruko_03_Hitohira.mp3", "4:42", 282.4f),
        MinkoiTrack(15, "kaoruko", "凛太郎と薫子 (Rintaro to Kaoruko)", "原田萌喜 (Kaoru Hana OST)", "music/kaoruko_04_Rintaro_to_Kaoruko.mp3", "1:38", 98.0f),
        // Sakura Miku (2)
        MinkoiTrack(16, "sakuramiku", "君のせいで愛してる (Kimi no Sei de Aishiteru)", "CHiCO with HoneyWorks", "music/sakuramiku_01_Kimi_no_Sei_de_Aishiteru.mp3", "3:51", 231.2f),
        MinkoiTrack(17, "sakuramiku", "リトルワールド (Little World)", "PompadollS", "music/sakuramiku_02_Little_World.mp3", "3:08", 188.3f),
        // Shinobu (2)
        MinkoiTrack(18, "shinobu", "月に向かって撃て (Tsuki ni Mukatte Ute)", "星街すいせい (Hoshimachi Suisei)", "music/shinobu_01_Tsuki_ni_Mukatte_Ute.mp3", "3:15", 196.0f),
        MinkoiTrack(19, "shinobu", "声の軌跡 (Koe no Kiseki)", "Soala", "music/shinobu_02_Koe_no_Kiseki.mp3", "3:19", 199.2f),
        // Hinako (2)
        MinkoiTrack(20, "hinako", "最最最高級のお世話して (Saikoukyuu no Osewa Shite)", "angela", "music/hinako_01_Saikoukyuu_no_Osewa_Shite.mp3", "3:14", 194.2f),
        MinkoiTrack(21, "hinako", "完璧じゃないわたし (Kanpeki ja Nai Watashi)", "前島亜美 (Ami Maeshima)", "music/hinako_02_Kanpeki_ja_Nai_Watashi.mp3", "3:36", 216.8f),
        // Umi (2)
        MinkoiTrack(22, "umi", "Submarine Youth (サブマリンユース)", "reGretGirl", "music/Submarine_Youth.mp3", "3:27", 207.2f),
        MinkoiTrack(23, "umi", "ずっと1番にしてね (Zutto Ichibanni Shitene)", "コレサワ (Koresawa)", "music/Zutto_Ichibanni_Shitene.mp3", "3:33", 213.2f),
        // Nakano Miku (8)
        MinkoiTrack(24, "nakanomiku", "五等分の気持ち (Gotoubun no Kimochi)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "music/五等分の気持ち.mp3", "3:42", 222.3f),
        MinkoiTrack(25, "nakanomiku", "五等分のカタチ (Gotoubun no Katachi)", "中野家の五つ子", "music/五等分のカタチ.mp3", "4:03", 243.8f),
        MinkoiTrack(26, "nakanomiku", "はつこい (Hatsukoi)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "music/はつこい.mp3", "5:14", 314.6f),
        MinkoiTrack(27, "nakanomiku", "五等分の花嫁～ありがとうの花～", "中野家の五つ子 (Nakanoke no Itsutsugo)", "music/五等分の花嫁～ありがとうの花～.mp3", "3:31", 211.1f),
        MinkoiTrack(28, "nakanomiku", "Lovely Music ～三週間前までは白かった～", "中野三玖 (CV: 伊藤美来)", "music/Lovely music～三週間前までは白かった～_.mp3", "4:02", 242.7f),
        MinkoiTrack(29, "nakanomiku", "Memories", "中野家の五つ子", "music/Memories.mp3", "4:01", 241.0f),
        MinkoiTrack(30, "nakanomiku", "たからもの (Takaramono)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "music/たからもの.mp3", "3:27", 207.3f),
        MinkoiTrack(31, "nakanomiku", "五等分の未来 (Gotoubun no Mirai)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "music/五等分の未来.mp3", "3:39", 219.7f),
    )

    /** Exact set of 28 tracks with `js/lyrics/data/track-<id>.json` files (prevents 404s on instrumentals). */
    private val trackIdsWithLyrics: Set<Int> = setOf(
        1, 2, 3, 4, 5, 6, 12, 13, 14, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34,
    )

    fun hasLyrics(trackId: Int): Boolean = trackId in trackIdsWithLyrics

    val eqPresets: List<EqPreset> = listOf(
        EqPreset("hifi", "Studio Reference", "Cân bằng phẳng tiêu chuẩn (Flat Bypass)", listOf(0f, 0f, 0f, 0f, 0f)),
        EqPreset("bass", "Super Bass Boost", "Tăng cường âm trầm & lực kick (+7dB)", listOf(7f, 4f, 0f, 1f, 2f)),
        EqPreset("vocal", "Anime Idol Vocal", "Tôn giọng hát trong trẻo ngọt ngào (+5dB Mid)", listOf(1f, -1f, 5f, 4f, 2f)),
        EqPreset("acoustic", "Acoustic & Piano", "Dịu êm, mộc mạc cho nhạc cụ hòa tấu", listOf(2f, 3f, 0f, 3f, 4f)),
        EqPreset("nightcore", "Crystal Treble", "Âm bổng trong vắt, sắc nét & sôi động", listOf(-3f, 0f, 2f, 6f, 7f)),
        EqPreset("lofi", "Lo-Fi Vintage Tape", "Ấm áp, cắt tần số chói hoài niệm", listOf(-2f, 4f, 2f, -4f, -8f)),
    )

    val speedPresets: List<SpeedPreset> = listOf(
        SpeedPreset(0.5f, "0.5x", "Super Slowed"),
        SpeedPreset(0.75f, "0.75x", "Lo-Fi Slowed"),
        SpeedPreset(1.0f, "1.0x", "Bình thường"),
        SpeedPreset(1.25f, "1.25x", "Nightcore Mode"),
        SpeedPreset(1.5f, "1.5x", "Super Fast"),
        SpeedPreset(1.75f, "1.75x", "Hyper Pop"),
        SpeedPreset(2.0f, "2.0x", "Max Speed"),
    )

    val sleepOptions: List<SleepOption> = listOf(
        SleepOption(0, "Tắt hẹn giờ", "Phát liên tục không tắt"),
        SleepOption(15, "15 phút", "Tự dừng nhạc sau 15 phút"),
        SleepOption(30, "30 phút", "Tự dừng nhạc sau 30 phút"),
        SleepOption(45, "45 phút", "Tự dừng nhạc sau 45 phút"),
        SleepOption(60, "60 phút", "Tự dừng nhạc sau 1 giờ"),
    )

    val socialLinks: List<SocialLink> = listOf(
        SocialLink("discord", "Discord", "minhkhoi_1516", "https://discord.com/users/minhkhoi_1516"),
        SocialLink("github", "GitHub", "minhkhoi1516", "https://github.com/minhkhoi1516"),
        SocialLink("tiktok", "TikTok", "@minhkhoi_141209", "https://www.tiktok.com/@minhkhoi_141209"),
    )

    fun tracksForPersona(key: String): List<MinkoiTrack> =
        tracks.filter { it.personaKey == key }

    fun personaByKey(key: String): MinkoiPersona =
        personas.firstOrNull { it.key == key } ?: personas.first()
}

fun formatTimeSec(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    val secStr = if (secs < 10) "0$secs" else "$secs"
    return "$mins:$secStr"
}
