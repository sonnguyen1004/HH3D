# Nâng cấp HH3D: nguồn tự nhập, trình phát, các mục, tập mới

Status: ready-for-agent

Thuật ngữ theo `CONTEXT.md`. Quyết định nền: `docs/adr/0001`, `docs/adr/0002`.

## Vấn đề

- App tự đi theo link rút gọn để tìm Nguồn. Ngày 2026-12-27 link này dẫn tới trang bị cảnh báo lừa đảo, và app sẽ gửi mật khẩu, cookie tới đó.
- Khung web phát phim không xem tiếp đúng chỗ, không tự chuyển Tập, không có cử chỉ tua.
- Các mục thiếu tải thêm, thiếu lọc theo Theo dõi, không báo Tập mới.

## Giải pháp

1. **Nguồn và tài khoản**: người dùng tự nhập Nguồn. Mật khẩu lưu mã hóa trên máy, chỉ gửi tới Nguồn mới sau khi người dùng xác nhận.
2. **Trình phát**: bộ điều khiển của app phủ trên khung web sạch.
3. **Các mục**: Trang chủ, Khám phá, Tủ phim, Lịch chiếu, theo thứ tự đó. Hiện điểm và số lượt đánh giá.
4. **Tập mới**: kiểm tra nền khoảng 3 giờ một lần, bật/tắt được.
5. **Dọn dẹp**: bỏ phần Firebase không dùng.

## Phát hành

Đẩy code lên kho GitHub riêng tư, người dùng Pull trong AI Studio rồi bấm Update app. Bản thử trên máy dùng mã app riêng để cài song song.

## Kiểm thử

Kiểm ở ranh giới hành vi: quy tắc địa chỉ Nguồn, cookie và chuyển hướng qua máy chủ HTTP giả, lưu mật khẩu. Trình phát phải thử trên máy ảo hoặc máy thật.

## Ngoài phạm vi

- Tự dò tên miền dưới mọi hình thức.
- Tách luồng video sang ExoPlayer hoặc vượt lớp bảo vệ luồng.
- Bình luận, cảm xúc, gửi đánh giá.
- Đồng bộ qua Firestore.
