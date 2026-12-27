# 05 - Bỏ phần Firebase không dùng

Status: ready-for-human
Blocked by: 01

## Tiêu chí hoàn thành

- [x] Không còn code, thư viện, luật Firestore hay cấu hình Firebase không dùng.
- [x] Đăng nhập Google trên Nguồn vẫn hoạt động (không phụ thuộc Firebase).
- [x] File sao lưu cũ vẫn nhập được.

## Comments

2026-12-27: đã bỏ thư viện Firebase, Credential Manager, googleid, google-services và các file cấu hình, luật Firestore.
Trên Redmi: Theo dõi, Lịch sử còn nguyên sau khi cập nhật; trang đăng nhập Google của Nguồn vẫn mở. Chưa đăng nhập thật.
File sao lưu theo định dạng 9.0 được kiểm tra bằng bài tự động. Dự án Firebase trên mạng (nếu có) không bị đụng tới.

2026-12-28: đã bật R8 cho bản phát hành. Redmi, mở nguội, số giữa: bản thử nghiệm 6,3 giây; phát hành chưa R8 1,4 giây; phát hành có R8 1,1 giây. APK 27,4 / 19,8 / 4,6 MB. Theo dõi, Lịch sử còn nguyên.
Bản R8 chạy tốt: Trang chủ, Khám phá, tìm kiếm, Tủ phim, Cài đặt, trang phim. Lịch chiếu và phát phim chưa xác nhận được: Nguồn trả HTTP 429 sau hơn 30 lần mở app liên tiếp, bản không R8 cũng bị y hệt.

2026-12-28: chủ app xác nhận Lịch chiếu và phát phim chạy được trên bản R8 (sau khi khởi động lại máy). Phiên bản tăng lên 10 (10.0) để phát hành.
