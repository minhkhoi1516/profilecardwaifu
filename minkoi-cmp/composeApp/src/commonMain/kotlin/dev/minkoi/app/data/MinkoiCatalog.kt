package dev.minkoi.app.data

import androidx.compose.runtime.Immutable
import kotlin.math.floor

@Immutable
data class ChibiOpticalMetrics(
    val heightDp: Float,
    val bottomOffsetDp: Float,
)

data class MinkoiPersona(
    val id: Int,
    val key: String,
    val name: String,
    val role: String,
    val title: String,
    val avatarPath: String,
    val pcBanners: List<String>,
    val phoneBanners: List<String>,
    val accentHex: Long,
    val accentSecondaryHex: Long,
    val zenLyricAccentHex: Long,
    val zenLyricSecondaryHex: Long,
    val particleTheme: String,
    val quotes: List<String>,
)

data class MinkoiTrack(
    val id: Int,
    val personaKey: String,
    val name: String,
    val artist: String,
    val version: String,
    val filePath: String,
    val durationLabel: String,
    val durationMs: Long,
    val versionLabel: String? = null,
    val spotifyTrackId: String? = null,
    val album: String? = null,
    val playable: Boolean = true,
)

data class EqPreset(
    val id: String,
    val name: String,
    val iconGlyph: String,
    val desc: String,
    val gains: List<Float>,
)

data class SpeedPreset(
    val rate: Float,
    val label: String,
    val toast: String,
)

data class SleepOption(
    val id: String,
    val label: String,
    val minutes: Int?,
)

data class SocialLink(
    val key: String,
    val name: String,
    val handle: String,
    val url: String,
)

object MinkoiCatalog {
    val eqBandFreqsHz: IntArray = intArrayOf(60, 250, 1000, 4000, 12000)
    val eqBandLabels: List<String> = listOf("60Hz", "250Hz", "1kHz", "4kHz", "12kHz")

    private val legacyLyricsTrackIds: Set<Int> = setOf(
        1, 2, 3, 4, 5, 6,
        12, 13,
        16, 17, 18, 19, 20, 21, 22, 23,
        24, 25, 26, 27, 28, 29, 30, 31,
        32, 33, 34,
    )
    private val v56LyricsTrackIds = 35..67
    private val kuboLyricsTrackIds: Set<Int> = setOf(86, 87, 91)
    val lyricsSourceTrackIds: Set<Int> = legacyLyricsTrackIds + v56LyricsTrackIds + kuboLyricsTrackIds

    fun lyricsSourcePath(trackId: Int): String? = when (trackId) {
        in v56LyricsTrackIds, in kuboLyricsTrackIds -> "lyrics/track-$trackId.json"
        in legacyLyricsTrackIds -> "js/lyrics/data/track-$trackId.json"
        else -> null
    }

    /** New portraits ship with their cropped 4K variants directly in the active pool. */
    fun hasNativeBannerPool(url: String): Boolean =
        url.startsWith("assets/banners/hoshinoruby/") ||
            url.startsWith("assets/banners/yanamianna/") ||
            url.startsWith("assets/banners/chinatsu/") ||
            url.startsWith("assets/banners/kubo/")

    private fun numberedBanners(key: String, role: String, count: Int): List<String> =
        List(count) { idx ->
            val num = (idx + 1).toString().padStart(2, '0')
            "assets/banners/$key/$role/$num.webp"
        }

    val personas: List<MinkoiPersona> = listOf(
        MinkoiPersona(
            id = 0,
            key = "alya",
            name = "Alya Kujou",
            role = "Solitary Princess",
            title = "Alya Sometimes Hides Her Feelings in Russian",
            avatarPath = "assets/avatar_alya.png",
            pcBanners = numberedBanners("alya", "pc", 15),
            phoneBanners = numberedBanners("alya", "phone", 18),
            accentHex = 0xFF38BDF8L,
            accentSecondaryHex = 0xFFF43F5EL,
            zenLyricAccentHex = 0xFF5BC8F5L,
            zenLyricSecondaryHex = 0xFFFF819BL,
            particleTheme = "snow",
            quotes = listOf(
                "Было бы неплохо... (Nếu như vậy thì tốt biết mấy...)",
                "Ku-ku-ku, đồ ngốc Masachika!",
                "Tớ chỉ nói tiếng Nga khi không muốn ai hiểu thôi nha!",
            ),
        ),
        MinkoiPersona(
            id = 1,
            key = "mahiru",
            name = "Shiina Mahiru",
            role = "Angel of Light",
            title = "The Angel Next Door",
            avatarPath = "assets/avatar_mahiru.png",
            pcBanners = numberedBanners("mahiru", "pc", 12),
            phoneBanners = numberedBanners("mahiru", "phone", 11),
            accentHex = 0xFFFBBF24L,
            accentSecondaryHex = 0xFFF59E0BL,
            zenLyricAccentHex = 0xFFFABB45L,
            zenLyricSecondaryHex = 0xFFFFE2A3L,
            particleTheme = "stardust",
            quotes = listOf(
                "Cậu lại lười biếng rồi à, Amane-kun?",
                "Một tách trà ấm cho ngày dài nhé?",
                "Thiên sứ sao? Tớ chỉ là một cô gái bình thường thôi mà.",
            ),
        ),
        MinkoiPersona(
            id = 2,
            key = "kaoruko",
            name = "Waguri Kaoruko",
            role = "Blooming Camellia",
            title = "The Fragrant Flower Blooms with Dignity",
            avatarPath = "assets/avatar_kaoruko.png",
            pcBanners = numberedBanners("kaoruko", "pc", 10),
            phoneBanners = numberedBanners("kaoruko", "phone", 10),
            accentHex = 0xFFFB7185L,
            accentSecondaryHex = 0xFFFDA4AFL,
            zenLyricAccentHex = 0xFFA985D9L,
            zenLyricSecondaryHex = 0xFFE6C6AAL,
            particleTheme = "sakura",
            quotes = listOf(
                "Bánh ngọt ở tiệm bánh của tớ thơm ngon lắm đấy!",
                "Nụ cười của cậu làm một ngày của tớ sáng bừng lên!",
                "Rintaro-kun, hôm nay cùng nhau cố gắng nhé!",
            ),
        ),
        MinkoiPersona(
            id = 3,
            key = "sakuramiku",
            name = "Sakura Miku",
            role = "Blossoming Childhood Friend",
            title = "Aishiteru Game wo Owarasetai",
            avatarPath = "assets/avatar_sakuramiku.png",
            pcBanners = numberedBanners("sakuramiku", "pc", 9),
            phoneBanners = numberedBanners("sakuramiku", "phone", 8),
            accentHex = 0xFFF472B6L,
            accentSecondaryHex = 0xFFFB7185L,
            zenLyricAccentHex = 0xFFEE73AEL,
            zenLyricSecondaryHex = 0xFF89DAAEL,
            particleTheme = "sakura",
            quotes = listOf(
                "Trò chơi tình yêu này, tớ nhất định sẽ là người kết thúc nó!",
                "Yukiya này... cậu có biết mình đã thua từ lúc nào không?",
                "Chỉ cần ở cạnh cậu, ngày thường cũng hóa thành mùa xuân rồi.",
            ),
        ),
        MinkoiPersona(
            id = 4,
            key = "shinobu",
            name = "Shinobu Uzuki",
            role = "Midnight Announcer",
            title = "Tune In to the Midnight Heart",
            avatarPath = "assets/avatar_shinobu.png",
            pcBanners = numberedBanners("shinobu", "pc", 5),
            phoneBanners = numberedBanners("shinobu", "phone", 5),
            accentHex = 0xFFA855F7L,
            accentSecondaryHex = 0xFF818CF8L,
            zenLyricAccentHex = 0xFF955DEAL,
            zenLyricSecondaryHex = 0xFF7899FFL,
            particleTheme = "twilight",
            quotes = listOf(
                "Trăng đêm nay đẹp lắm đúng không?",
                "Độc dược hay liều thuốc chữa lành, ranh giới thật mong manh.",
                "Moshi mosh~ Cậu có đang lắng nghe giai điệu này không?",
            ),
        ),
        MinkoiPersona(
            id = 5,
            key = "hinako",
            name = "Konohana Hinako",
            role = "Midnight Storyteller",
            title = "Saijo no Osewa",
            avatarPath = "assets/avatar_hinako.png",
            pcBanners = numberedBanners("hinako", "pc", 9),
            phoneBanners = numberedBanners("hinako", "phone", 10),
            accentHex = 0xFFF9A8D4L,
            accentSecondaryHex = 0xFFFB7185L,
            zenLyricAccentHex = 0xFFE59672L,
            zenLyricSecondaryHex = 0xFFAD527BL,
            particleTheme = "twilight",
            quotes = listOf(
                "Cuốn sách này ẩn chứa một câu chuyện rất đặc biệt...",
                "Hãy để sự tĩnh lặng này xoa dịu tâm hồn cậu.",
                "Tách trà thảo mộc này thơm dịu lắm, cậu thử một ngụm nhé?",
            ),
        ),
        MinkoiPersona(
            id = 6,
            key = "umi",
            name = "Asanagi Umi",
            role = "Tide of Dawn",
            title = "I Made Friends with the Second Prettiest Girl in My Class",
            avatarPath = "assets/avatar_umi.png",
            pcBanners = numberedBanners("umi", "pc", 12),
            phoneBanners = numberedBanners("umi", "phone", 11),
            accentHex = 0xFF22D3EEL,
            accentSecondaryHex = 0xFF0EA5E9L,
            zenLyricAccentHex = 0xFF25CBCDL,
            zenLyricSecondaryHex = 0xFF7CE0CEL,
            particleTheme = "ocean",
            quotes = listOf(
                "Biển sớm mai luôn mang lại cảm giác bình yên nhất...",
                "Đi dạo bờ cát ngắm hoàng hôn với tớ một chút không?",
                "Từng đợt sóng vỗ như đang ngân nga giai điệu của riêng nó vậy.",
            ),
        ),
        MinkoiPersona(
            id = 7,
            key = "nakanomiku",
            name = "Nakano Miku",
            role = "No. 3 Sister · Headphones",
            title = "The Quintessential Quintuplets",
            avatarPath = "assets/avatar_nakanomiku.png",
            pcBanners = numberedBanners("nakanomiku", "pc", 10),
            phoneBanners = numberedBanners("nakanomiku", "phone", 15),
            accentHex = 0xFF3B82F6L,
            accentSecondaryHex = 0xFF60A5FAL,
            zenLyricAccentHex = 0xFF5779D9L,
            zenLyricSecondaryHex = 0xFFADB9F4L,
            particleTheme = "sakura",
            quotes = listOf(
                "Đợi tớ một chút... nếu là cậu thì lúc nào tớ cũng sẵn sàng lắng nghe.",
                "Đeo tai nghe, ngắm mây trôi và nghe lại giai điệu thân quen cũng bình yên lắm.",
                "Không cần vội vàng đâu, từng bước một thôi miễn là mình vẫn đi cùng nhau.",
            ),
        ),
        MinkoiPersona(
            id = 8,
            key = "hoshinoruby",
            name = "Hoshino Ruby",
            role = "Idol of B-Komachi",
            title = "Oshi no Ko",
            avatarPath = "assets/avatar_hoshinoruby.png",
            pcBanners = numberedBanners("hoshinoruby", "pc", 6),
            phoneBanners = numberedBanners("hoshinoruby", "phone", 11),
            accentHex = 0xFFF970ABL,
            accentSecondaryHex = 0xFFFFC373L,
            zenLyricAccentHex = 0xFFF6509BL,
            zenLyricSecondaryHex = 0xFFFFAF68L,
            particleTheme = "ruby-stage",
            quotes = listOf("À, mình cũng được nhảy rồi!"),
        ),
        MinkoiPersona(
            id = 9,
            key = "yanamianna",
            name = "Yanami Anna",
            role = "The Blue-Haired Childhood Friend",
            title = "Makeine: Too Many Losing Heroines!",
            avatarPath = "assets/avatar_yanamianna.png",
            pcBanners = numberedBanners("yanamianna", "pc", 8),
            phoneBanners = numberedBanners("yanamianna", "phone", 16),
            accentHex = 0xFF56B6F9L,
            accentSecondaryHex = 0xFFF5C86AL,
            zenLyricAccentHex = 0xFF659EEBL,
            zenLyricSecondaryHex = 0xFFF1CF66L,
            particleTheme = "anna-breeze",
            quotes = listOf("Cá ngừ mayo là tinh hoa trí tuệ loài người đấy."),
        ),
        MinkoiPersona(
            id = 10,
            key = "chinatsu",
            name = "Kano Chinatsu",
            role = "Blue Spring Ace",
            title = "Blue Box",
            avatarPath = "assets/avatar_chinatsu.png",
            pcBanners = numberedBanners("chinatsu", "pc", 61),
            phoneBanners = numberedBanners("chinatsu", "phone", 59),
            accentHex = 0xFF4C9BE8L,
            accentSecondaryHex = 0xFFF7A072L,
            zenLyricAccentHex = 0xFF58A6E8L,
            zenLyricSecondaryHex = 0xFFF2A36BL,
            particleTheme = "snow",
            quotes = listOf(
                "Không sao đâu, có tớ ở bên cạnh rồi.",
                "Bóng rổ và cậu... cả hai đều khiến tớ muốn cố gắng hơn mỗi ngày.",
                "Mùa xuân xanh ấy, điều may mắn nhất của tớ là được gặp cậu.",
            ),
        ),
        MinkoiPersona(
            id = 11,
            key = "kubo",
            name = "Kubo Nagisa",
            role = "The Girl Who Sees You",
            title = "Kubo Won't Let Me Be Invisible",
            avatarPath = "assets/avatar_kubo.png",
            pcBanners = numberedBanners("kubo", "pc", 27),
            phoneBanners = numberedBanners("kubo", "phone", 11),
            accentHex = 0xFF9D7BEAL,
            accentSecondaryHex = 0xFFF7A6C2L,
            zenLyricAccentHex = 0xFFE0A0F5L,
            zenLyricSecondaryHex = 0xFFFF9FBFL,
            particleTheme = "sakura",
            quotes = listOf(
                "Cậu không hề vô hình đâu — tớ lúc nào cũng nhìn thấy cậu cả.",
                "Ngồi cạnh cậu thôi mà ngày thường cũng thấy vui lạ.",
                "Shiraishi-kun này, đừng có lúc nào cũng trốn sau tớ nhé!",
            ),
        ),
    )

    val tracks: List<MinkoiTrack> = listOf(
        // --- ALYA KUJOU (4) ---
        MinkoiTrack(1, "alya", "可愛くてごめん (Kawaikute Gomen)", "Alya Kujou", "cover", "music/alya_01_Kawaikute_Gomen.mp3", "3:35", 215700L, spotifyTrackId = "65ryGOIrCmHQeA2PicsaG1"),
        MinkoiTrack(2, "alya", "小さな恋のうた (Chiisana Koi no Uta)", "Alya Kujou", "cover", "music/alya_02_Chiisana_Koi_no_Uta.mp3", "4:09", 249500L, spotifyTrackId = "6avvVNDCKYVIIxrZ7TaFKd"),
        MinkoiTrack(3, "alya", "ワールドイズマイン (World is Mine)", "Alya Kujou", "cover", "music/alya_03_World_is_Mine.mp3", "4:12", 252600L, spotifyTrackId = "3iCXXsLMo4ssBOC2Sw5KUO"),
        MinkoiTrack(4, "alya", "CHE.R.RY", "Alya Kujou", "cover", "music/CHE.R.RY.mp3", "3:29", 209800L, spotifyTrackId = "1zNDgdjkZojamiEZQOhI96"),

        // --- SHIINA MAHIRU (7 original entries + 3 appended vocals = 10) ---
        MinkoiTrack(5, "mahiru", "小さな恋のうた (Chiisana Koi no Uta)", "椎名真昼 (CV.石見舞菜香)", "cover", "music/angel_01_Chiisana_Koi_no_Uta.mp3", "5:00", 300800L, spotifyTrackId = "66apUbHsEuKh7IqkKK7OKa"),
        MinkoiTrack(6, "mahiru", "うれしい! たのしい! 大好き!", "椎名真昼 (CV.石見舞菜香)", "cover", "music/angel_02_Ai_Uta.mp3", "3:35", 215100L, spotifyTrackId = "6endW8r32Uli0oS4ze3BZM"),
        MinkoiTrack(7, "mahiru", "小さな恋のうた (Inst.)", "椎名真昼 (CV.石見舞菜香)", "instrumental", "music/angel_03_Chiisana_Koi_no_Uta_Inst.mp3", "4:24", 264800L, spotifyTrackId = "3sySfIp6t41oxCmTnPsAvB"),
        MinkoiTrack(8, "mahiru", "うれしい! たのしい! 大好き! (Inst.)", "椎名真昼 (CV.石見舞菜香)", "instrumental", "music/angel_04_Ai_Uta_Inst.mp3", "3:33", 213200L, spotifyTrackId = "4ybYQiICGwCe2hbMlnQMCP"),
        MinkoiTrack(9, "mahiru", "Kimi ni Todoke (Inst.)", "Iwami Manaka", "instrumental", "music/angel_05_Kimi_ni_Todoke_Inst.mp3", "5:10", 311000L),
        MinkoiTrack(10, "mahiru", "Valentine Kiss (Inst.)", "Iwami Manaka", "instrumental", "music/angel_06_Valentine_Kiss_Inst.mp3", "3:35", 215300L),
        MinkoiTrack(11, "mahiru", "Gift (Inst.)", "Iwami Manaka", "instrumental", "music/angel_07_Gift_Inst.mp3", "5:28", 328800L),

        // --- WAGURI KAORUKO (4) ---
        MinkoiTrack(12, "kaoruko", "ハレの日に (Hare no Hi ni)", "汐れいら (Reira Ushio)", "original", "music/kaoruko_01_Hare_no_Hi_ni.mp3", "4:37", 277400L, spotifyTrackId = "41bU6Anbt3NPBdGLzpEcal", album = "ハレの日に - Harenohini"),
        MinkoiTrack(13, "kaoruko", "まなざしは光 (Manazashi wa Hikari)", "キタニタツヤ (Tatsuya Kitani)", "original", "music/kaoruko_02_Manazashi_wa_Hikari.mp3", "3:27", 207500L, spotifyTrackId = "0HI4lUmOWpFzxPB5NMlAXW", album = "まなざしは光"),
        MinkoiTrack(14, "kaoruko", "ひとひら (Hitohira)", "原田萌喜 (Kaoru Hana OST)", "instrumental", "music/kaoruko_03_Hitohira.mp3", "4:42", 282400L, spotifyTrackId = "4JIUxHpkvZWNzhQX84fd8q", album = "薫る花は凛と咲く Music Collection"),
        MinkoiTrack(15, "kaoruko", "凛太郎と薫子 (Rintaro to Kaoruko)", "原田萌喜 (Kaoru Hana OST)", "instrumental", "music/kaoruko_04_Rintaro_to_Kaoruko.mp3", "1:38", 98000L, spotifyTrackId = "0OZlguQeZGqf56prXBmKEM", album = "薫る花は凛と咲く Music Collection"),

        // --- SAKURA MIKU (2) ---
        MinkoiTrack(16, "sakuramiku", "君のせいで愛してる (Kimi no Sei de Aishiteru)", "CHiCO with HoneyWorks", "original", "music/sakuramiku_01_Kimi_no_Sei_de_Aishiteru.mp3", "3:51", 231200L, spotifyTrackId = "1SsnLip8KKG2aYsXlGH29n"),
        MinkoiTrack(17, "sakuramiku", "リトルワールド (Little World)", "PompadollS", "original", "music/sakuramiku_02_Little_World.mp3", "3:08", 188300L, spotifyTrackId = "1cflsQcGcOcL7gkZaPyiYm", album = "リトルワールド"),

        // --- SHINOBU UZUKI (2) ---
        MinkoiTrack(18, "shinobu", "月に向かって撃て (Tsuki ni Mukatte Ute)", "星街すいせい (Hoshimachi Suisei)", "original", "music/shinobu_01_Tsuki_ni_Mukatte_Ute.mp3", "3:15", 196000L, spotifyTrackId = "2aQpmTVc26tkNVChUYzZcS", album = "月に向かって撃て"),
        MinkoiTrack(19, "shinobu", "声の軌跡 (Koe no Kiseki)", "Soala", "original", "music/shinobu_02_Koe_no_Kiseki.mp3", "3:19", 199200L, spotifyTrackId = "0N5YLuTIySy1APi9rmSGfj", album = "声の軌跡"),

        // --- KONOHANA HINAKO (2) ---
        MinkoiTrack(20, "hinako", "最最最高級のお世話して (Saishuu Saikoukyuu no Osewa Shite)", "angela", "original", "music/hinako_01_Saikoukyuu_no_Osewa_Shite.mp3", "3:14", 194200L, spotifyTrackId = "1YorQpcRAhINKp06fy1Kcc"),
        MinkoiTrack(21, "hinako", "完璧じゃないわたし (Kanpeki ja Nai Watashi)", "前島亜美 (Ami Maeshima)", "original", "music/hinako_02_Kanpeki_ja_Nai_Watashi.mp3", "3:36", 216800L, spotifyTrackId = "2guDoM8CAJKx1cQwNFSPW5"),

        // --- ASANAGI UMI (2) ---
        MinkoiTrack(22, "umi", "Submarine Youth (サブマリンユース)", "reGretGirl", "original", "music/Submarine_Youth.mp3", "3:27", 207200L, spotifyTrackId = "3EAaR5AFd8T1HmAP3dPIXG", album = "サブマリンユース"),
        MinkoiTrack(23, "umi", "ずっと1番にしてね (Zutto Ichibanni Shitene)", "コレサワ (Koresawa)", "original", "music/Zutto_Ichibanni_Shitene.mp3", "3:33", 213200L, spotifyTrackId = "3ri04N6NuypwN9Ol75erjh", album = "Zutto Ichibanni Shitene"),

        // --- NAKANO MIKU / GOTOUBUN NO HANAYOME (8) ---
        MinkoiTrack(24, "nakanomiku", "五等分の気持ち (Gotoubun no Kimochi)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "original", "music/五等分の気持ち.mp3", "3:42", 222300L, spotifyTrackId = "1eAA4GuypDccaOjlbt6HbR"),
        MinkoiTrack(25, "nakanomiku", "五等分のカタチ (Gotoubun no Katachi)", "中野家の五つ子", "original", "music/五等分のカタチ.mp3", "4:03", 243800L, spotifyTrackId = "65PuzBFJgF95D4PqYOqghD", album = "Gotobun no Katachi / Hatsukoi"),
        MinkoiTrack(26, "nakanomiku", "はつこい (Hatsukoi)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "original", "music/はつこい.mp3", "5:14", 314600L, spotifyTrackId = "7FYUMfQhtdm5AJRfU699sB"),
        MinkoiTrack(27, "nakanomiku", "五等分の花嫁～ありがとうの花～", "中野家の五つ子 (Nakanoke no Itsutsugo)", "original", "music/五等分の花嫁～ありがとうの花～.mp3", "3:31", 211100L, spotifyTrackId = "4K6HYm0ZSWCZLGDun4d3eO"),
        MinkoiTrack(28, "nakanomiku", "Lovely Music ～三週間前までは白かった～", "中野三玖 (CV: 伊藤美来)", "original", "music/Lovely music～三週間前までは白かった～_.mp3", "4:02", 242700L, spotifyTrackId = "4qfOkZAA93DYXVtoX3HvQq", album = "\"Gotoubun no Hanayome\" Character Song Mini Album"),
        MinkoiTrack(29, "nakanomiku", "Memories", "中野家の五つ子", "original", "music/Memories.mp3", "4:01", 241000L, spotifyTrackId = "06rAZ8mIHj3zZw1AHnY5PA", album = "Quintuplets' smiles EP"),
        MinkoiTrack(30, "nakanomiku", "たからもの (Takaramono)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "original", "music/たからもの.mp3", "3:27", 207300L, spotifyTrackId = "2bBLhWh9r1weUROfi5ccfZ"),
        MinkoiTrack(31, "nakanomiku", "五等分の未来 (Gotoubun no Mirai)", "中野家の五つ子 (Nakanoke no Itsutsugo)", "original", "music/五等分の未来.mp3", "3:39", 219700L, spotifyTrackId = "12h3LPkwdUHCyx68fHVG1t"),

        // --- APPENDED MAHIRU VOCAL COVERS (3) ---
        MinkoiTrack(32, "mahiru", "ギフト (Gift)", "椎名真昼(CV.石見舞菜香)", "cover", "music/ギフト 椎名真昼(CV.石見舞菜香).mp3", "5:33", 333793L, versionLabel = "Vocal Cover"),
        MinkoiTrack(33, "mahiru", "バレンタイン・キッス (Valentine Kiss)", "椎名真昼(CV.石見舞菜香)", "cover", "music/バレンタイン・キッス 椎名真昼(CV.石見舞菜香).mp3", "3:35", 215184L, versionLabel = "Vocal Cover"),
        MinkoiTrack(34, "mahiru", "君に届け (Kimi ni Todoke)", "椎名真昼(CV.石見舞菜香)", "cover", "music/君に届け 椎名真昼(CV.石見舞菜香).mp3", "5:10", 310883L, versionLabel = "Vocal Cover"),

        // --- HOSHINO RUBY / OSHI NO KO (16) ---
        MinkoiTrack(35, "hoshinoruby", "アイドル (Idol)", "YOASOBI", "original", "music/アイドル.mp3", "3:33", 213290L),
        MinkoiTrack(36, "hoshinoruby", "メフィスト (Mephisto)", "QUEEN BEE", "original", "music/メフィスト.mp3", "3:47", 227370L),
        MinkoiTrack(37, "hoshinoruby", "ファタール (Fatal)", "GEMN · 中島健人, Tatsuya Kitani", "original", "music/ファタール - GEMN.mp3", "3:39", 219246L),
        MinkoiTrack(38, "hoshinoruby", "Burning", "Hitsujibungaku", "original", "music/Burning.mp3", "3:51", 231288L),
        MinkoiTrack(39, "hoshinoruby", "TEST ME", "CHANMINA", "original", "music/TEST ME.mp3", "2:51", 171520L),
        MinkoiTrack(40, "hoshinoruby", "セレナーデ (Serenade)", "natori", "original", "music/セレナーデ.mp3", "3:39", 219768L),
        MinkoiTrack(41, "hoshinoruby", "STAR☆T☆RAIN", "B小町 · Ruby, Kana, MEM-cho", "original", "music/STAR☆T☆RAIN - NEW ARRANGE VER..mp3", "3:52", 232307L, versionLabel = "New Arrange"),
        MinkoiTrack(
            42, "hoshinoruby", "サインはB (Sign is B)", "B小町 · ルビー (CV: 伊駒ゆりえ)", "original",
            "music/SIGN IS B - RUBY SOLO VER..mp3", "3:41", 221712L,
            versionLabel = "Ruby Solo",
        ),
        MinkoiTrack(43, "hoshinoruby", "HEART's♡KISS", "ルビー (CV: 伊駒ゆりえ)", "original", "music/HEART's♡KISS - RUBY SOLO VER..mp3", "3:35", 215824L, versionLabel = "Ruby Solo"),
        MinkoiTrack(44, "hoshinoruby", "POP IN 2", "ルビー (CV: 伊駒ゆりえ)", "original", "music/POP IN 2 - ルビー Solo Ver.-.mp3", "4:27", 267076L, versionLabel = "Ruby Solo"),
        MinkoiTrack(45, "hoshinoruby", "Say What?", "B小町 · Ruby, Kana, MEM-cho", "original", "music/Say What_.mp3", "3:31", 211618L),
        MinkoiTrack(46, "hoshinoruby", "深海52Hz (Shinkai 52Hz)", "B小町 · Ruby, Kana, MEM-cho", "original", "music/深海52Hz.mp3", "2:54", 174602L),
        MinkoiTrack(47, "hoshinoruby", "REVENGE OF B", "B小町 · Ruby, Kana, MEM-cho", "original", "music/REVENGE OF B.mp3", "3:01", 181525L),
        MinkoiTrack(48, "hoshinoruby", "FULL MOON…!", "有馬かな (CV: 潘めぐみ)", "original", "music/FULL MOON…!.mp3", "3:45", 225881L),
        MinkoiTrack(49, "hoshinoruby", "ピーマン体操 (Green Pepper Calisthenics)", "有馬かな (CV: 潘めぐみ)", "original", "music/GREEN PEPPER CALISTHENICS.mp3", "3:41", 221231L),
        MinkoiTrack(50, "hoshinoruby", "PIEYON BOOT DANCE", "ぴえヨン (CV: 村田太志)", "original", "music/PIEYON BOOT DANCE.mp3", "1:47", 107807L),

        // --- YANAMI ANNA / MAKEINE (9) ---
        MinkoiTrack(51, "yanamianna", "LOVE 2000", "八奈見杏菜 (CV: 遠野ひかる)", "cover", "music/LOVE 2000.mp3", "4:23", 263602L),
        MinkoiTrack(52, "yanamianna", "つよがるガール (Tsuyogaru Girl)", "ぼっちぼろまる, もっさ", "original", "music/つよがるガール.mp3", "3:09", 189518L),
        MinkoiTrack(53, "yanamianna", "リルラ リルハ (Lilura Lilha)", "八奈見杏菜 (CV: 遠野ひかる)", "cover", "music/リルラ リルハ.mp3", "3:54", 234580L),
        MinkoiTrack(54, "yanamianna", "CRAZY FOR YOU", "焼塩檸檬 (CV: 若山詩音)", "cover", "music/CRAZY FOR YOU.mp3", "4:03", 243487L),
        MinkoiTrack(55, "yanamianna", "feel my soul", "小鞠知花 (CV: 寺澤百花)", "cover", "music/feel my soul.mp3", "3:52", 232725L),
        MinkoiTrack(56, "yanamianna", "最上級にかわいいの！", "八奈見杏菜・焼塩檸檬・小鞠知花", "cover", "music/最上級にかわいいの！.mp3", "3:14", 194090L),
        MinkoiTrack(57, "yanamianna", "BREEEEZE GIRL", "焼塩檸檬 (CV: 若山詩音)", "cover", "music/BREEEEZE GIRL.mp3", "3:54", 234371L),
        MinkoiTrack(58, "yanamianna", "明日も (Ashita mo)", "小鞠知花 (CV: 寺澤百花)", "cover", "music/明日も.mp3", "6:08", 368744L),
        MinkoiTrack(59, "yanamianna", "プレパレード (Pre-Parade)", "温水和彦・温水佳樹 (CV: 梅田修一朗・田中美海)", "cover", "music/プレパレード.mp3", "3:26", 206602L),

        // --- KANO CHINATSU / BLUE BOX (26: 8 vocal + 18 OST) ---
        MinkoiTrack(60, "chinatsu", "Same Blue", "Official髭男dism", "original", "music/chinatsu_01_Same_Blue.mp3", "3:58", 238002L, spotifyTrackId = "3tRgmNTaFYgtbt7XCy6Les", album = "Same Blue"),
        MinkoiTrack(61, "chinatsu", "ティーンエイジブルー (Teenage Blue)", "Eve", "original", "music/chinatsu_02_Teenage_Blue.mp3", "3:45", 225724L, spotifyTrackId = "1VX0XkhIHTO2CuZo1FbYp6", album = "Under Blue"),
        MinkoiTrack(62, "chinatsu", "然らば (Saraba)", "マカロニえんぴつ", "original", "music/chinatsu_03_Saraba.mp3", "3:57", 237976L, spotifyTrackId = "7MLRXVVgkCGHJFa81dRnW7", album = "然らば"),
        MinkoiTrack(63, "chinatsu", "コントラスト (Contrast)", "TOMOO", "original", "music/chinatsu_04_Contrast.mp3", "4:23", 263288L, spotifyTrackId = "6YDX87CQy67xv0J6aMOCKu", album = "コントラスト"),
        MinkoiTrack(64, "chinatsu", "あなたの花の色 (Anata no Hana no Iro)", "aiko", "original", "music/chinatsu_05_Anata_no_Hana_no_Iro.mp3", "4:00", 240901L, spotifyTrackId = "4or5caHru8j2EHRLmjSZay", album = "あなたの花の色"),
        MinkoiTrack(65, "chinatsu", "blue in", "エルスウェア紀行", "original", "music/chinatsu_06_blue_in.mp3", "3:51", 231758L, spotifyTrackId = "28IOFXg9DXdO634HLMdJ8T", album = "blue in"),
        MinkoiTrack(66, "chinatsu", "とりあえず今は (Toriaezu Ima wa)", "Galileo Galilei", "original", "music/chinatsu_07_Toriaezu_Ima_wa.mp3", "4:31", 271491L, spotifyTrackId = "3Xt6fCTkqUVAqg8EpC0aUv", album = "とりあえず今は"),
        MinkoiTrack(67, "chinatsu", "恋色 (Koi-iro)", "大間々昂", "original", "music/chinatsu_08_Koi_iro.mp3", "4:09", 249469L, spotifyTrackId = "3DjdhR46bpX6Y7ty2pzaG0", album = "恋色"),
        MinkoiTrack(68, "chinatsu", "アオのハコ (Ao no Hako)", "大間々昂", "instrumental", "music/chinatsu_09_Ao_no_Hako.mp3", "2:52", 172983L, spotifyTrackId = "72kiqjfioZZOROQYCOLjkX", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(69, "chinatsu", "千夏 (Chinatsu)", "大間々昂", "instrumental", "music/chinatsu_10_Chinatsu.mp3", "2:02", 122044L, spotifyTrackId = "22K7jIKlLslWHaCeaEiTwD", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(70, "chinatsu", "毎朝一番に会いたい人 (Maiasa Ichiban ni Aitai Hito)", "大間々昂", "instrumental", "music/chinatsu_11_Maiasa_Ichiban_ni_Aitai_Hito.mp3", "2:13", 133068L, spotifyTrackId = "3m0pGUTpYIJNTe4d4vDCoL", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(71, "chinatsu", "はじまりのアオ (Hajimari no Ao)", "大間々昂", "instrumental", "music/chinatsu_12_Hajimari_no_Ao.mp3", "4:00", 240797L, spotifyTrackId = "5qy9whP9U0B3bJkZmYvFz5", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(72, "chinatsu", "恋色 - inst ver", "大間々昂", "instrumental", "music/chinatsu_13_Koi_iro_inst_ver.mp3", "1:53", 113554L, spotifyTrackId = "7LcuntOuUHjeXwglZ5WdGh", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(73, "chinatsu", "水族館 (Suizokukan)", "大間々昂", "instrumental", "music/chinatsu_14_Suizokukan.mp3", "2:07", 127713L, spotifyTrackId = "5fEQW8rF1eIiT9kvdSeZNs", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(74, "chinatsu", "同居生活 (Doukyo Seikatsu)", "大間々昂", "instrumental", "music/chinatsu_15_Doukyo_Seikatsu.mp3", "1:59", 119876L, spotifyTrackId = "7LMWh8Uiuq54tQFPg3ewzf", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(75, "chinatsu", "ふたりの関係 (Futari no Kankei)", "大間々昂", "instrumental", "music/chinatsu_16_Futari_no_Kankei.mp3", "1:53", 113972L, spotifyTrackId = "2kpxIs0C2XUtTwt0P2I49s", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(76, "chinatsu", "ふたりの時間 (Futari no Jikan)", "大間々昂", "instrumental", "music/chinatsu_17_Futari_no_Jikan.mp3", "2:36", 156865L, spotifyTrackId = "09rrVBWaPPBwwKv6t3Mbch", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(77, "chinatsu", "恋のはじまり (Koi no Hajimari)", "大間々昂", "instrumental", "music/chinatsu_18_Koi_no_Hajimari.mp3", "2:11", 131709L, spotifyTrackId = "4TsH3gCkwDjOexWS5iKKMZ", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(78, "chinatsu", "愛おしい時間 (Itoshii Jikan)", "大間々昂", "instrumental", "music/chinatsu_19_Itoshii_Jikan.mp3", "1:54", 114913L, spotifyTrackId = "7JUFuREasdDWMw19aKoCok", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(79, "chinatsu", "近づく距離 (Chikazuku Kyori)", "大間々昂", "instrumental", "music/chinatsu_20_Chikazuku_Kyori.mp3", "2:01", 121783L, spotifyTrackId = "5A68MKk8p5Ru5FniTMJLQd", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(80, "chinatsu", "放課後 (Houkago)", "大間々昂", "instrumental", "music/chinatsu_21_Houkago.mp3", "2:20", 140173L, spotifyTrackId = "40zLoiTOOGEXMzdln9kLhR", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(81, "chinatsu", "アオハル (Aoharu)", "大間々昂", "instrumental", "music/chinatsu_22_Aoharu.mp3", "1:59", 119902L, spotifyTrackId = "56RFATKhftqgehXruXuhc0", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(82, "chinatsu", "朝の風景 (Asa no Fuukei)", "大間々昂", "instrumental", "music/chinatsu_23_Asa_no_Fuukei.mp3", "2:18", 138580L, spotifyTrackId = "1QIEytyUDsKRS9drCmHJJM", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(83, "chinatsu", "儚い想い (Hakanai Omoi)", "大間々昂", "instrumental", "music/chinatsu_24_Hakanai_Omoi.mp3", "1:49", 109845L, spotifyTrackId = "4WDbJs7OPfE3hBcv61Zy6z", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(84, "chinatsu", "もうひとつの恋 (Mou Hitotsu no Koi)", "大間々昂", "instrumental", "music/chinatsu_25_Mou_Hitotsu_no_Koi.mp3", "1:55", 115069L, spotifyTrackId = "1mYBMFh7tGjqt1AssTOPw4", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        MinkoiTrack(85, "chinatsu", "恋仲 (Koinaka)", "大間々昂", "instrumental", "music/chinatsu_26_Koinaka.mp3", "2:07", 127869L, spotifyTrackId = "0yjk27LG0hK6Ngr0RQ1Eth", album = "TVアニメ『アオのハコ』オリジナルサウンドトラック"),
        // --- KUBO NAGISA / KUBO-SAN WA MOB WO YURUSANAI (32: 10 singles + 22 OST) ---
        MinkoiTrack(86, "kubo", "ドラマチックじゃなくても (Dramatic janakute mo)", "花澤香菜", "original", "music/kubo_01_Dramatic_janakute_mo.mp3", "4:25", 265691L, spotifyTrackId = "4L46Azppn82vpaDDrl9nOE", album = "ドラマチックじゃなくても - EP"),
        MinkoiTrack(87, "kubo", "ドラマチックじゃなくても - TV Size Ver.", "花澤香菜", "original", "music/kubo_02_Dramatic_janakute_mo_TV.mp3", "1:31", 91585L, spotifyTrackId = "5J8rqSiW24LjbkQy1HwgYB", album = "ドラマチックじゃなくても - EP"),
        MinkoiTrack(88, "kubo", "ドラマチックじゃなくても (Instrumental)", "花澤香菜", "instrumental", "music/kubo_03_Dramatic_janakute_mo_Inst.mp3", "4:21", 261042L, spotifyTrackId = "1t4UAYcE8Vw269ipdSnLeW", album = "ドラマチックじゃなくても - EP"),
        MinkoiTrack(89, "kubo", "Groovy Mystery Train", "花澤香菜", "original", "music/kubo_04_Groovy_Mystery_Train.mp3", "3:54", 234501L, spotifyTrackId = "4xBDPWbUVmJljgAlYzNqcj", album = "ドラマチックじゃなくても - EP"),
        MinkoiTrack(90, "kubo", "Groovy Mystery Train (Instrumental)", "花澤香菜", "instrumental", "music/kubo_05_Groovy_Mystery_Train_Inst.mp3", "3:55", 235494L, spotifyTrackId = "50ci4shmNI7FyRd5IL6eq1", album = "ドラマチックじゃなくても - EP"),
        MinkoiTrack(91, "kubo", "かすかでたしか (Kasuka de Tashika)", "DIALOGUE+", "original", "music/kubo_06_Kasuka_de_Tashika.mp3", "4:26", 266266L, spotifyTrackId = "2MK7k3Yc3YFe7rDQ8WIfNB", album = "かすかでたしか - EP"),
        MinkoiTrack(92, "kubo", "かすかでたしか - TV Size Ver.", "DIALOGUE+", "original", "music/kubo_07_Kasuka_de_Tashika_TV.mp3", "1:46", 106318L, spotifyTrackId = "5CMRF2rAHkkxQzstuphBiH", album = "かすかでたしか - EP"),
        MinkoiTrack(93, "kubo", "かすかでたしか (Instrumental)", "DIALOGUE+", "instrumental", "music/kubo_08_Kasuka_de_Tashika_Inst.mp3", "4:26", 266945L, spotifyTrackId = "0mLx9KvL5aFcTIYS03tXUl", album = "かすかでたしか - EP"),
        MinkoiTrack(94, "kubo", "まるっとジブン時代 (Marutto Jibun Jidai)", "DIALOGUE+", "original", "music/kubo_09_Marutto_Jibun_Jidai.mp3", "3:50", 230113L, spotifyTrackId = "5Fdnh4RiCvE0k01Ut8YjzU", album = "かすかでたしか - EP"),
        MinkoiTrack(95, "kubo", "まるっとジブン時代 (Instrumental)", "DIALOGUE+", "instrumental", "music/kubo_10_Marutto_Jibun_Jidai_Inst.mp3", "3:48", 228937L, spotifyTrackId = "6idzcs9rHkij3AHUKbSw4z", album = "かすかでたしか - EP"),
        MinkoiTrack(96, "kubo", "白石くん (Shirashi-kun)", "夢見クジラ", "instrumental", "music/kubo_11_Shirashi_kun.mp3", "1:27", 87954L, spotifyTrackId = "63WDmlv5YNGNHlZKore04N", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(97, "kubo", "久保さん (Kubo-san)", "夢見クジラ", "instrumental", "music/kubo_12_Kubo_san.mp3", "1:38", 98769L, spotifyTrackId = "3FpVxhCnzoc7prDpxvLHSJ", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(98, "kubo", "登校 (Toukou)", "夢見クジラ", "instrumental", "music/kubo_13_Toukou.mp3", "1:14", 74736L, spotifyTrackId = "00ztpmMsveRtDoYo68HB5R", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(99, "kubo", "お昼 (Ohiru)", "夢見クジラ", "instrumental", "music/kubo_14_Ohiru.mp3", "1:17", 77819L, spotifyTrackId = "3v8ewTXT7d8OiVX1vKimmy", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(100, "kubo", "いつもの教室 (Itsumo no Kyoushitsu)", "夢見クジラ", "instrumental", "music/kubo_15_Itsumo_no_Kyoushitsu.mp3", "1:19", 79099L, spotifyTrackId = "65jlIZP3EoCeUmlfom8L1H", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(101, "kubo", "また明日 (Mata Ashita)", "夢見クジラ", "instrumental", "music/kubo_16_Mata_Ashita.mp3", "1:05", 65202L, spotifyTrackId = "0KiyJFz5udcF1euLAkM3ld", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(102, "kubo", "ほのぼのした日常 (Honobono na Nichijou)", "夢見クジラ", "instrumental", "music/kubo_17_Honobono_shita_Nichijou.mp3", "1:07", 67944L, spotifyTrackId = "5LKeNGaHPAkWREF0JestFf", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(103, "kubo", "放課後 (Houkago)", "夢見クジラ", "instrumental", "music/kubo_18_Houkago.mp3", "1:04", 64705L, spotifyTrackId = "3EyL2NObfv2ngWhjvSat2J", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(104, "kubo", "そっと悪戯 (Sotto Itazura)", "夢見クジラ", "instrumental", "music/kubo_19_Sotto_Itazura.mp3", "1:01", 61701L, spotifyTrackId = "5LlCfb6aWjeRQvfahRkU7E", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(105, "kubo", "可愛い悪戯 (Kawaii Itazura)", "夢見クジラ", "instrumental", "music/kubo_20_Kawaii_Itazura.mp3", "0:48", 48980L, spotifyTrackId = "2wK8p53F95e6sN0skt9N31", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(106, "kubo", "とぼけたひととき (Toboketa Hitotoki)", "夢見クジラ", "instrumental", "music/kubo_21_Toboketa_Hitotoki.mp3", "1:04", 64836L, spotifyTrackId = "19f3yfjyVQDZTbzzAalKBc", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(107, "kubo", "あわあわ… (Awa Awa...)", "夢見クジラ", "instrumental", "music/kubo_22_Awa_Awa.mp3", "0:54", 54883L, spotifyTrackId = "6Q6RfhQxEop03jhZL8xAy8", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(108, "kubo", "笑顔 (Egao)", "夢見クジラ", "instrumental", "music/kubo_23_Egao.mp3", "1:09", 69616L, spotifyTrackId = "7yCuwCzEr87krFi7eyvTDU", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(109, "kubo", "ちょっと良い話? (Chotto Ii Hanashi?)", "夢見クジラ", "instrumental", "music/kubo_24_Chotto_Ii_Hanashi.mp3", "1:14", 74109L, spotifyTrackId = "4f5hX58IfaD9YfotkrCcQl", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(110, "kubo", "すれ違い (Surechigai)", "夢見クジラ", "instrumental", "music/kubo_25_Surechigai.mp3", "1:07", 67788L, spotifyTrackId = "03Wcyw8kRcuDRjn2zPfE9s", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(111, "kubo", "赤面 (Sekimen)", "夢見クジラ", "instrumental", "music/kubo_26_Sekimen.mp3", "1:11", 71680L, spotifyTrackId = "7C6HMQs8BB0FVoiIQOihj3", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(112, "kubo", "久保さんの気持ち (Kubo-san no Kimochi)", "夢見クジラ", "instrumental", "music/kubo_27_Kubo_san_no_Kimochi.mp3", "2:23", 143177L, spotifyTrackId = "27PBYka6XcdqYqwzwioDHe", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(113, "kubo", "ドキドキ (Dokidoki)", "夢見クジラ", "instrumental", "music/kubo_28_Dokidoki.mp3", "1:07", 67291L, spotifyTrackId = "2YsaSUqjJmATXVsKJmjOzW", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(114, "kubo", "お出かけ (Odekake)", "夢見クジラ", "instrumental", "music/kubo_29_Odekake.mp3", "1:08", 68702L, spotifyTrackId = "1IUt4aDBvPoXyALtsJEd8t", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(115, "kubo", "想い出 (Omoide)", "夢見クジラ", "instrumental", "music/kubo_30_Omoide.mp3", "1:37", 97985L, spotifyTrackId = "2Qqrz7coFkfeg07Fx3kE6S", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(116, "kubo", "二人の時間 (Futari no Jikan)", "夢見クジラ", "instrumental", "music/kubo_31_Futari_no_Jikan.mp3", "1:37", 97097L, spotifyTrackId = "6je2nSWZHcKZ1s8SmFyHiS", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
        MinkoiTrack(117, "kubo", "久保さんと白石くん (Kubo-san to Shirashi-kun)", "夢見クジラ", "instrumental", "music/kubo_32_Kubo_san_to_Shirashi_kun.mp3", "5:46", 346958L, spotifyTrackId = "5qlvr6F7NdS22xD4uigDIO", album = "TVアニメ『久保さんは僕を許さない』オリジナル・サウンドトラック"),
    )

    val displayPlaylist: List<MinkoiTrack> = orderPlaylistForDisplay(tracks.filter(MinkoiTrack::playable))

    val speedPresets: List<SpeedPreset> = listOf(
        SpeedPreset(0.5f, "0.5x", "Tốc độ: 0.5x (Super Slowed)"),
        SpeedPreset(0.75f, "0.75x", "Tốc độ: 0.75x (Lo-Fi Slowed)"),
        SpeedPreset(1.0f, "1.0x", "Tốc độ: 1.0x (Bình thường)"),
        SpeedPreset(1.25f, "1.25x", "Tốc độ: 1.25x (Nightcore Mode)"),
        SpeedPreset(1.5f, "1.5x", "Tốc độ: 1.5x (Super Fast)"),
        SpeedPreset(1.75f, "1.75x", "Tốc độ: 1.75x (Hyper Pop)"),
        SpeedPreset(2.0f, "2.0x", "Tốc độ: 2.0x (Max Speed)"),
    )

    val eqPresets: List<EqPreset> = listOf(
        EqPreset("hifi", "Studio Reference", "fa-headphones", "Cân bằng phẳng tiêu chuẩn (Flat Bypass)", listOf(0f, 0f, 0f, 0f, 0f)),
        EqPreset("bass", "Super Bass Boost", "fa-bolt", "Tăng cường âm trầm & lực đập kick (+7dB)", listOf(7f, 4f, 0f, 1f, 2f)),
        EqPreset("vocal", "Anime Idol Vocal", "fa-microphone", "Tôn giọng hát trong trẻo ngọt ngào (+5dB Mid)", listOf(1f, -1f, 5f, 4f, 2f)),
        EqPreset("acoustic", "Acoustic & Piano", "fa-guitar", "Dịu êm, mộc mạc cho nhạc cụ hòa tấu", listOf(2f, 3f, 0f, 3f, 4f)),
        EqPreset("nightcore", "Crystal Treble", "fa-sparkles", "Âm bổng trong vắt, sắc nét & sôi động", listOf(-3f, 0f, 2f, 6f, 7f)),
        EqPreset("lofi", "Lo-Fi Vintage Tape", "fa-record-vinyl", "Ấm áp, cắt bớt tần số chói phong cách hoài niệm", listOf(-2f, 4f, 2f, -4f, -8f)),
    )

    val sleepOptions: List<SleepOption> = listOf(
        SleepOption("off", "Tắt hẹn giờ", null),
        SleepOption("15", "15 phút", 15),
        SleepOption("30", "30 phút", 30),
        SleepOption("45", "45 phút", 45),
        SleepOption("60", "60 phút", 60),
        SleepOption("track", "Hết bài hiện tại", null),
    )

    val socialLinks: List<SocialLink> = listOf(
        SocialLink("discord", "Discord", "minhkhoi_1516", "https://discord.com/users/minhkhoi_1516"),
        SocialLink("github", "GitHub", "minhkhoi1516", "https://github.com/minhkhoi1516"),
        SocialLink("tiktok", "TikTok", "@minhkhoi_141209", "https://www.tiktok.com/@minhkhoi_141209"),
    )

    private fun orderPlaylistForDisplay(source: List<MinkoiTrack>): List<MinkoiTrack> {
        val mahiru = source.filter { it.personaKey == "mahiru" }
        val orderedMahiru = mahiru.filter { it.version != "instrumental" } +
            mahiru.filter { it.version == "instrumental" }

        val ordered = ArrayList<MinkoiTrack>(source.size)
        var insertedMahiru = false
        for (track in source) {
            if (track.personaKey != "mahiru") {
                ordered.add(track)
            } else if (!insertedMahiru) {
                ordered.addAll(orderedMahiru)
                insertedMahiru = true
            }
        }
        return ordered
    }

    fun findPersonaByKey(key: String): MinkoiPersona? =
        personas.firstOrNull { it.key == key }

    fun personaByKey(key: String): MinkoiPersona =
        findPersonaByKey(key) ?: personas.first()

    fun filteredTracks(filterKey: String, favoriteIds: Set<Int>): List<MinkoiTrack> =
        when (filterKey) {
            "all" -> displayPlaylist
            "favorites" -> displayPlaylist.filter { it.id in favoriteIds }
            else -> displayPlaylist.filter { it.personaKey == filterKey }
        }

    fun spotifyUrlFor(track: MinkoiTrack): String? {
        val id = track.spotifyTrackId?.trim()
        return if (id.isNullOrEmpty()) null else "https://open.spotify.com/track/$id"
    }

    /**
     * Matches legacy `js/music.js:722-732` `navigationList()` semantics:
     * - Empty filtered list falls back to full `displayPlaylist`.
     * - Persona filter that does not contain `currentTrack` falls back to `displayPlaylist`
     *   so Next/Prev continues cleanly without jumping back to index 0.
     */
    fun navigationListForFilter(
        activeFilter: String,
        currentTrack: MinkoiTrack,
        favoriteIds: Set<Int>,
    ): List<MinkoiTrack> {
        val filtered = filteredTracks(activeFilter, favoriteIds)
        if (filtered.isEmpty()) return displayPlaylist
        if (activeFilter != "all" && activeFilter != "favorites" && filtered.none { it.id == currentTrack.id }) {
            return displayPlaylist
        }
        return filtered
    }

    fun chibiOpticalMetrics(personaKey: String): ChibiOpticalMetrics =
        when (personaKey) {
            "sakuramiku" -> ChibiOpticalMetrics(heightDp = 182f, bottomOffsetDp = -8f)
            "nakanomiku" -> ChibiOpticalMetrics(heightDp = 167f, bottomOffsetDp = -6f)
            "hinako", "kaoruko" -> ChibiOpticalMetrics(heightDp = 150f, bottomOffsetDp = 0f)
            else -> ChibiOpticalMetrics(heightDp = 148f, bottomOffsetDp = 2f)
        }

    fun resolveActiveFilterAfterFavoriteRemoval(currentFilter: String, remainingFavCount: Int): String =
        if (currentFilter == "favorites" && remainingFavCount <= 0) "all" else currentFilter

    fun formatTimeSec(sec: Double): String {
        if (!sec.isFinite() || sec < 0.0) return "0:00"
        val totalSeconds = floor(sec).toLong()
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return "$mins:${secs.toString().padStart(2, '0')}"
    }
}
