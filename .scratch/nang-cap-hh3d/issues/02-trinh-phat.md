# 02 - Bộ điều khiển trên khung web

Status: ready-for-human

## Tiêu chí hoàn thành

- [x] Điều khiển của app hoạt động trên khung web: phát/dừng, thanh tua, chạm đúp ±10 giây, tốc độ, khóa màn hình, vuốt sáng/âm lượng.
- [x] Mở lại Tập xem dở thì tiếp tục đúng vị trí.
- [x] Hết Tập thì tự chuyển Tập sau khi bật tùy chọn.
- [x] Bỏ qua giới thiệu, ưu tiên cơ chế có sẵn của trang; có nút +85 giây.
- [x] Chọn được Máy chủ phát mà trang cung cấp.
- [x] Cửa sổ nhỏ khi thoát ra màn hình chính.

## Comments

2026-12-27: thử trên Redmi 23028RNCAG (Android 13 Go, chưa đăng nhập): phát, dừng, chạm đúp, +85s, tốc độ, VIP 1/2, toàn màn hình, khóa chạm, vuốt sáng/âm lượng, tự chuyển Tập, xem tiếp đúng vị trí.
Cửa sổ nhỏ chỉ thử được trên máy ảo; máy Android Go không có tính năng này, app tạm dừng khi ra ngoài.
Không gắn DevTools vào khung phát khi thử: video biến mất một lần sau khi gắn nhiều lần (chưa rõ nguyên nhân chắc chắn).
Chưa thử: Android dưới 12, luồng ExoPlayer, nút Tải lại, khi đã đăng nhập.
