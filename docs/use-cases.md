# Use Case

```mermaid
flowchart LR
    SV[Sinh viên] --> U1([UC1 Quản lý khoản vay và đợt giải ngân])
    SV --> U2([UC2 Ghi thu chi theo nguồn và lọc giao dịch])
    SV --> U3([UC3 Theo dõi ngân sách tháng])
    SV --> U4([UC4 Xem Dashboard])
    SV --> U5([UC5 Xuất giải trình vốn vay tháng])
    SV --> U6([UC6 Quản lý chứng từ hóa đơn])
    SV --> U7([UC7 Hồ sơ giải trình chuẩn ngân hàng & chia sẻ])
    U5 --> SAF[Bộ chọn tệp Android]
    U6 --> CAM[Máy ảnh / Bộ chọn tệp]
    U7 --> SHARE[Trình chia sẻ Android]
```

| Use case | Tiền điều kiện và kích hoạt | Luồng chính | Nhánh thay thế hoặc lỗi | Hậu điều kiện |
|---|---|---|---|---|
| UC1 / US1 | Mở mục Vốn vay | 1. Tạo hồ sơ và hạn mức. 2. Chọn hồ sơ, nhập ngày và số tiền đợt. 3. Xem thanh tiến độ đã giải ngân / hạn mức và số dư từng đợt. | Có thể sửa hoặc xóa theo ràng buộc F1. Nếu vượt hạn mức, giữ biểu mẫu và báo lỗi. | Đợt hợp lệ xuất hiện trong danh sách nguồn chi. |
| UC2 / US2 | Có danh mục phù hợp. Chi vốn vay cần đợt đã nhận. | 1. Chọn thu/chi. 2. Nhập ngày, danh mục, nguồn, số tiền, ghi chú và chứng từ tùy chọn. 3. Lưu. 4. Lọc theo Tất cả / Thu nhập / Chi tiêu. | Thu chỉ dùng nguồn cá nhân. Sửa/xóa từ danh sách. Hủy xóa giữ bản ghi. Ngày hoặc vốn không hợp lệ thì báo lỗi. | Sổ và các phép tổng hợp phản ánh cùng trạng thái. |
| UC3 / US3 | Mở Ngân sách, chọn tháng | 1. Chọn danh mục chi. 2. Đặt hạn mức. 3. Xem đã chi, còn lại và thanh tiến độ. | Trùng cặp tháng–danh mục báo lỗi chặn trùng. Vượt hạn mức đổi thanh tiến độ và nhãn sang màu đỏ. | Lưu một ngân sách cho cặp tháng và danh mục. |
| UC4 / US4 | Mở Tổng quan | 1. Mặc định tháng hiện tại. 2. Đọc tổng dòng tiền và biểu đồ tròn cơ cấu chi tiêu theo tháng. 3. Đổi tháng để đối chiếu. | Tháng rỗng hiển thị 0, tránh chia cho 0 khi tính tỷ trọng. | Chỉ đọc dữ liệu. |
| UC5 / US5 | Có hồ sơ vay | 1. Chọn khoản vay và tháng. 2. Xem trước tổng hợp, cảnh báo thiếu chứng từ và chi tiết phát sinh. 3. Chọn PDF hoặc CSV và vị trí lưu. | Hủy bộ chọn quay lại xem trước. Lỗi ghi không báo thành công và cho thử lại. | Hoàn tất khi đóng luồng ghi thành công, sổ gốc giữ nguyên. |
| UC6 | Đang tạo hoặc sửa giao dịch | 1. Chọn ảnh/PDF từ thiết bị hoặc chụp ảnh hóa đơn trực tiếp. 2. Hệ thống sao chép chứng từ vào bộ nhớ nội bộ. 3. Xem lại ảnh/PDF ngay trong form hoặc xóa chứng từ nhầm. 4. Lưu giao dịch. | Thiết bị không hỗ trợ camera hoặc file lỗi sẽ báo thông báo. Hủy form tự dọn file tạm vừa chọn/chụp. | Chứng từ lưu bền vững trong app, không mất quyền sau khi khởi động lại máy. |
| UC7 | Mở mục Giải trình và đã có khoản vay | 1. Nhập và lưu hồ sơ giải trình theo khoản vay (Họ tên, MSSV, Trường/Khoa, Đơn vị cho vay, Số hợp đồng). 2. Kiểm tra cảnh báo khoản chi thiếu chứng từ. 3. Xuất PDF chuẩn ngân hàng (bảng tổng hợp, bảng chi theo danh mục, bảng kê chi tiết có mã CT-01, khung ký xác nhận, phụ lục hình ảnh chứng từ) hoặc bấm Chia sẻ PDF. | Thiếu Họ tên hoặc Đơn vị cho vay sẽ yêu cầu nhập trước khi xuất/chia sẻ. Chứng từ không phải ảnh vẫn liệt kê tên trong bảng kê. | Hồ sơ lưu riêng theo từng khoản vay; file PDF sẵn sàng nộp hoặc gửi qua ứng dụng chia sẻ. |
