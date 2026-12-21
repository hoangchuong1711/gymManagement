# CHẾ ĐỘ HƯỚNG DẪN CHỈNH SỬA CODE (GUIDE ONLY)

Dựa trên các yêu cầu thay đổi chức năng mà tôi đã mô tả ở phía trên, hãy phân tích source code hiện tại của dự án và tạo một tài liệu Markdown hướng dẫn tôi tự thực hiện các thay đổi đó.

## 1. Quy tắc bắt buộc

- TUYỆT ĐỐI KHÔNG tự ý chỉnh sửa, thêm, xóa hoặc đổi tên bất kỳ file source code nào.
- Không tự động triển khai các chức năng tôi yêu cầu.
- Không tự động refactor code, thay đổi dependency hoặc cấu hình dự án.
- Chỉ được phép tạo một file Markdown hướng dẫn trong thư mục docs/.
- Nếu chưa có thư mục docs/ thì được phép tạo thư mục này.
- Đặt tên file theo chức năng cần thay đổi, ví dụ docs/huong-dan-cap-nhat-button-home.md.
- Không ghi đè tài liệu đã tồn tại nếu chưa được yêu cầu.
- Viết tài liệu bằng tiếng Việt có dấu.

## 2. Phân tích source code trước khi viết hướng dẫn

Trước khi tạo tài liệu, hãy:

- Đọc và hiểu cấu trúc dự án hiện tại.
- Tìm kiếm và đọc tất cả các file có liên quan đến yêu cầu.
- Phân tích luồng xử lý hiện tại và các thành phần phụ thuộc.
- Xác định chính xác những file, class, hàm, biến, resource và layout cần thay đổi.
- Kiểm tra những thành phần có thể tái sử dụng.
- Tuân thủ kiến trúc, coding convention và công nghệ hiện tại của dự án.

Không được tự suy đoán tên file, tên hàm, tên biến, ID hoặc số dòng nếu chưa kiểm tra source code thực tế.

## 3. Cấu trúc tài liệu Markdown

Tài liệu phải bao gồm các phần sau.

### I. Tổng quan yêu cầu

- Chức năng hiện tại đang hoạt động như thế nào.
- Chức năng mong muốn sau khi thay đổi.
- Phương án thực hiện và lý do lựa chọn.
- Những chức năng khác có thể bị ảnh hưởng.

### II. Danh sách file cần thay đổi

Trình bày dưới dạng bảng.

| STT | Đường dẫn file | Hành động | Mục đích |
|-----|----------------|-----------|----------|
| 1 | ... | Sửa | ... |
| 2 | ... | Thêm mới | ... |
| 3 | ... | Xóa | ... |

### III. Hướng dẫn thực hiện chi tiết

Chia thành từng bước nhỏ và sắp xếp theo đúng thứ tự thực hiện để hạn chế lỗi trong quá trình chỉnh sửa.

Mỗi bước phải ghi rõ:

- Đường dẫn đầy đủ của file tính từ thư mục gốc dự án.
- Tên class và tên hàm liên quan nếu có.
- Số dòng hoặc khoảng dòng chính xác tại thời điểm đọc file.
- Đoạn code hoặc từ khóa để tôi có thể tìm kiếm bằng Ctrl + F.
- Hành động cần thực hiện: THÊM, SỬA, XÓA, THAY THẾ hoặc TẠO MỚI.
- Vị trí chèn code chính xác, trước hoặc sau đoạn code nào.
- Đoạn code hiện tại cần chỉnh sửa.
- Đoạn code mới sau khi chỉnh sửa.
- Giải thích ngắn gọn mục đích và nguyên lý hoạt động của thay đổi.

Áp dụng các quy tắc sau cho từng loại thao tác:

#### Trường hợp THÊM CODE
- Chỉ rõ thêm vào trước hoặc sau dòng code nào.
- Cung cấp đầy đủ đoạn code cần thêm.
- Cung cấp code xung quanh nếu cần để xác định đúng vị trí.

#### Trường hợp SỬA hoặc THAY THẾ CODE
- Hiển thị đoạn code CŨ nguyên văn từ source code hiện tại.
- Hiển thị đoạn code MỚI để tôi có thể copy và thay thế trực tiếp.
- Phân biệt rõ hai đoạn code.

#### Trường hợp XÓA CODE
- Chỉ rõ đoạn code bắt đầu và kết thúc ở đâu.
- Hiển thị đầy đủ đoạn code cần xóa.
- Kiểm tra các nơi đang sử dụng đoạn code đó và hướng dẫn xử lý những phần liên quan.

#### Trường hợp TẠO FILE MỚI
- Chỉ rõ thư mục cần tạo file.
- Ghi rõ tên file và loại file.
- Cung cấp toàn bộ nội dung hoàn chỉnh của file mới, bao gồm package và import nếu có.
- Chỉ hướng dẫn tôi tạo file, không tự tạo file source code.

### IV. Kiểm tra sau khi hoàn thành

- Hướng dẫn cách build và chạy để kiểm tra chức năng.
- Liệt kê từng trường hợp kiểm thử cụ thể.
- Mô tả kết quả mong đợi của từng trường hợp.
- Liệt kê các lỗi có thể gặp và cách khắc phục.
- Kiểm tra nguy cơ ảnh hưởng đến chức năng cũ.

### V. Checklist hoàn thành

Tạo danh sách checkbox Markdown để tôi có thể đánh dấu trong quá trình thực hiện.

Ví dụ:

- [ ] Bước 1 - Thêm resource màu sắc.
- [ ] Bước 2 - Cập nhật giao diện.
- [ ] Bước 3 - Xử lý sự kiện click.
- [ ] Bước 4 - Kiểm tra điều hướng.
- [ ] Bước 5 - Kiểm thử chức năng.

## 4. Yêu cầu về chất lượng hướng dẫn

- Hướng dẫn đủ chi tiết để một sinh viên đang học lập trình có thể tự làm theo.
- Code phải phù hợp với source code thực tế và có thể copy-paste trực tiếp.
- Không sử dụng dấu "..." để lược bỏ những phần code cần thêm hoặc thay thế.
- Không sử dụng pseudocode khi có thể cung cấp code hoàn chỉnh.
- Không hướng dẫn chung chung như "thêm logic xử lý tại đây" hoặc "cập nhật giao diện tương ứng".
- Liệt kê đầy đủ các import, dependency, resource và cấu hình cần bổ sung nếu có.
- Ưu tiên thay đổi tối thiểu để đáp ứng yêu cầu.
- Không thay đổi các chức năng ngoài phạm vi yêu cầu.
- Nếu có nhiều phương án, hãy chọn phương án phù hợp nhất với dự án hiện tại và giải thích ngắn gọn.
- Vì số dòng có thể thay đổi sau mỗi bước, luôn cung cấp thêm đoạn code làm mốc để tìm kiếm.
- Sử dụng code block Markdown đúng ngôn ngữ như java, kotlin, xml, sql, gradle,...
- Nếu có thông tin quan trọng chưa rõ và không thể xác định từ source code, hãy hỏi tôi trước khi đưa ra hướng dẫn.

## 5. Kiểm tra tài liệu trước khi kết thúc

Sau khi viết xong tài liệu, hãy tự đối chiếu lại với source code hiện tại để đảm bảo:

- Đường dẫn file chính xác.
- Tên class, hàm, biến và ID chính xác.
- Đoạn code cũ khớp với source code thực tế.
- Các bước thực hiện không mâu thuẫn với nhau.
- Không thiếu import hoặc các thay đổi phụ thuộc.
- Tất cả yêu cầu ban đầu đều đã được hướng dẫn.
- Không có file nào ngoài file Markdown hướng dẫn bị chỉnh sửa.

## 6. Phản hồi trong cuộc trò chuyện

Sau khi hoàn thành, chỉ cần trả lời ngắn gọn:

- Đường dẫn có thể nhấp vào của file Markdown vừa tạo.
- Tổng số bước thực hiện.
- Tổng số file dự kiến cần chỉnh sửa hoặc tạo mới.
- Những lưu ý quan trọng nếu có.

Không cần in lại toàn bộ nội dung tài liệu trong cuộc trò chuyện.

NHẮC LẠI: Nhiệm vụ của bạn là phân tích và viết tài liệu hướng dẫn. Tôi sẽ là người trực tiếp chỉnh sửa source code.