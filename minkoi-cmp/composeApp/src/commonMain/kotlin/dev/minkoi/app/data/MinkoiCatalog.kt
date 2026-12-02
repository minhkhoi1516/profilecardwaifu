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
    val pcBannerPath: String,
    val phoneBannerPath: String,
    val accent: Color,
    val accentSecondary: Color,
    val quote: String,
)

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
 * Exact read-only mirror of MINKOI 5.5 `js/config.js` (8 Waifu personas, 34 tracks, 6 EQ presets,
 * 7 speed presets, social links). Leaves all legacy 5.5 files completely untouched.
 */
object MinkoiCatalog {
    val personas: List<MinkoiPersona> = listOf(
        MinkoiPersona(
            id = 0, key = "alya", name = "Alya Kujou", shortName = "Alya",
            role = "Solitary Princess", title = "Alya Sometimes Hides Her Feelings in Russian",
            avatarPath = "assets/avatar_alya.png",
            pcBannerPath = "assets/banners/alya/pc/01.webp",
            phoneBannerPath = "assets/banners/alya/phone/01.webp",
            accent = Color(0xFF38BDF8), accentSecondary = Color(0xFFF43F5E),
            quote = "“Было бы неплохо... (Nếu như vậy thì tốt biết mấy...)”",
        ),
        MinkoiPersona(
            id = 1, key = "mahiru", name = "Shiina Mahiru", shortName = "Mahiru",
            role = "Angel of Light", title = "The Angel Next Door",
            avatarPath = "assets/avatar_mahiru.png",
            pcBannerPath = "assets/banners/mahiru/pc/02.webp",
            phoneBannerPath = "assets/banners/mahiru/phone/01.webp",
            accent = Color(0xFFFBBF24), accentSecondary = Color(0xFFF59E0B),
            quote = "“Một tách trà ấm và vài giai điệu dịu êm cho ngày dài nhé, Amane-kun.”",
        ),
        MinkoiPersona(
            id = 2, key = "kaoruko", name = "Waguri Kaoruko", shortName = "Kaoruko",
            role = "Blooming Camellia", title = "The Fragrant Flower Blooms with Dignity",
            avatarPath = "assets/avatar_kaoruko.png",
            pcBannerPath = "assets/banners/kaoruko/pc/02.webp",
            phoneBannerPath = "assets/banners/kaoruko/phone/01.webp",
            accent = Color(0xFFFB7185), accentSecondary = Color(0xFFFDA4AF),
            quote = "“Bánh ngọt ở tiệm bánh của tớ thơm ngon lắm đấy! Cùng nghe một bản nhạc nhé.”",
        ),
        MinkoiPersona(
            id = 3, key = "sakuramiku", name = "Sakura Miku", shortName = "Sakura Miku",
            role = "Blossoming Childhood Friend", title = "Aishiteru Game wo Owarasetai",
            avatarPath = "assets/avatar_sakuramiku.png",
            pcBannerPath = "assets/banners/sakuramiku/pc/01.webp",
            phoneBannerPath = "assets/banners/sakuramiku/phone/01.webp",
            accent = Color(0xFFF472B6), accentSecondary = Color(0xFFFB7185),
            quote = "“Chỉ cần ở cạnh cậu, ngày thường cũng hóa thành mùa xuân rồi.”",
        ),
        MinkoiPersona(
            id = 4, key = "shinobu", name = "Shinobu Uzuki", shortName = "Shinobu",
            role = "Midnight Announcer", title = "Tune In to the Midnight Heart",
            avatarPath = "assets/avatar_shinobu.png",
            pcBannerPath = "assets/banners/shinobu/pc/01.webp",
            phoneBannerPath = "assets/banners/shinobu/phone/01.webp",
            accent = Color(0xFFA855F7), accentSecondary = Color(0xFF818CF8),
            quote = "“Moshi moshi~ Cậu có đang lắng nghe giai điệu đêm nay không?”",
        ),
        MinkoiPersona(
            id = 5, key = "hinako", name = "Konohana Hinako", shortName = "Hinako",
            role = "Midnight Storyteller", title = "Saijo no Osewa",
            avatarPath = "assets/avatar_hinako.png",
            pcBannerPath = "assets/banners/hinako/pc/01.webp",
            phoneBannerPath = "assets/banners/hinako/phone/01.webp",
            accent = Color(0xFFF9A8D4), accentSecondary = Color(0xFFFB7185),
            quote = "“Hãy để sự tĩnh lặng và tách trà thảo mộc này xoa dịu tâm hồn cậu.”",
        ),
        MinkoiPersona(
            id = 6, key = "umi", name = "Asanagi Umi", shortName = "Umi",
            role = "Tide of Dawn", title = "I Made Friends with the Second Prettiest Girl in My Class",
            avatarPath = "assets/avatar_umi.png",
            pcBannerPath = "assets/banners/umi/pc/01.webp",
            phoneBannerPath = "assets/banners/umi/phone/01.webp",
            accent = Color(0xFF22D3EE), accentSecondary = Color(0xFF0EA5E9),
            quote = "“Từng đợt sóng sớm mai như đang ngân nga giai điệu của riêng nó vậy.”",
        ),
        MinkoiPersona(
            id = 7, key = "nakanomiku", name = "Nakano Miku", shortName = "Nakano Miku",
            role = "No. 3 Sister · Headphones", title = "The Quintessential Quintuplets",
            avatarPath = "assets/avatar_nakanomiku.png",
            pcBannerPath = "assets/banners/nakanomiku/pc/01.webp",
            phoneBannerPath = "assets/banners/nakanomiku/phone/01.webp",
            accent = Color(0xFF3B82F6), accentSecondary = Color(0xFF60A5FA),
            quote = "“Đeo tai nghe, ngắm mây trôi và nghe lại giai điệu thân quen cũng bình yên lắm.”",
        ),
    )

    val tracks: List<MinkoiTrack> = listOf(
        // Alya (4)
        MinkoiTrack(1, "alya", "可愛くてごめん (Kawaikute Gomen)", "Alya Kujou", "music/alya_01_Kawaikute_Gomen.mp3", "3:35", 215.7f),
        MinkoiTrack(2, "alya", "小さな恋のうた (Chiisana Koi no Uta)", "Alya Kujou", "music/alya_02_Chiisana_Koi_no_Uta.mp3", "4:09", 249.5f),
        MinkoiTrack(3, "alya", "ワールドイズマイン (World is Mine)", "Alya Kujou", "music/alya_03_World_is_Mine.mp3", "4:12", 252.6f),
        MinkoiTrack(4, "alya", "CHE.R.RY", "Alya Kujou", "music/CHE.R.RY.mp3", "3:29", 209.8f),
        // Mahiru (10)
        MinkoiTrack(5, "mahiru", "Chiisana Koi no Uta", "Shiina Mahiru (CV. Iwami Manaka)", "music/angel_01_Chiisana_Koi_no_Uta.mp3", "5:00", 300.8f),
        MinkoiTrack(6, "mahiru", "Ureshii! Tanoshii! Daisuki!", "Shiina Mahiru (CV. Iwami Manaka)", "music/angel_02_Ai_Uta.mp3", "3:35", 215.1f),
        MinkoiTrack(32, "mahiru", "Gift (Vocal Cover)", "Shiina Mahiru (CV. Iwami Manaka)", "music/ギフト 椎名真昼(CV.石見舞菜香).mp3", "5:33", 333.8f),
        MinkoiTrack(33, "mahiru", "Valentine Kiss (Vocal Cover)", "Shiina Mahiru (CV. Iwami Manaka)", "music/バレンタイン・キッス 椎名真昼(CV.石見舞菜香).mp3", "3:35", 215.2f),
        MinkoiTrack(34, "mahiru", "Kimi ni Todoke (Vocal Cover)", "Shiina Mahiru (CV. Iwami Manaka)", "music/君に届け 椎名真昼(CV.石見舞菜香).mp3", "5:10", 310.9f),
        MinkoiTrack(7, "mahiru", "Chiisana Koi no Uta (Inst.)", "Shiina Mahiru", "music/angel_03_Chiisana_Koi_no_Uta_Inst.mp3", "4:24", 264.8f),
        MinkoiTrack(8, "mahiru", "Ureshii! Tanoshii! Daisuki! (Inst.)", "Shiina Mahiru", "music/angel_04_Ai_Uta_Inst.mp3", "3:33", 213.2f),
        MinkoiTrack(9, "mahiru", "Kimi ni Todoke (Inst.)", "Iwami Manaka", "music/angel_05_Kimi_ni_Todoke_Inst.mp3", "5:10", 311.0f),
        MinkoiTrack(10, "mahiru", "Valentine Kiss (Inst.)", "Iwami Manaka", "music/angel_06_Valentine_Kiss_Inst.mp3", "3:35", 215.3f),
        MinkoiTrack(11, "mahiru", "Gift (Inst.)", "Iwami Manaka", "music/angel_07_Gift_Inst.mp3", "5:28", 328.8f),
        // Kaoruko (4)
        MinkoiTrack(12, "kaoruko", "ハレの日に (Hare no Hi ni)", "汐れいら (Reira Ushio)", "music/kaoruko_01_Hare_no_Hi_ni.mp3", "4:37", 277.4f),
        MinkoiTrack(13, "kaoruko", "まなざしは光 (Manazashi wa Hikari)", "キタニタツヤ (Tatsuya Kitani)", "music/kaoruko_02_Manazashi_wa_Hikari.mp3", "3:27", 207.5f),
        MinkoiTrack(14, "kaoruko", "Hitohira (Kaoru Hana OST)", "Moeki Harada", "music/kaoruko_03_Hitohira.mp3", "4:42", 282.4f),
        MinkoiTrack(15, "kaoruko", "Rintaro to Kaoruko", "Moeki Harada", "music/kaoruko_04_Rintaro_to_Kaoruko.mp3", "1:38", 98.0f),
        // Sakura Miku (2)
        MinkoiTrack(16, "sakuramiku", "Kimi no Sei de Aishiteru", "CHiCO with HoneyWorks", "music/sakuramiku_01_Kimi_no_Sei_de_Aishiteru.mp3", "3:51", 231.2f),
        MinkoiTrack(17, "sakuramiku", "Little World", "PompadollS", "music/sakuramiku_02_Little_World.mp3", "3:08", 188.3f),
        // Shinobu (2)
        MinkoiTrack(18, "shinobu", "Tsuki ni Mukatte Ute", "Hoshimachi Suisei", "music/shinobu_01_Tsuki_ni_Mukatte_Ute.mp3", "3:15", 196.0f),
        MinkoiTrack(19, "shinobu", "Koe no Kiseki", "Soala", "music/shinobu_02_Koe_no_Kiseki.mp3", "3:19", 199.2f),
        // Hinako (2)
        MinkoiTrack(20, "hinako", "Saishuu Saikoukyuu no Osewa Shite", "angela", "music/hinako_01_Saikoukyuu_no_Osewa_Shite.mp3", "3:14", 194.2f),
        MinkoiTrack(21, "hinako", "Kanpeki ja Nai Watashi", "Ami Maeshima", "music/hinako_02_Kanpeki_ja_Nai_Watashi.mp3", "3:36", 216.8f),
        // Umi (2)
        MinkoiTrack(22, "umi", "Submarine Youth", "reGretGirl", "music/Submarine_Youth.mp3", "3:27", 207.2f),
        MinkoiTrack(23, "umi", "Zutto Ichibanni Shitene", "Koresawa", "music/Zutto_Ichibanni_Shitene.mp3", "3:33", 213.2f),
        // Nakano Miku (8)
        MinkoiTrack(24, "nakanomiku", "Gotoubun no Kimochi", "Nakanoke no Itsutsugo", "music/五等分の気持ち.mp3", "3:42", 222.3f),
        MinkoiTrack(25, "nakanomiku", "Gotoubun no Katachi", "Nakanoke no Itsutsugo", "music/五等分のカタチ.mp3", "4:03", 243.8f),
        MinkoiTrack(26, "nakanomiku", "Hatsukoi", "Nakanoke no Itsutsugo", "music/はつこい.mp3", "5:14", 314.6f),
        MinkoiTrack(27, "nakanomiku", "Gotoubun no Hanayome ~Arigatou no Hana~", "Nakanoke no Itsutsugo", "music/五等分の花嫁～ありがとうの花～.mp3", "3:31", 211.1f),
        MinkoiTrack(28, "nakanomiku", "Lovely Music", "Nakano Miku (CV. Itou Miku)", "music/Lovely music～三週間前までは白かった～_.mp3", "4:02", 242.7f),
        MinkoiTrack(29, "nakanomiku", "Memories", "Nakanoke no Itsutsugo", "music/Memories.mp3", "4:01", 241.0f),
        MinkoiTrack(30, "nakanomiku", "Takaramono", "Nakanoke no Itsutsugo", "music/たからもの.mp3", "3:27", 207.3f),
        MinkoiTrack(31, "nakanomiku", "Gotoubun no Mirai", "Nakanoke no Itsutsugo", "music/五等分の未来.mp3", "3:39", 219.7f),
    )

    val eqPresets: List<EqPreset> = listOf(
        EqPreset("hifi", "Studio Reference", "Cân bằng phẳng tiêu chuẩn"),
        EqPreset("bass", "Super Bass Boost", "Âm trầm dày & lực kick mạnh"),
        EqPreset("vocal", "Anime Idol Vocal", "Tôn giọng hát trong trẻo ngọt ngào"),
        EqPreset("acoustic", "Acoustic & Piano", "Dịu êm cho nhạc cụ hòa tấu"),
        EqPreset("nightcore", "Crystal Treble", "Âm bổng trong vắt, sắc nét"),
        EqPreset("lofi", "Lo-Fi Vintage Tape", "Ấm áp, hoài niệm dịu tai"),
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
