# Bảng chọn tài khoản Google

**Vì sao:** đăng nhập và đổi tài khoản nhanh, không phải gõ email. Chủ app duyệt ngày 2026-12-28.

**Hành vi**
- Bấm "Đăng nhập bằng Google" mở bảng chọn tài khoản của Android (loại `com.google`).
- Chọn xong: mở trang Google của Nguồn với email điền sẵn (`login_hint`).
- Đóng bảng chọn: ở lại màn đăng nhập. Máy không mở được bảng chọn: vào thẳng trang Google như cũ.
- Đăng xuất: xóa mọi cookie trong trình duyệt nhúng (Nguồn và Google). Tài khoản trên máy không đổi.

**Ràng buộc:** không xin quyền đọc danh sách tài khoản; email chỉ gửi cho Google, không ghi log, không lưu; người dùng tự làm bước "không phải robot" của Nguồn; chưa phát hành.

**Cách đã cân nhắc**
- Bảng chọn của Android (đã chọn): không cần quyền, app chỉ biết tài khoản được chọn.
- Tự quét danh sách: phải xin thêm quyền.
- Đăng nhập một chạm: Nguồn phải đăng ký app với Google.

**Quyết định khi làm**
- Email được thêm lúc trình duyệt nhúng chuyển sang trang xin quyền của Google, một lần mỗi lượt, vì Nguồn có thể chặn bước app tự hỏi trước địa chỉ đó.
- Bỏ `prompt=select_account` nếu có, vì người dùng vừa chọn rồi; các giá trị khác giữ nguyên.
- Khi chọn tài khoản, xóa cookie đăng nhập cũ của Nguồn trước, để không vào lại tài khoản cũ.

**Bổ sung sau khi thử trên Redmi (2026-12-28)**
- Google nhận `login_hint` nhưng vẫn để trống ô email, nên app tự điền ô đó một lần; người dùng tự bấm Tiếp theo và nhập mật khẩu.
- Luồng Google luôn bắt đầu tại `/auth/google` trong trình duyệt nhúng, như trang làm trên Android: Nguồn đặt cookie `hh3d_ga_state` ở bước này và cần nó khi Google trả về. Trước đây app gọi bước này từ ngoài nên cookie nằm sai chỗ.
- Màn đăng nhập làm theo mẫu của Nguồn, theo yêu cầu của chủ app.
