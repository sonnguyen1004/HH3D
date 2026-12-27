# Tách Khung Video Sạch & Sửa Chiều Nút Trước / Tiếp

Bản nâng cấp này khắc phục hai lỗi trực tiếp trên màn hình xem phim: (1) loại bỏ hoàn toàn thanh tiêu đề, menu, thông báo và giao diện thừa của trang web `hoathinh3d.si` để chỉ hiển thị khung phát video sạch; và (2) sửa đúng chiều điều hướng **Trước / Tiếp** theo thứ tự tập thực tế trong khi vẫn giữ danh sách tập mặc định theo chiều **Mới → Cũ**.

### User Review & Critical Decisions

> [!IMPORTANT]
> Hai quyết định trải nghiệm đã được bạn xác nhận sẽ được áp dụng xuyên suốt khi triển khai:
> - **Confirmed Decision 1 (Trình phát khung video sạch)**: Giữ trình phát ở dạng **khung video sạch được tách trực tiếp từ trang web** (tách riêng khung player/iframe video và ẩn toàn bộ phần web xung quanh), không tự động nhảy sang ExoPlayer khi trang web tải luồng.
> - **Confirmed Decision 2 (Thứ tự danh sách tập & nút điều hướng)**: Danh sách tập mặc định sắp xếp **Mới → Cũ** để dễ chọn ngay các tập vừa cập nhật, còn nút **Trước**, **Tiếp** và tự động chuyển tập tiếp theo luôn đi đúng theo thứ tự tập tăng dần thực tế (ví dụ đang ở Tập 105: nhấn **Trước** về Tập 104, nhấn **Tiếp** sang Tập 106).

---

### 1. Overview & Core Concept

- **What It Does**:
  - **Cô lập khung video sạch (DOM & Embed Isolation)**: Khi phân tích trang xem phim, bộ giải mã ưu tiên lấy thẳng đường dẫn khung nhúng (`iframe`) của trình phát video nếu có sẵn hoặc từ lời gọi player động. Trong trường hợp trang xem phim cần chạy JavaScript để dựng trình phát, lớp chặn quảng cáo và cô lập giao diện sẽ lập tức ẩn toàn bộ phần đầu trang (logo, thanh tìm kiếm, nút menu, dòng thông báo chuyển miền, hiệu ứng tuyết rơi, danh sách tập, bình luận và chân trang), đồng thời phóng vừa khít duy nhất khung chứa video (`player wrapper` / `iframe` / `video`) lấp đầy khung phát 16:9, Rạp phim hoặc Toàn màn hình.
  - **Chuẩn hóa chiều tập phim**: Phân tách rõ ràng hai góc nhìn dữ liệu: thứ tự thời gian tăng dần (`Cũ → Mới`, dùng cho nút **Trước**, **Tiếp** và **Tự chuyển tập**) và thứ tự hiển thị lưới tập mặc định (`Mới → Cũ`, có nút đảo chiều chính xác nhãn).
- **Target Audience / Persona**: Người xem phim hoạt hình 3D dài tập trên điện thoại và màn hình lớn, thường mở tập mới nhất vừa ra và bấm chuyển tập liên tục trong trình phát.
- **Key Value**: Khung xem phim gọn gàng, không lẫn thanh web gây rối mắt hoặc bấm nhầm liên kết quảng cáo; thao tác chuyển tập **Trước / Tiếp** chính xác tuyệt đối.

---

### 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Mở tập phim từ trang chi tiết hoặc Lịch sử xem**:
     - Khung phát hiển thị trạng thái tải ngắn trên nền đen OLED tuyệt đối (`#000000`) cho tới khi khung video được tách và khóa khít viền xong, tránh hiện tượng chớp thoáng thanh tiêu đề hay thông báo của website.
     - Toàn bộ khung 16:9 chỉ hiển thị đúng trình phát video và thanh công cụ tối giản của ứng dụng (Quay lại, nhãn Đã chặn QC, Ẩn danh, Rạp phim, Toàn màn hình).
  2. **Điều hướng tập bằng nút Trước / Tiếp**:
     - Khi đang xem *Tập 105*: bấm **Trước** chuyển ngay về *Tập 104*; bấm **Tiếp** (hoặc hết tập khi bật tự động) chuyển lên *Tập 106*.
     - Nếu đang ở *Tập 1*, nút **Trước** tự động vô hiệu hóa; nếu đang ở tập mới nhất, nút **Tiếp** tự động vô hiệu hóa.
  3. **Chọn tập trong lưới Danh sách tập**:
     - Mặc định lưới tập mở ra theo chiều **Mới → Cũ** (tập vừa phát hành nằm đầu tiên) khớp với nhãn nút đảo chiều `"Mới → Cũ"`. Bấm vào nút đảo chiều sẽ lật lưới sang `"Cũ → Mới"` mà không làm đảo lộn hành vi của nút **Trước / Tiếp**.
- **Visual Identity & Theme**:
  - Giữ nguyên ngôn ngữ Dark Cinema (`BgObsidian`, `BgVideoBlack` thuần đen cho khung player, điểm nhấn `AmberPrimary` và huy hiệu trạng thái `EmeraldContainer` / `EmeraldSub`).
  - Huy hiệu chế độ phát hiển thị rõ ràng trạng thái khung video sạch chặn quảng cáo; mọi nút điều khiển đảm bảo vùng chạm tối thiểu `48.dp` và giữ độ tương phản cao trên nền tối.
- **Interactive Feedback & Motion**:
  - Che màn hình tải mượt mà trong lúc tiêm CSS/JS cô lập player trên trang nguồn để không lộ thành phần trang web thô.
  - Phản hồi trạng thái tức thì khi chuyển tập, bật/tắt Rạp phim, Chế độ ẩn danh hoặc Tải lại khung video.

---

### 3. Key Product Decisions & Trade-Offs

- **Decision 1: Cô lập khung video sạch thay vì tự ép đổi sang ExoPlayer**
  - *Chosen Approach*: Ưu tiên tách link `iframe` sạch phía parser; nếu phải nạp trang xem phim để chạy script dựng player, tiêm CSS chặn hiển thị chrome trang web ngay từ lúc bắt đầu nạp và dùng `MutationObserver` cố định duy nhất khối trình phát lấp đầy khung `100vw × 100vh`. Không tự động đá sang ExoPlayer khi WebView phát hiện luồng.
  - *Why*: Phù hợp với lựa chọn của bạn, giữ nguyên khả năng tương thích tốt với các máy chủ mã hóa player trên web nhưng cho giao diện sạch như một player độc lập, không bị thừa thanh menu/tìm kiếm của web.
  - *Alternatives Considered*: Tự động bóc `.m3u8` và đổi trình phát sang ExoPlayer giữa chừng (dễ gây giật tải lại hoặc lỗi nguồn bảo vệ chữ ký/Referer ở một số server).
- **Decision 2: Tách riêng thứ tự điều hướng tập (Cũ → Mới) khỏi thứ tự hiển thị lưới (Mới → Cũ)**
  - *Chosen Approach*: Chuẩn hóa hướng danh sách tập dựa trên số tập thực tế (`episodeNumber`) từ dữ liệu nguồn (vì trang web trả về theo chiều giảm dần `106 → 1`). Lưới tập mặc định dùng bản `Mới → Cũ`, còn logic tìm `prevEp` / `nextEp` / tự chuyển tập luôn tra trên danh sách tăng dần `Cũ → Mới`.
  - *Why*: Khắc phục triệt để lỗi bấm **Trước** ra tập sau / bấm **Tiếp** ra tập trước, đồng thời đảm bảo dù trang nguồn hay mirror trả về chiều nào thì nút **Trước / Tiếp** và nhãn sắp xếp `"Mới → Cũ"` / `"Cũ → Mới"` đều luôn đúng.
  - *Alternatives Considered*: Đảo ngược toàn bộ danh sách trả về ngay từ parser (sẽ làm trang chi tiết phim bị đẩy tập mới nhất xuống cuối hoặc ảnh hưởng việc nhận diện tập mới nhất).

---

### 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:

```text
┌────────────────────────────────────────────────────────────────────────┐
│                       VideoPlayerScreen (Compose)                      │
│                                                                        │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │ Khung Player (16:9 / Rạp phim / Toàn màn hình - nền #000000)      │  │
│  │  • Khung nhúng sạch (AdBlockingWebViewPlayer + PlayerIsolation)  │  │
│  │  • Hoặc ExoPlayer khi link trực tiếp tĩnh được phân giải sẵn     │  │
│  │  • Lớp phủ tải che trang cho tới khi cô lập xong khung video     │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                        │
│  ┌────────────────────────┐      ┌──────────────────────────────────┐  │
│  │ Điều khiển Trước/Tiếp   │      │ Lưới Danh sách tập (Mặc định     │  │
│  │ & Tự chuyển tập        │      │ Mới → Cũ, có nút đảo chiều)      │  │
│  │                        │      │                                  │  │
│  │ Tra trên chuỗi tăng    │      │ Hiển thị newestFirst hoặc        │  │
│  │ dần (104 ← 105 → 106)  │      │ chronological theo sortDescending│  │
│  └───────────▲────────────┘      └────────────────▲─────────────────┘  │
└──────────────┼────────────────────────────────────┼────────────────────┘
               │                                    │
┌──────────────┴────────────────────────────────────┴────────────────────┐
│                Bộ Chuẩn Hóa Tập & Bộ Tách Luồng / Cô Lập DOM           │
│                                                                        │
│  • EpisodeOrderHelper: Phát hiện chiều gốc theo số tập hợp lệ;         │
│    cung cấp đồng thời `chronological` (tăng dần) & `newestFirst`       │
│  • WatchPage Parser + Halim AJAX Resolver: Ưu tiên trích `iframe` sạch │
│  • AdBlockFilter (CSS/JS Player Isolation): Ẩn header/menu/notice/     │
│    sidebar/footer/tuyết, ghim khít player wrapper & Theo dõi DOM động  │
└────────────────────────────────────────────────────────────────────────┘
```

- **Data Model & State**:
  - Bổ sung logic chuẩn hóa thứ tự tập theo `episodeNumber` (so sánh tập đầu/tập cuối có số tập hợp lệ để nhận diện danh sách giảm dần hay tăng dần, giữ nguyên thứ tự tương đối của các tập đặc biệt như `OVA`/`End`).
  - Trong `VideoPlayerScreen`, trạng thái `sortDescending` mặc định là `true` (`Mới → Cũ`), tách biệt hoàn toàn với danh sách `chronologicalEpisodes` dùng để xác định `prevEp` (`idx - 1`) và `nextEp` (`idx + 1`).
  - Khi nguồn phát ở chế độ khung video web, giữ trạng thái ổn định không tự chuyển sang ExoPlayer; thêm cờ trạng thái cô lập hoàn tất để màn hình tải mượt mà che qua giai đoạn trình duyệt dựng DOM ban đầu.
- **Interactive Component & State Mapping**:
  - **Nạp trang xem phim**: Phân giải HTML (và thông tin player/iframe động nếu có) → nạp vào khung WebView chặn quảng cáo → tiêm CSS ẩn chrome web ngay khi `onPageStarted` và `onPageCommitVisible` → chạy script tìm và ghim khối player (`#halim-player-wrapper`, `#player-wrapper`, `.halim-player-box`, `<video>`, `<iframe>`) qua `MutationObserver` + kiểm tra định kỳ → mở hiển thị khung video sạch.
  - **Bấm Trước / Tiếp**: Đọc vị trí tập hiện tại trong `chronologicalEpisodes` → gọi `onSelectEpisode(prevEp)` hoặc `onSelectEpisode(nextEp)` đúng chiều.
  - **Bấm nút Đảo thứ tự tập**: Chuyển đổi `sortDescending` giữa `"Mới → Cũ"` và `"Cũ → Mới"` chỉ ảnh hưởng tới lưới hiển thị tập.
