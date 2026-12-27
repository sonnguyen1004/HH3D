# 03 - Trang chủ, Khám phá, Tủ phim, Lịch chiếu

Status: ready-for-human
Blocked by: 02

## Tiêu chí hoàn thành

- [x] Trang chủ: "Tiếp tục xem" phát ngay Tập đang dở.
- [x] Khám phá: cuộn để tải thêm.
- [x] Tủ phim: đánh dấu Tập mới, tìm kiếm, sắp xếp.
- [x] Lịch chiếu: lọc Phim trong Theo dõi.
- [x] Trang phim hiện điểm và số lượt đánh giá.

## Comments

2026-12-27: thử trên cùng máy: xem tiếp phát ngay, cuộn tới hết danh sách Phim lẻ (34), tìm không dấu, "3 tập mới" khi xem đến Tập 170/173, giữ vị trí cuộn khi quay lại, điểm và lượt đánh giá.
Sửa kèm: ngày trong Lịch chiếu tải hụt bị báo là trống; mục Phim lẻ luôn trống; xử lý trang web chuyển khỏi luồng giao diện.
Dấu Tập mới dựa vào danh sách app đã tải (Trang chủ, Lịch chiếu), nên Phim không có ở đó chưa được đánh dấu; việc kiểm tra riêng thuộc ticket 04.
Chưa thử trên máy: sắp xếp với nhiều Phim, xem tiếp khi Tập đã xem hết, lọc Lịch chiếu có Phim trùng.
Bản debug khởi động khoảng 6,5 giây trên máy này; chưa đo bản release.
