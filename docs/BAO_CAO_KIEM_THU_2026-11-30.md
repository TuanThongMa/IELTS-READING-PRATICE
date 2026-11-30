# Kiểm thử trước buổi báo cáo IELTS Reading

Đợt kiểm thử ngày 29–30/11/2026. Đã chạy bản build React trên Microsoft Edge, API Spring Boot và PostgreSQL 17. Các thao tác tạo, sửa, nộp và xóa dùng tài khoản cùng cơ sở dữ liệu kiểm thử riêng. Thư viện demo được kiểm tra ở chế độ đọc với 17 passage và 4 full test đã xuất bản.

## Kết quả theo chức năng

| Phần | Thao tác kiểm thử | Kết quả quan sát |
|---|---|---|
| Khởi động và build | Kiểm tra Docker Compose, API health, trang web, build frontend và chạy Maven clean verify | API báo UP. PostgreSQL và OCR báo healthy. Vite build thành công, có cảnh báo kích thước gói JavaScript. Maven chạy 17 test, tất cả đạt, không bỏ qua test nào. |
| Đăng ký và xác nhận email | Mở trang cá nhân khi chưa đăng nhập, đăng ký, nhận mã qua SMTP thử nghiệm, nhập sai rồi nhập đúng, bấm trở về trang đăng nhập | Trang cá nhân chuyển đến đăng nhập. Mã sai có thông báo. Mã đúng hiển thị “Đăng ký tài khoản thành công”. Người dùng bắt đầu phiên sau khi tự đăng nhập. Các test backend cũng kiểm tra gửi lại, hết hạn, dùng lại mã, nhập sai 5 lần và lỗi gửi thư. |
| Hồ sơ | Xem email, sửa tên, đổi mật khẩu, đăng xuất và đăng nhập bằng mật khẩu mới | Email chỉ đọc. Tên và mật khẩu mới có hiệu lực. |
| Thư viện | Xem hai trang passage, đổi bộ lọc, chọn Full test, thử khung nhìn máy tính và điện thoại | 17 passage chia thành 9 và 8 bài. Có 3 thẻ mỗi hàng trên máy tính và 1 thẻ ở chiều rộng 390 px. |
| Biên soạn passage | Tạo nháp bằng giao diện admin, kiểm tra khi chưa có câu, thêm 16 cấu hình nhóm qua API, xuất bản trên giao diện | Nháp trống chưa đủ điều kiện xuất bản. Học viên mở được bài đã xuất bản và làm đúng 20/20 câu. |
| Dạng câu hỏi | Làm bài mẫu gồm True/False/Not Given, Yes/No/Not Given, trắc nghiệm một hoặc nhiều đáp án, bốn dạng matching, completion và short answer | Đã chọn, kéo thả, bỏ rồi gán lại đáp án matching. Các ô trong đoạn, bảng và sơ đồ quy trình nhận đáp án riêng. Ô giới hạn một từ báo lỗi khi nhập quá giới hạn. |
| Xóa và đánh số | Tạo hai nhóm gồm 3 và 2 câu. Bỏ câu giữa nhóm đầu, sau đó xóa cả nhóm đầu qua API admin | Sau lần đầu, số câu liên tục từ 1 đến 4. Sau lần hai, hai câu còn lại giữ đúng nội dung và mang số 1, 2. |
| Ghép full test | Đối chiếu số câu của từng đề đang xuất bản. Tạo, kiểm tra và xuất bản một đề mới trong dữ liệu thử | Cả 4 đề có đủ các số từ 1 đến 40 theo thứ tự. Đề vừa ghép xuất hiện trong thư viện học viên. |
| Làm passage lẻ | Chọn câu ở thanh dưới, trả lời, tải lại trang, theo dõi đồng hồ, nộp bài, mở lại kết quả và làm lượt mới | Đáp án còn sau tải lại, số câu đã làm và bỏ qua đúng. Quan sát được lần lưu thời gian ở giây 15. Kết quả còn sau tải lại. |
| Highlight | Bật bằng H, tạo highlight, tải lại, bấm highlight, hủy bằng Esc hoặc bấm ra ngoài, sau đó xác nhận Clear highlight | Bấm lần đầu chỉ mở nút. Xác nhận mới xóa. Highlight thuộc đúng lượt làm, còn ở màn xem lại, lượt mới mở ra trống. Đã thử thao tác xóa trên cả passage và full test. |
| Full test và chế độ thi thật | Chọn chế độ từ thư viện, chuyển đến câu 40, thoát, tiếp tục, nộp, xem lại. Qua API, lưu đủ 40 đáp án, nộp lặp và thử hết giờ | Thi thật có Highlight và ẩn Tra từ. Lượt được tiếp tục đúng, đồng hồ giữ thời gian. Lượt trống đạt 0/40. Lượt đúng toàn bộ đạt 40/40, band 9.0. Nộp lặp giữ nguyên kết quả. Khi cho đồng hồ thử vượt mốc cuối, backend tự nộp tại 60:00. |
| Lịch sử và trang chủ | Kiểm tra sau 1 lượt passage và 3 lượt full test đã nộp. Lọc theo đề, mở kết quả và đối chiếu thống kê tuần | Lịch sử chung có đúng 4 lượt. Lọc theo full test trả đúng 3 lượt. Danh sách lọc khớp bài đã làm. Thời lượng là số hợp lệ. Bảng 7 ngày đếm đúng 4 lượt nộp. |
| Từ vựng | Bật T, tra từ trong bài, tra lại, lưu nghĩa và ngữ cảnh vào danh mục. Thử sửa/xóa ghi chú ngoài bài, xem trước, lật flashcard và đánh dấu đã thuộc | API từ điển thật trả dữ liệu, tra lại giữ cùng mục từ. Ngữ cảnh lấy từ passage. Audio đã lưu khớp nghĩa chọn và URL trả dữ liệu âm thanh. Trạng thái đã thuộc được ghi. Test riêng xác nhận lưu trùng tái sử dụng ghi chú. |
| PDF và OCR | Upload một PDF có trang văn bản và trang ảnh. Chờ xử lý, lấy bản nháp, lưu phiên bản, mở và chuyển trang PDF gốc trên Edge | Tác vụ đạt REVIEW_READY sau khi xử lý đủ hai trang. Hệ thống phân biệt TEXT và OCR, nhận được nội dung từ ảnh và lưu được bản duyệt. Cả hai trang PDF gốc hiển thị. Bản OCR mẫu nhận sai một dấu câu ở cuối dòng. |

## Phạm vi của kết quả

- Các kiểm thử HTTP và trình duyệt dùng dữ liệu thử. Với email thật, Gmail đã chấp nhận xác thực SMTP với mã 235. Mã dùng trong bài kiểm thử đăng ký được lấy từ hộp thư thử nghiệm. Khả năng thư đến Inbox hoặc Spam của một địa chỉ người dùng thật chưa được đo.
- Mốc hết giờ của full test được kiểm tra bằng cách đưa đồng hồ trong cơ sở dữ liệu thử đến gần phút 60. Lần lưu thời gian 15 giây của passage được quan sát theo thời gian thực.
- PDF được kiểm tra đến bước admin xem và lưu bản duyệt. Mẫu hai trang chưa đủ để đánh giá độ chính xác OCR cho cả một đề scan 40 câu. Khi triển khai bản build, máy chủ cần phục vụ file worker đuôi `.mjs` với kiểu nội dung JavaScript để xem được PDF gốc.
- Trình duyệt đã chạy là Microsoft Edge, gồm kiểm tra giao diện thư viện ở chiều rộng điện thoại. Đợt này chưa đo tải 30–50 người dùng đồng thời và chưa thử trên thiết bị iOS/Android thật.
