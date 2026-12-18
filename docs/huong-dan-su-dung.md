# Hướng dẫn sử dụng StudentFinance

## Xem bộ dữ liệu mẫu

Sổ mới đã có sẵn bộ mẫu. Với sổ đã dùng, vào **Tổng quan → Thêm bộ dữ liệu mẫu**, rồi xác nhận. Bộ mẫu dùng tháng hiện tại cho các phát sinh chính và tháng trước cho đợt giải ngân đầu tiên. Các khoản thu chi mẫu được cộng vào thống kê chung. Ngân sách đã đặt cho cùng danh mục và tháng được giữ lại.

| Màn hình | Ví dụ để kiểm tra |
|---|---|
| **Tổng quan** | Tháng hiện tại có 2.100.000 đ thu cá nhân, 700.000 đ giải ngân và 1.120.000 đ chi từ bộ mẫu. Sổ có phát sinh riêng sẽ cộng các khoản đó vào tổng. |
| **Giao dịch** | Mua giáo trình 120.000 đ từ đợt bổ sung, có chứng từ minh họa. In tài liệu 80.000 đ dùng tiền cá nhân. |
| **Vốn vay** | **Vay học tập (mẫu)** có hạn mức 5.000.000 đ, với hai đợt giải ngân tổng cộng 2.700.000 đ. |
| **Ngân sách** | Chi Học tập từ bộ mẫu là 385.000 đ trong tháng. Nếu dùng hạn mức mẫu 300.000 đ thì vượt 85.000 đ. |
| **Giải trình** | Chọn **Vay học tập (mẫu)**. Đầu kỳ 1.700.000 đ + giải ngân 700.000 đ − chi vốn vay 305.000 đ = cuối kỳ 2.095.000 đ. |

## Lập sổ

1. Vào **Vốn vay → Thêm khoản vay**, nhập tên và hạn mức. Trong khoản vay vừa tạo, chọn **Thêm đợt giải ngân** để nhập ngày nhận và số tiền thực nhận. Hạn mức và vốn đã nhận là hai chỉ tiêu riêng.
2. Vào **Giao dịch → Thêm giao dịch**. Chọn loại, danh mục, ngày, số tiền và nguồn. Với chi từ vốn vay, chọn đúng mục gồm tên khoản vay và đợt giải ngân. Có thể chọn một ảnh hoặc PDF làm chứng từ rồi lưu.
3. Vào **Ngân sách**, chọn tháng và đặt hạn mức cho danh mục. Cả chi cá nhân và chi từ vốn vay cùng danh mục đều ảnh hưởng ngân sách. **Tổng quan** tách thu cá nhân, giải ngân và chi trong tháng.

## Lập và lưu báo cáo

1. Mở **Giải trình**. Dùng hai nút tháng và danh sách khoản vay để chọn kỳ. Ngày đầu và ngày cuối tháng đều thuộc kỳ.
2. Đối chiếu bốn chỉ tiêu. **Cuối kỳ = đầu kỳ + giải ngân trong kỳ − chi từ vốn vay trong kỳ.** Đầu kỳ là tiền nhận trước tháng trừ chi vốn vay trước tháng. Kỳ rỗng vẫn thể hiện phần vốn chuyển sang. Số dư phản ánh vốn chưa sử dụng.
3. Đọc chi tiết từng ngày. Dòng chi thể hiện đợt cấp vốn, danh mục, ghi chú, số tiền và tên chứng từ đã lưu. Hai chứng từ trên một giao dịch vẫn chỉ có một số tiền. Ảnh tương thích có thể xuất hiện trong phụ lục PDF.
4. Nhập **Họ tên người lập** và **Đơn vị cho vay**. Khi bắt đầu xuất, ứng dụng ghi nhớ hai trường này trong Room cho khoản vay đang chọn. Đọc dòng khai báo về nguồn dữ liệu trước khi lưu.
5. Chọn **Xuất PDF** hoặc **Xuất CSV**. Trong bộ chọn của Android, chọn thư mục (ví dụ Downloads), kiểm tra tên tệp rồi chọn **Lưu**. Nút Quay lại hủy việc chọn nơi lưu. Nếu có lỗi ghi, chọn lại nơi lưu và xuất lại.
6. Mở PDF bằng ứng dụng đọc PDF. Với CSV, dùng phần nhập văn bản của Excel hoặc LibreOffice, chọn UTF-8, dấu phẩy phân cột và dấu ngoặc kép bao trường. Số tiền xuất theo đồng nguyên. Dòng **Tổng hợp** chứa bốn số kỳ; các dòng **Giải ngân** và **Chi vốn vay** chứa phát sinh. Cột chứng từ có thể chứa nhiều tên, mỗi tên một dòng trong cùng một ô.

Khi một khoản chi xuất hiện sai kỳ hoặc sai nguồn, sửa giao dịch trong sổ rồi xuất bản mới. Tệp đã lưu thể hiện dữ liệu tại lúc bấm xuất. App hoạt động offline; vị trí lưu đám mây trong bộ chọn tệp có thể phụ thuộc mạng của nhà cung cấp.
