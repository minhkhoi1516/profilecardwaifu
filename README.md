<div align="center">

# MINKOI

**Personal Waifu Music Archive**

*Where Motion Meets Emotion.*

**V5.6 · WASM STUDIO**

[![MinKoi V5.6](https://img.shields.io/badge/MINKOI-V5.6_Wasm_Studio-78b9d2?style=flat-square)](https://github.com/minhkhoi1516/profilecardwaifu)
[![Deployed on Vercel](https://img.shields.io/badge/Deployed_on-Vercel-181818?style=flat-square&logo=vercel)](https://pro5-waifu-minkoi.vercel.app/)
[![Source License MIT](https://img.shields.io/badge/Source_License-MIT-c5b58c?style=flat-square)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-Wasm-7f52ff?style=flat-square&logo=kotlin)](minkoi-cmp/)
[![Responsive Web](https://img.shields.io/badge/Responsive-Web-b4c5a1?style=flat-square)](#trải-nghiệm)
[![GitHub](https://img.shields.io/badge/GitHub-Repository-777d8e?style=flat-square&logo=github)](https://github.com/minhkhoi1516/profilecardwaifu)

Một bộ sưu tập nhân vật waifu, nhạc anime, chuyển động tự nhiên và không gian nghe nhạc riêng.

**[Mở MINKOI ↗](https://pro5-waifu-minkoi.vercel.app/)** · [Khám phá source](#kiến-trúc) · [Security Policy](SECURITY.md)

</div>

---

## Trải nghiệm

| Không gian | Điều làm nên MinKoi |
| :--- | :--- |
| **Waifu Collection** | 12 persona, gồm Hoshino Ruby, Yanami Anna, Kano Chinatsu và Kubo Nagisa, với avatar, banner 4K và chuyển động riêng. |
| **Music Studio** | 117 bản nhạc; playlist, favorites, bộ lọc nhân vật, tìm kiếm không phân biệt dấu/hoa-thường, shuffle/repeat, chỉnh tốc độ, EQ và hẹn giờ tắt. |
| **日本語 × Romaji × Tiếng Việt** | Một câu, ba tầng nội dung; mặc định bật cả ba, sáu lựa chọn hiển thị lưu trên trình duyệt và dùng chung cho Drawer/Zen. |
| **Lyric Flow** | Phân cấp thị giác 4 tầng (`active` / `±1` / `±2` / xa) ở Floating, Karaoke và Toàn bài; chạm câu để tua, recenter, offset từng bản audio, Tap to Sync và Editor. Word/syllable sweep **chỉ** dùng khi nguồn có timestamp tương ứng. |
| **Living Soundstage & Zen** | Lời nhạc đổi màu theo nền; tùy chọn tự đổi banner sau 60–120 giây với hiệu ứng tan mềm và nút bật/tắt trong dock. |
| **Live Soundstage Visualizers** | Aurora Crown, Spectral Halo, Manga Soundwave và Kinetic Orbit đọc dữ liệu audio thật qua Web Audio Analyser. |
| **Natural Motion** | Chuyển động nền có vùng bảo vệ khuôn mặt; trình duyệt đặt Reduced Motion sẽ hiển thị banner tĩnh. |

Âm thanh tương tác và rung là tùy chọn, mặc định tắt; khả năng rung tùy thiết bị/trình duyệt. Dark/Light Mode và Reduced Motion được hỗ trợ.

### Lời nhạc: trung thực với nguồn

Hai nguồn do người dùng cung cấp — `lyric.txt` (Nhật + timestamp) và `lyric_vi.txt` (Việt + timestamp) — được tách thành 28 mục dữ liệu theo track. **Timestamp được giữ làm mốc nguồn** (`sourceStartMs` / `sourceEndMs`); hiệu chỉnh về sau nằm ở trường riêng (`correctedStartMs` / `correctedEndMs`) nên có thể so sánh và hoàn tác mà không ghi đè mốc gốc.

Bản Việt được ghép **chỉ khi timestamp trùng khớp tuyệt đối** với dòng Nhật; không nội suy, không chia đều theo số ký tự. Bộ lời đồng bộ hiện tại trong `resources/lyrics/` gồm 36 tệp (track 35–67 và 86, 87, 91; tổng 1.652 dòng, trong đó 16 dòng instrumental/interlude để trống): **không còn dòng Nhật nào thiếu Romaji hay bản Việt**, nhưng chất lượng dịch vẫn là `draft`, mốc thời gian ở trạng thái `source-unverified` và chưa được nghe/hiệu đính từng câu. Một số transcript nhận dạng sai/rời rạc (đặc biệt 33–34), nên phần chưa đủ căn cứ được đánh dấu trong Editor, không thay bằng lời bịa.

Hai bản **小さな恋のうた** được tách theo ID/persona/file. Ba vocal Mahiru có ID riêng **32–34**; các bản instrumental vẫn nguyên vẹn. Transcript `ひとひら` được giữ để đối chiếu nhưng **không tự gán vào audio đang phân loại instrumental**. Romaji do công cụ tạo và hiệu chỉnh thủ công một phần, vẫn mang trạng thái `needs-review`.

Dữ liệu Romaji/Việt cũ vẫn còn trong repository và có thể mở để đối chiếu; bản dịch đã có không bị thay bằng bản kém hơn. Custom import luôn ưu tiên trước nguồn mặc định; JSON giữ được ba tầng, tokens và thời gian kết thúc. LRC/ELRC/TTML, transcript interval, timestamp inline và plain text vẫn có thể nhập. Cài đặt, favorites, custom lyrics và offset được lưu cục bộ, không gửi lên tài khoản hay máy chủ.

Track 35–67 giữ lời Nhật và mốc thời gian theo nguồn cung cấp. Romaji và tiếng Việt là bản nháp; đoạn thiếu hoặc chưa khớp được ghi chú để đối chiếu. Các khoảng lặng instrumental (ví dụ track 64 và 66) giữ trường `vi` trống đúng với nguồn. Ba track Kubo (86, 87, 91) lấy mốc thời gian và lời Nhật từ LRCLIB, Romaji đối chiếu Genius Romanizations, bản Việt do archive biên tập (draft) và chưa nghe đối chiếu thủ công với file MP3; khoảng nghỉ giữa bài được đánh dấu `isInterlude`.

## Kiến trúc

Website dùng **Kotlin/Wasm và Compose Multiplatform**, được phục vụ dưới dạng tệp tĩnh.

```text
minkoi-cmp/composeApp/src/commonMain/      Giao diện, catalog, lời nhạc và hiệu ứng
minkoi-cmp/composeApp/src/wasmJsMain/      Tích hợp web, trang khởi động, banner 4K, lời mới
js/lyrics/data/                          Lời nhạc cũ và transcript tham khảo
assets/ · music/                         Ảnh và bản thu
```

Lời nhạc đọc thời gian từ trình phát `<audio>`, dùng chung đồng hồ với playback.

## Chạy local

Cần JDK 17. Từ thư mục `minkoi-cmp/`, chạy `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` (Windows: `.\gradlew.bat`). Trình duyệt cần hỗ trợ WebAssembly GC.

Để thử gói production, chạy `./gradlew :composeApp:stageProductionWeb` rồi phục vụ `composeApp/build/web/` qua HTTP. Kiểm thử tua nhạc cần máy chủ hỗ trợ byte-range (`206 Partial Content`). Trên Vercel, `vercel.json` chạy cùng tác vụ và phục vụ thư mục đó ở `/`.

## Credits & giấy phép

- [COUI](https://github.com/suqi8/coui): tham khảo nguyên lý tương tác, chuyển động và vật liệu.
- [Miuix](https://github.com/compose-miuix-ui/miuix) / [Blur guide](https://compose-miuix-ui.github.io/miuix/guide/blur): giao diện, chuyển động và vật liệu. Miuix dùng Apache-2.0.
- [Glasmio](https://github.com/NEORUAA/Glasmio): tham khảo tương tác/vật liệu.
- Hình ảnh nhân vật, still và banner Kubo Nagisa lấy từ trang chủ anime chính thức [kubosan-anime.jp](https://kubosan-anime.jp/), credit **©雪森寧々／集英社・久保さんは僕を許さない製作委員会**; avatar/boot-art chibi cắt từ frame TV anime tập 5 (1080p, chỉ crop và tách nền màu, không vẽ lại bằng AI), cùng credit; nhạc thuộc quyền các nghệ sĩ và nhà phát hành tương ứng (花澤香菜 / DIALOGUE+ / 夢見クジラ).
- [MIT](LICENSE) áp dụng cho mã nguồn phù hợp của MinKoi, **không cấp quyền MIT đối với MP3, sáng tác, lyrics, bản dịch, artwork hoặc nhân vật bên thứ ba**. Các quyền đó thuộc chủ sở hữu tương ứng; việc sở hữu file, làm fan project hay không kinh doanh không tự tạo quyền phân phối hoặc bảo đảm fair use.
- MinKoi là bộ sưu tập cá nhân độc lập, không phải nền tảng streaming thương mại và không đại diện cho các studio, nghệ sĩ hay thương hiệu được nhắc tới.

---

### MINKOI

**Where Motion Meets Emotion.**

**© 2026 MINKOI — Crafted with Motion, Light & Soul.**

*An independent Personal Waifu Music Archive.*
