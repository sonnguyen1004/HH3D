# 01 - Nguồn tự nhập và giữ đăng nhập

Status: ready-for-human

## Tiêu chí hoàn thành

- [x] Không còn lời gọi nào tới bit.ly/hh3d hay link rút gọn khác; bỏ mọi nút và cài đặt tự dò.
- [x] Người dùng nhập địa chỉ Nguồn; chỉ nhận https. App kiểm tra kết nối trước khi đổi.
- [x] Nguồn chuyển hướng sang trang khác thì app không đi theo, chỉ báo địa chỉ mới.
- [x] Cookie chỉ gửi tới đúng Nguồn đã cấp nó. Mật khẩu không bị gửi theo chuyển hướng.
- [x] Đăng nhập bằng mật khẩu có tùy chọn lưu; mật khẩu mã hóa bằng Android Keystore, không vào bản sao lưu.
- [x] Đổi Nguồn khi có mật khẩu đã lưu: hỏi "Đăng nhập lại?", hiện rõ tên miền, chỉ gửi khi đồng ý.
- [x] Đăng xuất xóa mật khẩu đã lưu.
- [x] Bản cũ nâng lên: Nguồn từng được tự dò bị bỏ, quay về https://hoathinh3d.si một lần.
- [x] Phim đã lưu từ Nguồn cũ vẫn mở được trên Nguồn mới, kể cả tên miền không chứa "hh3d".

## Comments

2026-12-27: Đã làm xong. 14 test trên máy và 1 test Android Keystore trên máy ảo đều qua. Đã thử trên máy ảo: nâng cấp từ dữ liệu bản cũ, từ chối link rút gọn và trang không phải HH3D, hỏi trước khi gửi mật khẩu.

Chưa thử: đăng nhập bằng tài khoản thật, cả mật khẩu lẫn Google. Cần người dùng thử một lần.

Đã xóa sớm ba file Firestore không nơi nào gọi tới (kho dữ liệu, xử lý lỗi, màn đăng nhập cũ) vì chúng dùng các cài đặt vừa bỏ. Phần còn lại nằm ở đầu việc 05.
