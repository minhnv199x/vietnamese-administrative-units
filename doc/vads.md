# VADS 1.0
# VIETNAMESE ADDRESS DATA STANDARD
## Bộ tiêu chuẩn thông tin và chuẩn hóa địa chỉ Việt Nam

| Thuộc tính | Giá trị |
|---|---|
| Mã tiêu chuẩn | VADS |
| Phiên bản | 1.0 |
| Trạng thái | Dự thảo tiêu chuẩn kỹ thuật |
| Phạm vi | Toàn bộ lãnh thổ Việt Nam |
| Ngôn ngữ chuẩn | Tiếng Việt |
| Thứ tự địa chỉ | FIXED – Cố định |
| Quy chuẩn viết tắt | FULL – Viết đầy đủ |
| Địa chỉ lịch sử | CONVERT – Chuyển đổi sang hiện hành |
| Ngày ban hành | 14/12/2026 |

---

# PHẦN 1. TỔNG QUAN

## 1.1. Mục đích

VADS (Vietnamese Address Data Standard) là bộ tiêu chuẩn quy định cấu trúc, thành phần, cách ghi, cách viết tắt và quy tắc chuẩn hóa thông tin địa chỉ tại Việt Nam.

Mục tiêu là đưa mọi cách ghi địa chỉ khác nhau về một cấu trúc dữ liệu thống nhất, có khả năng:

- Nhận diện chính xác từng thành phần địa chỉ.
- Chuẩn hóa địa chỉ theo một thứ tự cố định.
- Chuẩn hóa các từ viết tắt thành tên đầy đủ.
- Nhận diện các cấu trúc số nhà, ngõ, ngách, hẻm, kiệt.
- Nhận diện địa chỉ công trình, căn hộ, khu đô thị, khu công nghiệp.
- Chuyển đổi địa chỉ hành chính cũ sang địa chỉ hành chính hiện hành.
- Hỗ trợ tìm kiếm, đối chiếu và định vị địa lý (Geocoding).
- Hạn chế suy diễn, nhầm lẫn hoặc tự tạo thông tin địa chỉ không có căn cứ.

## 1.2. Phạm vi áp dụng

VADS áp dụng cho:

1. Địa chỉ nhà ở đô thị.
2. Địa chỉ nhà ở nông thôn.
3. Địa chỉ chung cư, căn hộ, tòa nhà.
4. Địa chỉ văn phòng, cơ quan, doanh nghiệp.
5. Địa chỉ bệnh viện, trường học, cơ sở y tế.
6. Địa chỉ khu đô thị, khu dân cư.
7. Địa chỉ khu công nghiệp, nhà máy.
8. Địa chỉ cửa hàng, trung tâm thương mại.
9. Địa chỉ theo tuyến đường, quốc lộ, tỉnh lộ.
10. Địa chỉ theo địa danh, mốc nhận diện.
11. Địa chỉ lịch sử sử dụng đơn vị hành chính trước khi sắp xếp.
12. Các dạng địa chỉ không đầy đủ, viết tắt hoặc sai chính tả.

## 1.3. Nguyên tắc nền tảng

VADS 1.0 bắt buộc tuân thủ 3 nguyên tắc:

| Mã | Nguyên tắc | Quy định |
|---|---|---|
| VADS-P01 | FIXED ORDER | Các thành phần địa chỉ khi xuất ra phải tuân thủ thứ tự cố định. |
| VADS-P02 | FULL NAME | Địa chỉ chuẩn hóa phải sử dụng tên thành phần đầy đủ, không viết tắt. |
| VADS-P03 | CURRENT ADMIN | Địa chỉ lịch sử phải được chuyển đổi sang đơn vị hành chính hiện hành khi có đủ dữ liệu xác thực. |

Các nguyên tắc bổ sung:

- Không bắt buộc mọi địa chỉ phải có đầy đủ tất cả thành phần.
- Không tự tạo thông tin địa chỉ còn thiếu.
- Không làm mất dữ liệu gốc.
- Không thay đổi mã định danh số nhà, căn hộ, tòa nhà.
- Không tự suy diễn quan hệ địa lý chỉ từ dấu phân cách.
- Phải phân biệt tên gọi địa phương và đơn vị hành chính.
- Phải bảo toàn nguồn gốc và khả năng truy vết của dữ liệu.

## 1.4. Phân biệt tiêu chuẩn kỹ thuật và quy định pháp luật

VADS là tiêu chuẩn kỹ thuật đề xuất, không phải văn bản quy phạm pháp luật.

Khi có sự khác biệt giữa quy ước VADS và quy định pháp luật về đánh số nhà, đơn vị hành chính hoặc địa danh, quy định pháp luật và dữ liệu chính thức được ưu tiên.

Các quy tắc về thứ tự ghép chuỗi trong VADS phục vụ chuẩn hóa dữ liệu, không thay thế quy định về cấp phát số nhà hoặc tên đơn vị hành chính.

---

# PHẦN 2. CẤU TRÚC VÀ THỨ TỰ ĐỊA CHỈ

## 2.1. Nguyên tắc sắp xếp

Địa chỉ chuẩn hóa được sắp xếp theo thứ tự:

**Từ vị trí nhỏ nhất đến khu vực lớn nhất.**

Các thành phần được đặt theo thứ tự ưu tiên cố định. Thành phần không xuất hiện sẽ được bỏ qua, không tạo giá trị giả.

## 2.2. Thứ tự chuẩn VADS 1.0

| STT | Nhóm | Thành phần | Ví dụ |
|---:|---|---|---|
| 1 | Công trình | Căn hộ | Căn hộ 2515A |
| 2 | Công trình | Phòng | Phòng 302 |
| 3 | Công trình | Tầng | Tầng 25 |
| 4 | Công trình | Cầu thang | Cầu thang 2 |
| 5 | Công trình | Khối nhà / Block | Khối A |
| 6 | Công trình | Tòa nhà | Tòa Gemek 2 |
| 7 | Địa chỉ | Số nhà | Số 192 |
| 8 | Giao thông | Ngách / Hẻm | Ngách 12 |
| 9 | Giao thông | Ngõ / Kiệt | Ngõ 95 |
| 10 | Giao thông | Đường / Phố | Đường Nguyễn Trãi |
| 11 | Khu vực | Tổ dân phố / Khu phố | Tổ dân phố 5 |
| 12 | Khu vực | Thôn / Xóm / Ấp / Bản / Buôn | Thôn Đông |
| 13 | Khu vực | Khu dân cư | Khu dân cư Trung Sơn |
| 14 | Khu vực | Khu đô thị | Khu đô thị Nam An Khánh |
| 15 | Khu vực | Khu công nghiệp / Cụm công nghiệp | Khu công nghiệp Quang Minh |
| 16 | Hành chính | Phường / Xã / Đặc khu | Xã An Khánh |
| 17 | Hành chính | Tỉnh / Thành phố trực thuộc Trung ương | Thành phố Hà Nội |
| 18 | Quốc gia | Quốc gia | Việt Nam |

**Quy định:**

1. Thứ tự trên là thứ tự ghép chuỗi chuẩn.
2. Không đảo vị trí các thành phần khi xuất địa chỉ.
3. Thành phần không có dữ liệu được bỏ qua.
4. Không tự bổ sung thành phần bị thiếu.
5. Không dùng thứ tự xuất hiện trong địa chỉ gốc để quyết định thứ tự chuẩn hóa.
6. Các nhóm khu vực có thể không đồng thời xuất hiện trong cùng một địa chỉ.
7. Thứ tự ghép chuỗi không đồng nghĩa với quan hệ cha-con về mặt địa lý.

Ví dụ: Tổ dân phố và Khu đô thị có thể là hai thông tin khu vực độc lập. Việc VADS đặt chúng ở các vị trí khác nhau trong chuỗi địa chỉ không có nghĩa Tổ dân phố nhất thiết nằm trong Khu đô thị.

## 2.3. Quy tắc xử lý thành phần đồng cấp

Một số địa chỉ có nhiều thành phần cùng loại.

Ví dụ:

- Nhiều khối nhà trong một dự án.
- Nhiều tòa nhà trong cùng một khu đô thị.
- Nhiều cấp ngõ hoặc ngách.
- Nhiều mã phòng trong một cơ sở.

Quy định:

- Phải lưu được thứ tự lồng nhau.
- Không gộp các thành phần khác nhau thành một chuỗi không thể phân tích.
- Không tự tạo thêm cấp phân cấp.
- Nếu không xác định được quan hệ giữa các thành phần, giữ nguyên chuỗi gốc và đánh dấu chưa xác định.

Ví dụ:

`Ngách 12, Ngõ 95, Đường Nguyễn Trãi`

Không được tự chuyển thành:

`Ngõ 12, Ngách 95, Đường Nguyễn Trãi`.

## 2.4. Quy tắc vị trí công trình

Đối với địa chỉ bên trong công trình, sử dụng thứ tự:

**Căn hộ → Phòng → Tầng → Cầu thang → Khối nhà → Tòa nhà.**

Ví dụ:

`Căn hộ 2515A, Tầng 25, Khối A, Tòa Gemek 2`

Nếu mã căn hộ đã chứa thông tin tầng thì không tự động tách tầng từ mã căn.

Ví dụ:

`Căn hộ 2515A`

Không được tự suy ra tầng 25 nếu chưa xác minh quy tắc đánh số căn hộ của tòa nhà.

---

# PHẦN 3. DANH MỤC THÀNH PHẦN ĐỊA CHỈ

## 3.1. Nhóm công trình

| Thành phần | Định nghĩa | Ví dụ |
|---|---|---|
| Căn hộ | Đơn vị ở độc lập trong chung cư | Căn hộ 2515A |
| Phòng | Phòng trong công trình | Phòng 302 |
| Tầng | Tầng của công trình | Tầng 5 |
| Cầu thang | Lối tiếp cận theo cầu thang | Cầu thang 2 |
| Khối nhà | Khối công trình | Khối A |
| Tháp | Tháp trong tổ hợp công trình | Tháp B |
| Tòa nhà | Công trình độc lập hoặc khối công trình | Tòa Gemek 2 |
| Nhà biệt thự | Nhà ở biệt thự | Biệt thự BT4 |
| Nhà liền kề | Nhà thuộc dãy liền kề | Nhà LK12 |
| Ki-ốt | Điểm kinh doanh trong công trình | Ki-ốt 15 |
| Lô | Vị trí lô đất | Lô 04-10A |

Quy tắc:

- Giữ nguyên mã công trình.
- Không tự mở rộng mã nếu không có căn cứ.
- Không nhầm mã lô với số nhà.
- Không nhầm mã căn hộ với số phòng.
- Không nhầm tên dự án với tên tòa nhà.

## 3.2. Nhóm số nhà

Các loại dữ liệu:

| Thành phần | Ví dụ |
|---|---|
| Số nhà nguyên | 192 |
| Số nhà có chữ cái | 20A |
| Số nhà có hậu tố | 20Bis |
| Số nhà có dấu gạch ngang | 20-1 |
| Số nhà có dấu gạch chéo | 192/12 |
| Số nhà kết hợp chữ và số | 12A/3 |
| Số nhà trong khu quy hoạch | BT4-12 |

Quy tắc:

1. Giữ nguyên chuỗi số nhà.
2. Không tự bỏ chữ cái hoặc hậu tố.
3. Không tự chuyển dấu `/` thành dấu `-`.
4. Không tự chuyển `20A` thành `20`.
5. Không tách mã nhà thành nhiều trường nếu chưa xác định được cấu trúc.
6. Không loại bỏ số 0 ở đầu khi nó thuộc mã định danh.

## 3.3. Nhóm giao thông

### 3.3.1. Đường / Phố

| Loại | Ví dụ |
|---|---|
| Đường | Đường Nguyễn Trãi |
| Phố | Phố Huế |
| Đại lộ | Đại lộ Thăng Long |
| Quốc lộ | Quốc lộ 1A |
| Tỉnh lộ | Tỉnh lộ 419 |
| Đường tỉnh | Đường tỉnh 419 |
| Đường liên xã | Đường liên xã Đông La |
| Đường nội bộ | Đường nội bộ Khu đô thị |
| Đường cao tốc | Đường cao tốc Hà Nội – Hải Phòng |
| Ngõ phố | Ngõ 95 Nguyễn Trãi |

Không tự chuyển tên gọi Đường thành Phố hoặc ngược lại nếu không có dữ liệu xác nhận.

### 3.3.2. Ngõ / Ngách / Hẻm / Kiệt

| Thành phần | Định nghĩa sử dụng trong VADS |
|---|---|
| Ngõ | Lối đi thuộc mạng lưới giao thông trong khu dân cư |
| Ngách | Nhánh nhỏ thuộc ngõ |
| Hẻm | Tên gọi địa phương của lối đi nhỏ |
| Kiệt | Tên gọi địa phương, thường gặp tại miền Trung |
| Hẻm nhánh | Nhánh của hẻm |
| Ngách nhánh | Nhánh nhỏ hơn của ngách, nếu dữ liệu địa phương xác định |

Tham chiếu pháp lý: Thông tư 08/2024/TT-BXD và Văn bản hợp nhất 05/VBHN-BXD.

VADS giữ nguyên tên gọi thực tế khi chuẩn hóa hiển thị. Không tự động thay thế tất cả Hẻm bằng Ngách hoặc tất cả Kiệt bằng Ngõ.

Trong dữ liệu phân loại có thể ánh xạ về nhóm giao thông chung, nhưng phải bảo toàn tên gọi gốc.

## 3.4. Nhóm khu vực dân cư

| Thành phần | Ví dụ |
|---|---|
| Tổ dân phố | Tổ dân phố 5 |
| Khu phố | Khu phố 3 |
| Thôn | Thôn Đông |
| Xóm | Xóm 4 |
| Ấp | Ấp Tân Lập |
| Bản | Bản Nậm Cang |
| Buôn | Buôn Ako Dhong |
| Sóc | Sóc Trăng |
| Làng | Làng Đông |
| Khu dân cư | Khu dân cư Trung Sơn |
| Khu tái định cư | Khu tái định cư số 2 |

Không mặc định các thành phần trên là đơn vị hành chính.

Tổ dân phố, thôn, xóm, ấp, bản, buôn có thể là tên gọi của tổ chức cộng đồng dân cư hoặc địa danh, tùy trường hợp.

## 3.5. Nhóm khu quy hoạch và khu chức năng

| Thành phần | Ví dụ |
|---|---|
| Khu đô thị | Khu đô thị Nam An Khánh |
| Khu dân cư | Khu dân cư Trung Sơn |
| Khu công nghiệp | Khu công nghiệp Quang Minh |
| Cụm công nghiệp | Cụm công nghiệp Hai Bà Trưng |
| Khu chế xuất | Khu chế xuất Tân Thuận |
| Khu kinh tế | Khu kinh tế Dung Quất |
| Khu thương mại | Khu thương mại ... |
| Khu du lịch | Khu du lịch ... |
| Khu nghỉ dưỡng | Khu nghỉ dưỡng ... |

Các khu vực trên không phải đơn vị hành chính.

Không tự đưa Khu đô thị hoặc Khu công nghiệp vào trường Phường/Xã.

## 3.6. Nhóm đơn vị hành chính

Từ ngày 01/07/2025, VADS 1.0 sử dụng cấu trúc hành chính hai cấp:

| Cấp | Loại đơn vị |
|---|---|
| Cấp tỉnh | Tỉnh |
| Cấp tỉnh | Thành phố trực thuộc Trung ương |
| Cấp xã | Xã |
| Cấp xã | Phường |
| Cấp xã | Đặc khu |

Không sử dụng Quận, Huyện, Thị xã, Thành phố thuộc tỉnh như cấp hành chính hiện hành.

Các cấp này vẫn được nhận diện trong địa chỉ lịch sử để phục vụ chuyển đổi.

Danh mục đơn vị hành chính phải được lấy từ nguồn dữ liệu chính thức, không tự tạo bằng AI.

---

# PHẦN 4. QUY CHUẨN VIẾT TẮT

## 4.1. Nguyên tắc

VADS áp dụng FULL NAME:

- Địa chỉ đầu vào được phép sử dụng viết tắt.
- Địa chỉ chuẩn hóa phải viết đầy đủ.
- Không giữ nguyên viết tắt nếu đã xác định được nghĩa.
- Không tự mở rộng viết tắt có nhiều nghĩa khi chưa có ngữ cảnh.
- Không thay đổi tên riêng hoặc mã định danh.

## 4.2. Từ điển viết tắt hành chính

| Viết tắt | Tên đầy đủ |
|---|---|
| P. | Phường |
| X. | Xã |
| ĐK | Đặc khu |
| TP. | Thành phố |
| T. | Tỉnh |
| Q. | Quận |
| H. | Huyện |
| TX. | Thị xã |
| TT. | Thị trấn |
| TT | Trung tâm, nếu đúng ngữ cảnh |
| PTTW | Thành phố trực thuộc Trung ương |

Các từ Quận, Huyện, Thị xã, Thị trấn chỉ dùng để nhận diện địa chỉ lịch sử hoặc dữ liệu nguồn, không tự động đưa vào địa chỉ hành chính hiện hành.

## 4.3. Từ điển viết tắt giao thông

| Viết tắt | Tên đầy đủ |
|---|---|
| Đ. | Đường |
| ĐL. | Đại lộ |
| QL. | Quốc lộ |
| TL. | Tỉnh lộ |
| ĐT. | Đường tỉnh |
| Ng. | Ngõ, nếu ngữ cảnh xác nhận |
| Ngách | Ngách |
| H. | Hẻm, nếu ngữ cảnh xác nhận |
| K. | Kiệt, nếu ngữ cảnh xác nhận |

## 4.4. Từ điển viết tắt khu vực

| Viết tắt | Tên đầy đủ |
|---|---|
| TDP | Tổ dân phố |
| KP | Khu phố |
| KĐT | Khu đô thị |
| KDC | Khu dân cư |
| KCN | Khu công nghiệp |
| CCN | Cụm công nghiệp |
| KCX | Khu chế xuất |
| KKT | Khu kinh tế |
| KTT | Khu tập thể |

## 4.5. Từ điển viết tắt công trình

| Viết tắt | Tên đầy đủ |
|---|---|
| CH | Căn hộ |
| CC | Chung cư |
| BT | Biệt thự |
| LK | Liền kề |
| CT | Chung cư hoặc công trình, cần xác định ngữ cảnh |
| T. | Tòa nhà, nếu ngữ cảnh xác nhận |
| P. | Phòng, nếu ngữ cảnh xác nhận |
| Tầng | Tầng |
| Block | Khối nhà |
| Tower | Tòa tháp |

## 4.6. Quy tắc giải nghĩa viết tắt đa nghĩa

Một ký hiệu có thể có nhiều ý nghĩa.

Ví dụ:

| Ký hiệu | Khả năng 1 | Khả năng 2 |
|---|---|---|
| P. | Phường | Phòng |
| H. | Huyện | Hẻm |
| T. | Tỉnh | Tầng / Tòa |
| TT. | Thị trấn | Trung tâm |
| Ng. | Ngõ | Nguyễn |
| Đ. | Đường | Đông |
| CT | Công trình | Chung cư |

Quy tắc xử lý:

1. Ưu tiên ngữ cảnh gần nhất.
2. Kiểm tra vị trí trong chuỗi địa chỉ.
3. Kiểm tra cấu trúc địa chỉ hợp lệ.
4. Đối chiếu danh mục địa danh.
5. Nếu vẫn không xác định được, giữ nguyên chuỗi gốc và đưa vào `unresolved_components`.

Ví dụ:

`P.302, Tòa nhà A, Phường Tây Hồ`

Phân tích:

- `P.302` → Phòng 302.
- `Phường Tây Hồ` → Phường Tây Hồ.

Không được giải nghĩa cả hai ký hiệu P. thành Phường.

---

# PHẦN 5. QUY TẮC SỐ NHÀ VÀ KÝ HIỆU ĐỊA CHỈ

## 5.1. Số nhà có chữ cái

| Đầu vào | Chuẩn hóa |
|---|---|
| 20A | 20A |
| 20B | 20B |
| 20Bis | 20Bis |
| 20-1 | 20-1 |
| 20-2 | 20-2 |
| 20/1 | 20/1 |
| 20/1A | 20/1A |

Không tách chữ cái hoặc hậu tố thành thành phần độc lập nếu không có quy tắc đánh số được xác nhận.

## 5.2. Số nhà có dấu gạch chéo

Dấu `/` có thể biểu thị:

- Số nhà phân cấp.
- Số nhà trong hẻm.
- Ngõ và ngách.
- Số căn hoặc phòng.
- Mã lô, mã công trình.
- Mã nội bộ.

VADS không mặc định dấu `/` luôn có cùng ý nghĩa.

### Quy tắc phân tích

| Bước | Quy định |
|---|---|
| 1 | Lưu nguyên chuỗi gốc. |
| 2 | Nhận diện từ khóa đứng trước và sau. |
| 3 | Xác định ngữ cảnh số nhà, công trình hoặc giao thông. |
| 4 | Kiểm tra quan hệ với các thành phần địa chỉ khác. |
| 5 | Chỉ phân tách khi đủ căn cứ. |
| 6 | Nếu không xác định được, giữ nguyên dạng thô. |

### Ví dụ

**Trường hợp 1:**

Đầu vào: `192/12/223 Nguyễn Trãi`

Không đủ căn cứ để xác định cả ba số là số nhà, ngõ, ngách.

Kết quả:

- `house_number_raw`: `192/12/223`
- `house_number`: chưa xác định cấu trúc con.
- Không tự tách thành số nhà 223, ngách 12, ngõ 192.

**Trường hợp 2:**

Đầu vào: `Ngách 95/34, Đường Nguyễn Trãi`

Kết quả:

- `lane_type`: `Ngách`
- `lane_number_raw`: `95/34`
- `street`: `Đường Nguyễn Trãi`
- `unresolved_components`: cấu trúc nội bộ của số `95/34` chưa xác minh.

Không tự khẳng định `95` là ngõ và `34` là ngách chỉ dựa vào dấu `/`.

**Trường hợp 3:**

Đầu vào: `BT4/12, Khu đô thị Nam An Khánh`

Kết quả:

- `building_or_plot_code`: `BT4/12`
- `urban_area`: `Khu đô thị Nam An Khánh`

Không phân tích thành số nhà 12 trong ngõ 4.

## 5.3. Số nhà kết hợp dấu gạch ngang

Dấu `-` có thể biểu thị:

- Số nhà phát sinh.
- Khoảng số.
- Mã lô.
- Mã tòa.
- Mã phòng.
- Mã công trình.

Ví dụ:

| Đầu vào | Cách xử lý |
|---|---|
| 20-1 | Giữ nguyên |
| 20-2 | Giữ nguyên |
| BT4-12 | Mã công trình/lô nếu có căn cứ |
| HH1-1205 | Mã căn/tòa, cần ngữ cảnh |
| 10-12 Nguyễn Trãi | Có thể là khoảng số nhà, cần xác minh |

## 5.4. Số nhà có dấu chấm

Ví dụ:

- 12.3
- 12.5A
- Lô 04.10

Không tự chuyển dấu chấm thành dấu `/` hoặc dấu `-`.

Nếu không xác định được cấu trúc, giữ nguyên chuỗi.

## 5.5. Số nhà trong ngõ, ngách, hẻm, kiệt

VADS sử dụng cấu trúc địa chỉ từ trong ra ngoài:

**Số nhà → Ngách/Hẻm → Ngõ/Kiệt → Đường/Phố.**

Ví dụ:

`Số 12, Ngách 34, Ngõ 95, Đường Nguyễn Trãi`

Đây là thứ tự ghép chuỗi chuẩn khi từng thành phần đã được xác định riêng biệt.

Không đồng nhất cách ghi số nhà của từng địa phương. Phải phân biệt:

- Tên loại lối đi.
- Số hiệu lối đi.
- Chuỗi số hiệu chưa phân tích được.

---

# PHẦN 6. CHUẨN HÓA TÊN VÀ CÁCH VIẾT

## 6.1. Chữ hoa và chữ thường

Quy tắc:

1. Viết hoa chữ cái đầu của tên loại thành phần.
2. Viết hoa tên riêng.
3. Giữ nguyên chữ viết hoa trong mã định danh.
4. Không tự thay đổi cách viết tên riêng đã được xác nhận.
5. Không tự sửa tên thương mại hoặc tên dự án.

Ví dụ:

| Đầu vào | Đầu ra |
|---|---|
| p. tây hồ | Phường Tây Hồ |
| tp hà nội | Thành phố Hà Nội |
| kđt nam an khánh | Khu đô thị Nam An Khánh |
| đường nguyễn trãi | Đường Nguyễn Trãi |
| tòa gemek 2 | Tòa Gemek 2 |

## 6.2. Dấu tiếng Việt

- Địa chỉ chuẩn phải giữ dấu tiếng Việt.
- Không tự suy diễn dấu của tên riêng nếu có nhiều khả năng.
- Có thể tạo trường tìm kiếm không dấu riêng.
- Không thay thế tên chính thức bằng cách viết không dấu.

Ví dụ:

`Nguyen Trai` có thể được nhận diện là `Nguyễn Trãi` nếu được đối chiếu với danh mục đường phù hợp.

Nếu có nhiều địa danh cùng tên, phải sử dụng các thành phần khác để phân biệt.

## 6.3. Khoảng trắng và dấu phân cách

Quy tắc:

- Một khoảng trắng giữa các từ.
- Không có khoảng trắng thừa ở đầu/cuối.
- Các thành phần trong chuỗi chuẩn được ngăn cách bằng dấu phẩy và một khoảng trắng.
- Không tự xóa dấu `/`, `-`, `.` bên trong mã định danh.
- Không tự thay đổi ký tự đặc biệt trong tên công trình.

Ví dụ:

`Căn hộ 2515A, Tòa Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội`

---

# PHẦN 7. ĐƠN VỊ HÀNH CHÍNH VÀ CHUYỂN ĐỔI ĐỊA CHỈ CŨ

## 7.1. Cấu trúc hành chính hiện hành

Từ ngày 01/07/2025, VADS sử dụng mô hình chính quyền địa phương hai cấp.

Cấu trúc:

**Phường/Xã/Đặc khu → Tỉnh/Thành phố trực thuộc Trung ương.**

Không sử dụng Quận/Huyện/Thị xã/Thành phố thuộc tỉnh làm cấp hành chính hiện hành trong chuỗi chuẩn.

## 7.2. Nguồn dữ liệu hành chính

Danh mục hành chính phải lấy từ nguồn chính thức.

Nguồn tham chiếu:

- Nghị quyết 202/2025/QH15 về sắp xếp đơn vị hành chính cấp tỉnh.
- Quyết định 19/2025/QĐ-TTg ban hành danh mục và mã số đơn vị hành chính Việt Nam.
- Các nghị quyết sắp xếp đơn vị hành chính cấp xã.
- Các văn bản sửa đổi, bổ sung hoặc thay thế được ban hành sau đó.

## 7.3. Quy tắc chuyển đổi địa chỉ cũ

VADS áp dụng chính sách CONVERT.

Ví dụ địa chỉ đầu vào:

`Số 10, Đường Nguyễn Trãi, Quận Thanh Xuân, Thành phố Hà Nội`

Nếu xác minh được đơn vị hành chính cấp xã hiện hành tương ứng, đầu ra phải chuyển thành:

`Số 10, Đường Nguyễn Trãi, Phường [tên hiện hành], Thành phố Hà Nội`

Không được giữ Quận Thanh Xuân trong trường `normalized_address` của địa chỉ hiện hành.

Tuy nhiên, phải lưu địa chỉ cũ trong trường dữ liệu lịch sử để truy vết.

## 7.4. Điều kiện được phép chuyển đổi

Chỉ được chuyển đổi khi:

1. Có tên đơn vị hành chính cũ.
2. Có tỉnh/thành phố cũ hoặc thông tin đủ để xác định địa bàn.
3. Có bảng ánh xạ chính thức hoặc nguồn dữ liệu xác thực.
4. Xác định được đơn vị hành chính mới tương ứng.
5. Không có nhiều kết quả ánh xạ chưa được phân biệt.

## 7.5. Trường hợp không thể chuyển đổi

Nếu không xác định được phường/xã hiện hành:

- Không tự chọn đơn vị gần nhất.
- Không tự suy ra từ tên đường.
- Không sử dụng AI để tạo tên phường/xã.
- Đánh dấu `ADMIN_MAPPING_UNRESOLVED`.
- Giữ nguyên dữ liệu cũ trong trường lịch sử.
- Không đưa địa chỉ chưa xác minh thành địa chỉ chuẩn đã hoàn tất.

## 7.6. Quản lý lịch sử hành chính

Mỗi đơn vị hành chính nên có:

| Trường | Ý nghĩa |
|---|---|
| admin_code | Mã đơn vị hành chính |
| admin_name | Tên đơn vị |
| admin_type | Tỉnh, thành phố, phường, xã, đặc khu |
| parent_code | Mã đơn vị cấp trên |
| valid_from | Ngày bắt đầu hiệu lực |
| valid_to | Ngày kết thúc hiệu lực |
| successor_code | Mã đơn vị kế thừa nếu có |
| source | Nguồn xác thực |

Một đơn vị cũ có thể được chia thành nhiều đơn vị mới. Một đơn vị mới cũng có thể được hình thành từ nhiều đơn vị cũ.

Do đó, không được thiết kế ánh xạ hành chính theo giả định một-một.

---

# PHẦN 8. CÁC TRƯỜNG HỢP ĐỊA CHỈ ĐẶC THÙ

## 8.1. Chung cư và căn hộ

Ví dụ:

`Căn hộ 2515A, Tòa Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội`

Quy tắc:

- Nhận diện căn hộ riêng biệt.
- Nhận diện tòa nhà riêng biệt.
- Không tự suy ra số nhà.
- Không tự thêm đường nếu chưa có.
- Không nhầm tên khu đô thị với đơn vị hành chính.

## 8.2. Nhà trong khu tập thể

Ví dụ:

`Phòng 302, Nhà B3, Khu tập thể Thành Công, Phường Giảng Võ, Thành phố Hà Nội`

Quy tắc:

- Phòng 302 là thành phần công trình.
- Nhà B3 là mã nhà.
- Khu tập thể Thành Công là khu vực.
- Không tự chuyển Nhà B3 thành số nhà 3.

## 8.3. Nhà trong khu đô thị

Ví dụ:

`Biệt thự BT4-12, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội`

Quy tắc:

- Giữ nguyên mã BT4-12.
- Không tách thành số nhà 12 nếu chưa xác định.
- Khu đô thị được lưu riêng.
- Không tự thêm đường nội khu.

## 8.4. Nhà trong khu công nghiệp

Ví dụ:

`Lô B2, Khu công nghiệp Quang Minh, Xã ..., Tỉnh ...`

Quy tắc:

- Lô đất là thành phần riêng.
- Khu công nghiệp là khu vực chức năng.
- Không nhầm lô đất với số nhà.
- Đơn vị hành chính phải được xác minh.

## 8.5. Địa chỉ bệnh viện, trường học, cơ sở kinh doanh

Ví dụ:

`Bệnh viện A, Số 123, Đường Nguyễn Trãi, Phường ..., Thành phố Hà Nội`

Quy tắc:

- Tên tổ chức/cơ sở được lưu riêng với địa chỉ.
- Không đưa tên tổ chức vào trường đường hoặc số nhà.
- Có thể lưu nhiều cơ sở của cùng một tổ chức.
- Có thể có nhiều cổng ra vào nhưng phải xác định địa chỉ đại diện.

## 8.6. Địa chỉ theo mốc địa danh

Ví dụ:

`Gần cầu Đông Trù, Xã ..., Thành phố Hà Nội`

Quy tắc:

- `Gần cầu Đông Trù` là mô tả vị trí.
- Không coi đây là số nhà hoặc tên đường.
- Lưu vào `landmark` hoặc `location_description`.
- Không tự chuyển thành địa chỉ số nhà.

## 8.7. Địa chỉ chỉ có tên địa danh

Ví dụ:

`Nam An Khánh, Hà Nội`

Quy tắc:

- Không tự thêm số nhà.
- Không tự thêm đường.
- Chỉ nhận diện các thành phần có căn cứ.
- Đánh dấu địa chỉ chưa đầy đủ nếu cần độ chính xác đến nhà.

---

# PHẦN 9. CẤU TRÚC DỮ LIỆU CHUẨN

## 9.1. Nguyên tắc thiết kế

Dữ liệu phải được lưu dưới dạng các thành phần độc lập.

Không chỉ lưu một chuỗi `normalized_address`.

Mỗi thành phần cần có khả năng truy vết, kiểm tra và xác minh độc lập.

## 9.2. Schema chuẩn VADS

```json
{
  "standard": "VADS",
  "version": "1.0",
  "raw_address": "",
  "normalized_address": "",
  "address_status": "NORMALIZED",
  "components": {
    "unit": null,
    "room": null,
    "floor": null,
    "staircase": null,
    "block": null,
    "building": null,
    "house_number": null,
    "house_number_raw": null,
    "lane": null,
    "alley": null,
    "street": null,
    "residential_group": null,
    "hamlet": null,
    "residential_area": null,
    "urban_area": null,
    "industrial_zone": null,
    "ward": null,
    "province": null,
    "postal_code": null,
    "country": "Việt Nam",
    "landmark": null
  },
  "administrative": {
    "legacy_address": null,
    "conversion_status": "NOT_REQUIRED",
    "conversion_source": null
  },
  "warnings": [],
  "unresolved_components": [],
  "source_metadata": {
    "normalization_source": null,
    "administrative_reference_version": null
  }
}
```

## 9.3. Ý nghĩa các trường

| Trường | Kiểu | Bắt buộc | Ý nghĩa |
|---|---|---|---|
| raw_address | String | Có | Địa chỉ gốc |
| normalized_address | String | Có sau xử lý | Chuỗi địa chỉ chuẩn |
| address_status | Enum | Có | Trạng thái chuẩn hóa |
| unit | String | Không | Căn hộ |
| room | String | Không | Phòng |
| floor | String | Không | Tầng |
| staircase | String | Không | Cầu thang |
| block | String | Không | Khối nhà |
| building | String | Không | Tòa nhà |
| house_number | String | Không | Số nhà đã xác định |
| house_number_raw | String | Không | Chuỗi số nhà gốc |
| lane | String | Không | Ngách/hẻm |
| alley | String | Không | Ngõ/kiệt |
| street | String | Không | Đường/phố |
| residential_group | String | Không | Tổ dân phố/khu phố |
| hamlet | String | Không | Thôn/xóm/ấp/bản/buôn |
| residential_area | String | Không | Khu dân cư |
| urban_area | String | Không | Khu đô thị |
| industrial_zone | String | Không | Khu công nghiệp |
| ward | String | Không | Phường/xã/đặc khu |
| province | String | Không | Tỉnh/thành phố |
| postal_code | String | Không | Mã bưu chính |
| country | String | Có giá trị mặc định | Quốc gia |
| landmark | String | Không | Mốc địa danh |

## 9.4. Quy định về dữ liệu null

- Không có thông tin: `null`.
- Không được xác định: `null` và bổ sung `unresolved_components`.
- Không được thay bằng chuỗi rỗng nếu hệ thống đã quy ước null.
- Không dùng giá trị `Unknown` thay thế dữ liệu thiếu.
- Không tự tạo giá trị mặc định cho số nhà, đường, phường/xã.

## 9.5. Mở rộng dữ liệu

Trong triển khai thực tế, mỗi thành phần có thể được mở rộng thành object:

```json
{
  "name": "An Khánh",
  "type": "commune",
  "official_name": "Xã An Khánh",
  "admin_code": null,
  "source": "ADMIN_REFERENCE",
  "confidence": 1.0
}
```

Lưu ý: ví dụ trên là cấu trúc minh họa. Mã đơn vị hành chính phải lấy từ danh mục chính thức, không được tự điền.

---

# PHẦN 10. QUY TRÌNH CHUẨN HÓA

## 10.1. Quy trình tổng thể

```text
INPUT: Raw Address
       |
       v
[1] Preserve Original
       |
       v
[2] Text Preprocessing
       |
       v
[3] Component Recognition
       |
       v
[4] Abbreviation Expansion
       |
       v
[5] Address Parsing
       |
       v
[6] Administrative Conversion
       |
       v
[7] Validation
       |
       v
[8] Fixed-order Formatting
       |
       v
[9] JSON + Normalized Address
```

## 10.2. Bước 1 – Preserve Original

Lưu nguyên chuỗi địa chỉ đầu vào.

Không sửa chính tả hoặc viết hoa ngay trên dữ liệu gốc.

## 10.3. Bước 2 – Text Preprocessing

Thực hiện:

- Chuẩn hóa Unicode.
- Chuẩn hóa khoảng trắng.
- Loại bỏ khoảng trắng đầu/cuối.
- Nhận diện ký tự đặc biệt.
- Không làm mất dấu `/`, `-`, `.`.
- Không làm mất số 0 đầu mã định danh.

## 10.4. Bước 3 – Component Recognition

Nhận diện:

- Công trình.
- Số nhà.
- Ngõ, ngách, hẻm, kiệt.
- Đường, phố.
- Khu vực dân cư.
- Khu đô thị.
- Khu công nghiệp.
- Đơn vị hành chính.
- Địa danh/mốc nhận diện.

## 10.5. Bước 4 – Abbreviation Expansion

Áp dụng từ điển viết tắt.

Chỉ mở rộng khi có đủ ngữ cảnh.

Ví dụ:

`P. Tây Hồ` → `Phường Tây Hồ`

`P.302` → `Phòng 302` nếu ngữ cảnh là địa chỉ trong tòa nhà.

## 10.6. Bước 5 – Address Parsing

Tách các thành phần thành trường dữ liệu.

Không tách các chuỗi chưa xác định cấu trúc.

## 10.7. Bước 6 – Administrative Conversion

Đối chiếu dữ liệu hành chính lịch sử với danh mục hiện hành.

Chỉ chuyển đổi khi xác định được kết quả duy nhất hoặc có kết quả được xác minh bằng nguồn đáng tin cậy.

## 10.8. Bước 7 – Validation

Kiểm tra:

- Tên đơn vị hành chính.
- Mã hành chính.
- Tính hợp lệ của loại thành phần.
- Quan hệ địa lý.
- Sự trùng lặp.
- Dữ liệu mâu thuẫn.
- Các thành phần chưa xác định.

## 10.9. Bước 8 – Fixed-order Formatting

Ghép địa chỉ theo thứ tự VADS 1.0.

Không dùng thứ tự đầu vào.

## 10.10. Bước 9 – Output

Trả về:

- Địa chỉ gốc.
- Địa chỉ chuẩn hóa.
- Các thành phần.
- Trạng thái.
- Cảnh báo.
- Thành phần chưa xác định.
- Thông tin nguồn dữ liệu.

---

# PHẦN 11. QUY TẮC VALIDATION VÀ KIỂM SOÁT CHẤT LƯỢNG

## 11.1. Mức độ lỗi

| Mức | Ý nghĩa | Xử lý |
|---|---|---|
| ERROR | Dữ liệu sai hoặc mâu thuẫn nghiêm trọng | Không công nhận kết quả hoàn chỉnh |
| WARNING | Có thành phần chưa xác minh | Cho phép trả kết quả có cảnh báo |
| INFO | Thông tin bổ sung | Không ảnh hưởng kết quả |

## 11.2. Danh mục cảnh báo

| Mã | Ý nghĩa |
|---|---|
| ABBREVIATION_AMBIGUOUS | Viết tắt có nhiều cách hiểu |
| HOUSE_NUMBER_AMBIGUOUS | Số nhà chưa xác định cấu trúc |
| SLASH_STRUCTURE_UNRESOLVED | Không xác định được cấu trúc dấu `/` |
| ADMIN_MAPPING_UNRESOLVED | Không xác định được đơn vị hành chính hiện hành |
| ADMIN_CONFLICT | Đơn vị hành chính mâu thuẫn |
| STREET_UNVERIFIED | Chưa xác minh tên đường |
| BUILDING_UNVERIFIED | Chưa xác minh tòa nhà |
| DUPLICATE_COMPONENT | Thành phần địa chỉ bị lặp |
| MISSING_ADMIN_COMPONENT | Thiếu thành phần hành chính |
| LANDMARK_ONLY | Địa chỉ chỉ có mốc địa danh |
| LEGACY_ADMIN_DETECTED | Phát hiện đơn vị hành chính cũ |
| COMPONENT_TYPE_UNRESOLVED | Chưa xác định loại thành phần |

## 11.3. Quy tắc không được phép

1. Không tự tạo số nhà.
2. Không tự tạo tên đường.
3. Không tự tạo tên phường/xã.
4. Không tự tạo quận/huyện hoặc đơn vị hành chính khác.
5. Không tự tạo mã hành chính.
6. Không tự chuyển tên gọi địa phương thành tên gọi khác.
7. Không tự tách dấu `/` khi chưa xác định được cấu trúc.
8. Không tự thay đổi mã công trình.
9. Không xóa thành phần địa chỉ chưa xác định.
10. Không coi kết quả AI là dữ liệu hành chính chính thức nếu chưa đối chiếu.

---

# PHẦN 12. BỘ TEST CASE VADS 1.0

## 12.1. Nhóm chuẩn hóa cơ bản

| ID | Đầu vào | Kết quả mong đợi |
|---|---|---|
| TC001 | p. tây hồ, tp hà nội | Phường Tây Hồ, Thành phố Hà Nội |
| TC002 | đường nguyễn trãi, p. thanh xuân | Đường Nguyễn Trãi, Phường Thanh Xuân (chỉ khi xác minh tên hiện hành) |
| TC003 | kđt nam an khánh, xã an khánh, hà nội | Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội |
| TC004 | số 20a nguyễn trãi | Số nhà 20A, Đường Nguyễn Trãi |
| TC005 | tổ 5, thôn đông, xã ... | Tổ dân phố 5 hoặc Tổ 5 tùy xác minh loại, Thôn Đông, Xã ... |

## 12.2. Nhóm công trình và căn hộ

| ID | Đầu vào | Kết quả mong đợi |
|---|---|---|
| TC010 | p2515a gemek 2 | Căn hộ 2515A, Tòa Gemek 2 |
| TC011 | phòng 302 nhà b3 thành công | Phòng 302, Nhà B3, Khu tập thể Thành Công |
| TC012 | tầng 5 tòa a | Tầng 5, Tòa A |
| TC013 | block a tower b | Khối A, Tòa tháp B |
| TC014 | bt4-12 kđt nam an khánh | Biệt thự BT4-12, Khu đô thị Nam An Khánh |

Không tự suy diễn thành phần chưa có.

## 12.3. Nhóm ngõ, ngách, số nhà

| ID | Đầu vào | Kết quả mong đợi |
|---|---|---|
| TC020 | số 12 ngách 34 ngõ 95 nguyễn trãi | Số nhà 12, Ngách 34, Ngõ 95, Đường Nguyễn Trãi |
| TC021 | 192/12/223 nguyễn trãi | Giữ nguyên số nhà thô, chưa phân tách nếu thiếu căn cứ |
| TC022 | ngách 95/34 nguyễn trãi | Ngách 95/34, Đường Nguyễn Trãi; chưa tách cấu trúc con |
| TC023 | hẻm 12 đường lê lợi | Hẻm 12, Đường Lê Lợi |
| TC024 | kiệt 12 đường trần phú | Kiệt 12, Đường Trần Phú |
| TC025 | 20-1 nguyễn trãi | Số nhà 20-1, Đường Nguyễn Trãi |
| TC026 | 20bis nguyễn trãi | Số nhà 20Bis, Đường Nguyễn Trãi |
| TC027 | bt4/12 nam an khánh | Giữ mã BT4/12, không phân tích thành hẻm |

## 12.4. Nhóm viết tắt đa nghĩa

| ID | Đầu vào | Kết quả mong đợi |
|---|---|---|
| TC030 | P.302, Tòa A | Phòng 302, Tòa A |
| TC031 | P. Tây Hồ, Hà Nội | Phường Tây Hồ, Thành phố Hà Nội |
| TC032 | H. 12, Nguyễn Trãi | Chưa xác định H. nếu thiếu ngữ cảnh |
| TC033 | Ng. Nguyễn Trãi | Không tự mở rộng nếu chưa xác định Ng. |
| TC034 | T. 5, Tòa A | Tầng 5, Tòa A nếu ngữ cảnh xác nhận |

## 12.5. Nhóm địa chỉ hành chính cũ

| ID | Đầu vào | Kết quả mong đợi |
|---|---|---|
| TC040 | Quận Thanh Xuân, Thành phố Hà Nội | Chuyển sang phường hiện hành khi xác định được địa bàn |
| TC041 | Huyện Hoài Đức, Thành phố Hà Nội | Không tự chọn xã/phường mới nếu chưa biết địa bàn cụ thể |
| TC042 | Thành phố Thủ Đức, Thành phố Hồ Chí Minh | Chuyển theo địa chỉ cụ thể và dữ liệu ánh xạ chính thức |
| TC043 | Phường cũ + Quận cũ + Tỉnh cũ | Chuyển đổi theo bảng lịch sử hành chính |
| TC044 | Địa chỉ cũ có nhiều phường mới kế thừa | Yêu cầu thêm thông tin để xác định |

## 12.6. Nhóm địa chỉ đặc thù

| ID | Đầu vào | Kết quả mong đợi |
|---|---|---|
| TC050 | Bệnh viện A, Nguyễn Trãi, Hà Nội | Tách tên cơ sở khỏi thành phần địa chỉ |
| TC051 | Trường Đại học A, Cơ sở 2 | Nhận diện cơ sở và thông tin tổ chức |
| TC052 | Lô B2 KCN Quang Minh | Lô B2, Khu công nghiệp Quang Minh |
| TC053 | Gần cầu Đông Trù, Hà Nội | Landmark, không tự tạo số nhà |
| TC054 | Nam An Khánh, Hà Nội | Địa chỉ khu vực, chưa xác định vị trí nhà |
| TC055 | Chợ X, Ki-ốt 15 | Ki-ốt 15, Chợ X |

## 12.7. Nhóm dữ liệu sai hoặc thiếu

| ID | Đầu vào | Kết quả mong đợi |
|---|---|---|
| TC060 | 123 | Chỉ nhận diện chuỗi số, chưa đủ xác định địa chỉ |
| TC061 | Nguyễn Trãi | Chỉ nhận diện tên đường có khả năng |
| TC062 | Hà Nội | Nhận diện Thành phố Hà Nội |
| TC063 | 20A, 20B | Không tự gộp hai số nhà |
| TC064 | P. X, H. Y | Không tự suy diễn tên hành chính |
| TC065 | 192//12 | Giữ nguyên dữ liệu lỗi, cảnh báo cấu trúc |

## 12.8. Tiêu chí đánh giá test

Mỗi test case phải đánh giá:

1. Nhận diện đúng thành phần.
2. Không bỏ sót thông tin.
3. Không tự tạo dữ liệu.
4. Viết đầy đủ các từ viết tắt đã xác định.
5. Tuân thủ thứ tự cố định.
6. Chuyển đổi hành chính chính xác.
7. Giữ nguyên mã định danh.
8. Cảnh báo đúng khi không đủ dữ liệu.

Không đánh giá AI chỉ dựa trên việc chuỗi đầu ra trông có vẻ hợp lý.

---

# PHẦN 13. TIÊU CHÍ NGHIỆM THU VADS 1.0

## 13.1. Chỉ tiêu chức năng

| Chỉ tiêu | Yêu cầu |
|---|---|
| Nhận diện thành phần | Đúng theo bộ test chuẩn |
| Thứ tự ghép địa chỉ | 100% theo VADS |
| Viết tắt đã xác định | 100% mở rộng đầy đủ |
| Bảo toàn mã định danh | Không làm thay đổi |
| Bảo toàn dữ liệu gốc | 100% |
| Xử lý dấu `/` | Không suy diễn sai |
| Chuyển đổi hành chính | Có nguồn xác thực |
| Xử lý dữ liệu thiếu | Không tự tạo |
| Cảnh báo | Đúng loại và đúng trường hợp |

## 13.2. Chỉ tiêu chất lượng AI

Các chỉ tiêu đánh giá đề xuất:

- Precision nhận diện thành phần: tối thiểu 98%.
- Recall nhận diện thành phần: tối thiểu 98%.
- Exact match của các trường hành chính đã xác minh: 100%.
- Tỷ lệ tự tạo dữ liệu không có căn cứ: 0%.
- Tỷ lệ bảo toàn chuỗi số nhà và mã công trình: 100%.
- Tỷ lệ đúng thứ tự xuất địa chỉ: 100%.

Các chỉ tiêu trên là mục tiêu nghiệm thu kỹ thuật, không phải số liệu hiệu năng đã được kiểm chứng.

## 13.3. Bộ dữ liệu kiểm thử

Khuyến nghị xây dựng tối thiểu 1.000 mẫu địa chỉ thực tế, phân bổ:

| Nhóm | Số lượng mục tiêu |
|---|---:|
| Địa chỉ đô thị | 150 |
| Địa chỉ nông thôn | 100 |
| Chung cư và căn hộ | 100 |
| Ngõ, ngách, hẻm, kiệt | 150 |
| Số nhà đặc biệt | 100 |
| Viết tắt và lỗi chính tả | 100 |
| Địa chỉ hành chính cũ | 100 |
| Khu công nghiệp, khu đô thị | 50 |
| Bệnh viện, trường học, cơ sở kinh doanh | 50 |
| Địa chỉ thiếu hoặc mơ hồ | 100 |
| **Tổng** | **1.000** |

---

# PHẦN 14. TỔ CHỨC TRIỂN KHAI

## 14.1. Các module đề xuất

| Module | Chức năng |
|---|---|
| Address Preprocessor | Chuẩn hóa ký tự và khoảng trắng |
| Address Dictionary | Từ điển thành phần và viết tắt |
| Address Parser | Phân tích cấu trúc địa chỉ |
| Address Normalizer | Chuẩn hóa từng thành phần |
| Administrative Resolver | Chuyển đổi đơn vị hành chính |
| Address Validator | Kiểm tra tính hợp lệ |
| Address Formatter | Ghép địa chỉ theo thứ tự VADS |
| Address Geocoder | Tìm tọa độ địa lý |

## 14.2. Nguyên tắc phân chia trách nhiệm AI và Backend

**Backend chịu trách nhiệm:**

- Lưu dữ liệu gốc.
- Cung cấp từ điển.
- Cung cấp danh mục hành chính.
- Cung cấp bảng ánh xạ lịch sử.
- Kiểm tra mã định danh.
- Kiểm tra kết quả theo quy tắc cứng.
- Ghép chuỗi theo thứ tự cố định.

**AI chịu trách nhiệm:**

- Nhận diện thành phần từ ngôn ngữ tự nhiên.
- Giải nghĩa viết tắt theo ngữ cảnh.
- Phân tích cấu trúc địa chỉ.
- Đưa ra các thành phần chưa xác định.
- Phát hiện mâu thuẫn.
- Đề xuất cách chuẩn hóa có căn cứ.

AI không được tự tạo dữ liệu hành chính hoặc thay thế nguồn dữ liệu chính thức.

## 14.3. Nguyên tắc kết hợp với Geocoding

VADS là tiêu chuẩn dữ liệu địa chỉ, không phải tiêu chuẩn tọa độ.

Khi tích hợp Photon, OSM, Overture hoặc các dịch vụ bản đồ khác:

- Giữ nguyên `raw_address`.
- Sử dụng `normalized_address` làm đầu vào tìm kiếm.
- Lưu riêng địa chỉ do nhà cung cấp trả về.
- Không ghi đè dữ liệu chuẩn hóa bằng kết quả tìm kiếm.
- Không coi tọa độ của kết quả gần đúng là tọa độ chính xác của số nhà.
- Phải lưu nguồn và mức độ chính xác của tọa độ.

---

# PHẦN 15. QUẢN LÝ PHIÊN BẢN VÀ CẬP NHẬT

## 15.1. Nguyên tắc phiên bản

VADS sử dụng Semantic Versioning:

- MAJOR: Thay đổi cấu trúc hoặc quy tắc nền tảng.
- MINOR: Bổ sung thành phần, từ điển, quy tắc tương thích ngược.
- PATCH: Sửa lỗi diễn giải hoặc ví dụ.

## 15.2. Dữ liệu phải được cập nhật định kỳ

- Danh mục đơn vị hành chính.
- Mã đơn vị hành chính.
- Bảng ánh xạ địa chỉ cũ.
- Từ điển tên đường.
- Từ điển viết tắt.
- Danh mục khu đô thị.
- Danh mục khu công nghiệp.
- Danh mục địa danh.

## 15.3. Nguyên tắc không phá vỡ dữ liệu cũ

Khi nâng phiên bản:

- Không xóa dữ liệu gốc.
- Không thay đổi mã định danh lịch sử.
- Có khả năng tái chuẩn hóa dữ liệu theo phiên bản mới.
- Lưu phiên bản tiêu chuẩn đã sử dụng.
- Có khả năng so sánh kết quả giữa hai phiên bản.

---

# PHẦN 16. TÀI LIỆU THAM CHIẾU

Các nguồn tham chiếu pháp lý và dữ liệu:

1. Thông tư 08/2024/TT-BXD – Quy định đánh số và gắn biển số nhà, công trình xây dựng.
2. Thông tư 09/2025/TT-BXD – Sửa đổi, bổ sung các quy định liên quan đến sắp xếp tổ chức bộ máy và chính quyền địa phương hai cấp.
3. Văn bản hợp nhất 05/VBHN-BXD ngày 13/02/2026 – Văn bản hợp nhất quy định đánh số và gắn biển số nhà, công trình xây dựng.
4. Nghị quyết 202/2025/QH15 – Sắp xếp đơn vị hành chính cấp tỉnh.
5. Quyết định 19/2025/QĐ-TTg – Danh mục và mã số các đơn vị hành chính Việt Nam.
6. Các nghị quyết về sắp xếp đơn vị hành chính cấp xã.
7. Các văn bản chính thức khác liên quan đến địa danh, địa chỉ và mã bưu chính.

Nguồn tra cứu:

- Cơ sở dữ liệu quốc gia về văn bản pháp luật: https://vbpl.vn/
- Cổng văn bản Chính phủ: https://vanban.chinhphu.vn/
- Cổng thông tin Chính phủ: https://chinhphu.vn/
- Bộ Xây dựng: https://moc.gov.vn/

---

# PHỤ LỤC A. VÍ DỤ CHUẨN HÓA HOÀN CHỈNH

## A1. Địa chỉ chung cư

Đầu vào:

`P2515A, Gemek 2, KĐT Nam An Khánh, An Khánh, Hà Nội`

Đầu ra:

`Căn hộ 2515A, Tòa Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội`

## A2. Địa chỉ nhà trong ngõ

Đầu vào:

`Số 12 ngách 34 ngõ 95 Nguyễn Trãi, Hà Nội`

Đầu ra:

`Số nhà 12, Ngách 34, Ngõ 95, Đường Nguyễn Trãi, [đơn vị hành chính đã xác minh], Thành phố Hà Nội`

## A3. Địa chỉ văn phòng

Đầu vào:

`Văn phòng Vạn An, MJC Tower, lô 04-10A cụm tiểu thủ công nghiệp Hai Bà Trưng, Hoàng Mai`

Đầu ra:

Phải nhận diện riêng:
- Tên cơ sở: Văn phòng Vạn An.
- Tòa nhà: MJC Tower.
- Lô: 04-10A.
- Cụm công nghiệp: Cụm tiểu thủ công nghiệp Hai Bà Trưng.
- Đơn vị hành chính: cần xác minh và chuyển đổi sang hiện hành.

Không tự suy ra số nhà hoặc đường nếu chưa có dữ liệu.

## A4. Địa chỉ lịch sử

Đầu vào:

`Số 123, Đường Nguyễn Trãi, Quận Thanh Xuân, Thành phố Hà Nội`

Đầu ra:

`Số nhà 123, Đường Nguyễn Trãi, Phường [đơn vị hiện hành đã xác minh], Thành phố Hà Nội`

Dữ liệu lịch sử:

`Quận Thanh Xuân, Thành phố Hà Nội`

Phải được lưu riêng, không đưa vào chuỗi địa chỉ hành chính hiện hành.

---

# PHỤ LỤC B. CÁC QUY TẮC CỐT LÕI DÀNH CHO AI

AI khi thực hiện chuẩn hóa địa chỉ theo VADS 1.0 phải tuân thủ:

1. Luôn giữ nguyên địa chỉ gốc.
2. Luôn phân tích thành phần trước khi ghép chuỗi.
3. Luôn sử dụng tên đầy đủ khi đã xác định được viết tắt.
4. Luôn ghép địa chỉ theo thứ tự FIXED của VADS.
5. Luôn chuyển đơn vị hành chính cũ sang hiện hành khi có dữ liệu xác thực.
6. Không tự tạo số nhà, đường, phường, xã, tỉnh hoặc mã hành chính.
7. Không mặc định dấu `/` là dấu phân cấp ngõ/ngách.
8. Không nhầm mã tòa nhà, mã căn hộ, mã lô với số nhà.
9. Không tự đổi tên gọi địa phương.
10. Không xóa thông tin chưa xác định.
11. Không tự suy diễn tầng từ mã căn hộ.
12. Không nhầm tên tổ chức với tên địa chỉ.
13. Không coi khu đô thị hoặc khu công nghiệp là đơn vị hành chính.
14. Không đưa Quận/Huyện vào địa chỉ hành chính hiện hành.
15. Phải cảnh báo khi có mâu thuẫn.
16. Phải trả về cấu trúc dữ liệu theo schema VADS.
17. Phải phân biệt dữ liệu được xác minh và dữ liệu do AI suy luận.
18. Khi không đủ căn cứ, ưu tiên giữ nguyên dữ liệu thô thay vì đoán.

---

# KẾT THÚC

VADS 1.0 là nền tảng tiêu chuẩn hóa địa chỉ Việt Nam, hướng tới sử dụng thống nhất trong các hệ thống phần mềm, cơ sở dữ liệu, AI và dịch vụ định vị.

Mục tiêu quan trọng nhất:

**Một địa chỉ có thể được viết theo nhiều cách khác nhau, nhưng sau khi được xác minh và chuẩn hóa theo VADS, phải có cùng cấu trúc dữ liệu và cùng quy tắc hiển thị.**

**VADS 1.0 – Một tiêu chuẩn, một cấu trúc, một cách chuẩn hóa.**