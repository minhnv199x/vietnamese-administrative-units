# VADS – Phương án tái cấu trúc Java Rule Engine
**Phiên bản tài liệu:** 1.0  
**Mục đích:** Làm cơ sở giao việc cho AI Agent chỉnh sửa bộ chuẩn hóa địa chỉ tiếng Việt bằng Java.  
**Phạm vi:** Tái cấu trúc cách phân tích, phân loại và chuẩn hóa địa chỉ; không sử dụng AI/LLM trong runtime để suy luận địa chỉ.

---

## 1. Mục tiêu và định hướng

### 1.1. Vấn đề cốt lõi

Bộ chuẩn hóa hiện tại đang có xu hướng được cải tiến bằng cách bổ sung hoặc điều chỉnh rule sau mỗi lỗi được phát hiện. Cách làm này tạo ra rủi ro:

- Rule mới sửa đúng một nhóm địa chỉ nhưng làm sai nhóm khác.
- Các rule cùng tác động lên một đoạn text nhưng không có cơ chế giải quyết xung đột thống nhất.
- Một token có thể bị nhiều rule phân loại khác nhau.
- Rule nhận diện, rule tách chuỗi, rule loại bỏ nội dung và rule quyết định trạng thái có thể đang ảnh hưởng lẫn nhau.
- Khi kết quả sai, khó truy ngược rule nào đã tạo ra hoặc thay đổi component.
- Chỉ nhìn số lượng `NORMALIZED` hoặc số warning giảm không đủ kết luận chất lượng tăng.

Ví dụ điển hình:

| Input | Cách xử lý cũ | Thay đổi mới | Vấn đề |
|---|---|---|---|
| `TÒA N07 B2 KĐT DICH VỌNG` | `Tòa N07 B2, Khu đô thị Dich Vọng` | `Tòa N07, Tòa B2, Khu đô thị Dich Vọng` | Tách một mã ghép thành hai tòa |
| `TÒA N01 T2 KHU NGOẠI GIAO ĐOÀN` | `Tòa N01 T2, Khu Ngoại Giao Đoàn` | `Tòa N01, Tòa T2, Khu Ngoại Giao Đoàn` | Tách sai mã tòa ghép |
| `TÒA CT3 X2 ĐẠI KIM...` | `Tòa CT3 X2 Đại Kim...` | `Tòa CT3, Tòa X2...` | Tách sai cấu trúc tên/mã tòa |
| `(THẨM MỸ LINH VÂN) TAM TẦNG, QUANG CHÂU, NẾCH...` | `TAM TẦNG, NẾCH` | `Tam Tầng, Tòa Nếch` | Từ chưa xác định bị ép thành BUILDING |
| `TÒA T3, P3406 THĂNG LONG CAPITAL, AN KHÁNH, HOÀI` | Kết quả PARTIALLY_NORMALIZED | `Căn hộ 3406, Tòa T3, Hoài, Thăng Long Capital` – NORMALIZED | Nâng trạng thái nhưng `Hoài` chưa được xác định chắc chắn |
| `NHÀ CT1 A, P 811, ĐƠN NGUYÊN 2 ĐÔ THỊ ĐỊNH CÔNG...` | Tách `CT1` và `A`, phân loại `Đô Thị Định Công` sai | Gộp `Nhà CT1 A`, nhưng vẫn còn loại component chưa rõ | Có cải thiện nhưng chưa giải quyết toàn bộ |

### 1.2. Mục tiêu kiến trúc mới

Không đặt mục tiêu một bộ rule phải đoán đúng mọi chuỗi địa chỉ. Mục tiêu là:

1. Chuẩn hóa chính xác những thành phần có đủ bằng chứng.
2. Bảo toàn toàn bộ thông tin đầu vào có ý nghĩa, kể cả khi chưa phân loại được.
3. Không tự suy diễn hoặc ép một đoạn text vào component không đủ căn cứ.
4. Không để một rule cục bộ ghi đè kết quả chắc chắn của rule khác.
5. Phát hiện và ghi nhận xung đột thay vì âm thầm chọn một cách hiểu.
6. Đảm bảo mỗi thay đổi đều có thể đo lường tác động tốt lên và regression trên toàn bộ bộ dữ liệu hồi quy.
7. Tách chất lượng chuẩn hóa khỏi trạng thái xử lý kỹ thuật/API.

### 1.3. Không phải mục tiêu

- Không viết lại toàn bộ hệ thống ngay từ đầu.
- Không xóa bỏ tất cả rule hiện có.
- Không bổ sung ngoại lệ theo từng địa chỉ đơn lẻ.
- Không ép 100% địa chỉ phải có đầy đủ component.
- Không coi `NORMALIZED` tăng là bằng chứng duy nhất cho thấy chất lượng tốt hơn.
- Không dùng tên địa danh hoặc dữ liệu bên ngoài để tự suy đoán nếu chưa có nguồn dữ liệu/danh mục được cấu hình rõ ràng.

---

## 2. Đánh giá hiện trạng qua hai lần chạy 20.000 địa chỉ

### 2.1. Cơ sở so sánh

Đã so sánh `results(1).csv` và `results(2).csv`:

- Cả hai file có 20.000 dòng, 11 cột.
- Cột `row` và `detail` giống nhau giữa hai file; có thể so sánh cùng một input.
- Cả hai có 19.888 HTTP 200 và 112 HTTP 400.
- 562 dòng thay đổi `normalizedDetail`.
- 19 dòng thay đổi `status`.

### 2.2. Thống kê trạng thái

| Chỉ tiêu | Lần chạy cũ | Lần chạy mới | Chênh lệch |
|---|---:|---:|---:|
| HTTP 200 | 19.888 | 19.888 | 0 |
| HTTP 400 | 112 | 112 | 0 |
| NORMALIZED | 16.564 | 16.581 | +17 |
| PARTIALLY_NORMALIZED | 2.462 | 2.448 | -14 |
| UNRESOLVED | 862 | 859 | -3 |
| Dòng thay đổi normalizedDetail | – | 562 | – |
| Dòng thay đổi status | – | 19 | – |

Diễn giải:

- Độ ổn định API không thay đổi.
- Số `NORMALIZED` tăng 17, nhưng 562 địa chỉ đã thay đổi nội dung.
- Không thể kết luận chất lượng tăng chỉ từ việc `NORMALIZED` tăng.
- Cần xem từng thay đổi là correction hay regression.

### 2.3. Những gì phiên bản mới đã làm tốt – cần giữ lại

| Trường hợp | Kết quả cũ | Kết quả mới | Đánh giá |
|---|---|---|---|
| Row 16: `1301 TÒA 101 USILK VĂN KHÊ` | `Số nhà 1301, Tòa 101 Usilk Văn Khê` | `Căn hộ 1301, Tòa 101, Usilk Văn Khê` | Sửa đúng HOUSE_NUMBER thành UNIT/Căn hộ |
| Row 81: `P2412 TẠI TÒA T5...` | Có thêm `Tòa Tại` | Bỏ `Tòa Tại`, giữ `Căn hộ 2412, Tòa T5...` | Sửa đúng việc nhận nhầm từ nối `Tại` |
| Row 115: `NHÀ CT1 A, P 811...` | Tách `Nhà CT1` và `A`, phân loại `Đô Thị Định Công` thành Tòa | Gộp `Nhà CT1 A` | Cải thiện ranh giới tên nhà; vẫn cần xử lý phần chưa rõ |
| Nhóm FLOOR/FLAT | `7 FLOOR`, `708 FLAT` từng bị nhận thành số nhà | Đã có trường hợp nhận thành `Tầng 7`, `Căn hộ 708` | Cải thiện nhận diện từ khóa tiếng Anh |
| `BUILDING_UNVERIFIED` | 336 bản ghi | 251 bản ghi | Giảm 85 bản ghi có warning này |
| `COMPONENT_TYPE_UNRESOLVED` | 3.108 bản ghi | 3.093 bản ghi | Giảm ròng 15 |
| `DUPLICATE_COMPONENT` | 1.867 bản ghi | 1.837 bản ghi | Giảm ròng 30; cần xem cả phát sinh mới |

Các cải thiện trên không nên bị mất khi tái cấu trúc. Agent phải tạo test bảo vệ chúng trước khi thay đổi code.

### 2.4. Những gì chưa tốt hoặc chưa được giải quyết

Warning dưới đây là số bản ghi có warning tương ứng (không phải tổng số lần lặp warning trong chuỗi):

| Warning | Cũ | Mới | Thay đổi |
|---|---:|---:|---:|
| PARENTHETICAL_NOTE_REMOVED | 1.080 | 1.080 | Không đổi |
| SLASH_STRUCTURE_UNRESOLVED | 1.910 | 1.910 | Không đổi |
| ADMIN_INPUT_CONFLICT | 310 | 310 | Không đổi |
| ADMIN_MAPPING_UNRESOLVED | 104 | 104 | Không đổi |
| HOUSE_NUMBER_AMBIGUOUS | 61 | 61 | Không đổi |
| FULL_ADDRESS_MISMATCH | 2 | 2 | Không đổi |
| DETAIL_ADDRESS_EMPTY | 146 | 146 | Không đổi |
| STREET_UNVERIFIED | 9.449 | 9.516 | Tăng 67 |
| DUPLICATE_COMPONENT | 1.867 | 1.837 | Giảm ròng 30 |
| BUILDING_UNVERIFIED | 336 | 251 | Giảm 85 |

Chuyển dịch warning chi tiết:

- `DUPLICATE_COMPONENT`: 64 bản ghi hết warning, nhưng 34 bản ghi mới phát sinh warning.
- `STREET_UNVERIFIED`: 2 bản ghi hết warning, 69 bản ghi mới phát sinh.
- `BUILDING_UNVERIFIED`: 87 bản ghi hết warning, 2 bản ghi mới phát sinh.
- `COMPONENT_TYPE_UNRESOLVED`: 15 bản ghi hết warning, không có bản ghi mới phát sinh theo thống kê so sánh này.
- `PARENTHETICAL_NOTE_REMOVED`: không có bản ghi nào hết warning hoặc mới phát sinh; vẫn còn 1.080 bản ghi.

Điều này minh họa vì sao phải đo cả số lỗi được sửa và số lỗi mới phát sinh, không chỉ xem chênh lệch ròng.

### 2.5. Các lỗi P0 đã biết

#### P0-A – Phân loại sai UNIT / ROOM / FLOOR / HOUSE_NUMBER / BUILDING

Ví dụ:

- `1301 TÒA 101 USILK VĂN KHÊ`: bản cũ nhận `1301` là số nhà, bản mới đã sửa thành căn hộ.
- `P2412 TẠI TÒA T5...`: bản cũ tạo `Tòa Tại`, bản mới đã loại bỏ.
- `TÒA N07 B2 KĐT DICH VỌNG`: bản cũ giữ `Tòa N07 B2`; bản mới tách thành `Tòa N07` và `Tòa B2`.
- `TÒA N01 T2 KHU NGOẠI GIAO ĐOÀN`: bản cũ giữ `Tòa N01 T2`; bản mới tách thành hai Tòa.
- `TÒA CT3 X2 ĐẠI KIM...`: bản mới tách `CT3` và `X2` thành hai Tòa.
- `... 7 FLOOR, 708 FLAT`: cần phân biệt `FLOOR` là tầng, `FLAT` là căn hộ; không nhận cả hai thành số nhà.
- `NHÀ CT1 A, P 811, ĐƠN NGUYÊN 2 ĐÔ THỊ ĐỊNH CÔNG`: cần bảo toàn tên ghép `CT1 A`; không tự biến `Đô thị Định Công` thành Tòa.

#### P0-B – Mất thông tin trong ngoặc

Các trường hợp vẫn còn warning `PARENTHETICAL_NOTE_REMOVED`:

| Input | Output hiện tại | Nội dung có nguy cơ bị mất |
|---|---|---|
| `81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)` | `Số nhà 81, Đỗ Cao Mại` | Địa chỉ thay thế/lối tiếp cận |
| `PACIFIC PLACE 83B LÝ THƯỜNG KIỆT (SẢNH 33 PHAN BỘI CHÂU)` | `Số nhà 83B, Lý Thường Kiệt, Pacific Place` | Sảnh/lối vào tại Phan Bội Châu |
| `26 NGÕ 349 (MỚI) MINH KHAI CŨ (379 CŨ)` | `Số nhà 26, Ngõ 349, Minh Khai Cũ` | Số nhà cũ 379 và thông tin mới/cũ |

Không được mặc định nội dung trong ngoặc là ghi chú có thể xóa. Phải phân loại thành:
- Địa chỉ cũ/địa chỉ thay thế.
- Lối vào, sảnh, cổng hoặc điểm tiếp cận.
- Tên gọi khác/alias.
- Ghi chú thực sự không thuộc địa chỉ.
- Chưa xác định.

Nếu chưa xác định, giữ nguyên nội dung và đánh dấu chưa phân loại.

#### P0-C – Cấu trúc số có dấu `/`

Ví dụ:

- `SỐ 18 NGÕ 84/24 PHỐ NGỌC KHÁNH`
- `SN 55, NGÕ 1/62/23 PHỐ BÙI XƯƠNG TRẠCH`
- `30/83/4 ĐƯỜNG AN PHÚ ĐÔNG 12`
- `SỐ 60 NGÕ 466/67 NGÔ GIA TỰ...`
- `NGÁCH 27/24 NGÕ THỔ QUAN`

Điểm đang làm đúng: nhiều trường hợp vẫn giữ nguyên token như `84/24`, `1/62/23`, `30/83/4`, không chia chuỗi số một cách tùy tiện.

Điểm chưa đạt: 1.910 bản ghi còn `SLASH_STRUCTURE_UNRESOLVED`.

Nguyên tắc mới: giữ nguyên chuỗi số và gắn với marker có căn cứ như `Số nhà`, `Ngõ`, `Ngách`, `Hẻm`, `Kiệt`. Chỉ tách khi có đủ bằng chứng về ranh giới. Không split `/` một cách toàn cục.

#### P0-D – Xung đột hành chính

- 310 bản ghi có `ADMIN_INPUT_CONFLICT`.
- 104 bản ghi có `ADMIN_MAPPING_UNRESOLVED`.
- Có 221 bản ghi `NORMALIZED` chứa `ADMIN_INPUT_CONFLICT` trong kết quả mới.

Ví dụ cần giữ làm regression test:
- `THÔN NHA XUYÊN XÃ BẮC THÁI NINH, TỈNH HƯNG YÊN`.
- `P412 TÒA 17T10 NGUYỄN THỊ ĐỊNH, PHƯỜNG YÊN HÒA` với wardCode trỏ tới phường hiện hành khác tên cũ.

Cần phân biệt:
- Địa chỉ cũ được ánh xạ hợp lệ sang đơn vị hành chính mới.
- Input text mâu thuẫn với wardCode/provinceCode.
- Không tìm được mapping đủ tin cậy.

Không được gộp cả ba vào một loại warning. Nếu wardCode là nguồn có thẩm quyền theo contract, phải lưu lại tên hành chính cũ và mapping đã áp dụng; nếu có xung đột chưa giải quyết, không được đánh dấu kết quả sạch.

#### P0-E – Mất nội dung địa chỉ hoặc phân loại sai thành phần

Trong kết quả mới:
- 146 bản ghi HTTP 200 có `DETAIL_ADDRESS_EMPTY`.
- 2 bản ghi có `FULL_ADDRESS_MISMATCH`.

Ví dụ:
- Row 1123: `84 TỔ 3 ẤP LỘ 25 - XÃ DẦU GIÂY` → `Số nhà 84, Tổ 3, Ấp Lộ 25 - Xã, GIÂY`.
- Row 10648: `ẤP 3 KHU PHỐ LỘ 25 PHƯỜNG DẦU GIÂY TP ĐỒNG NAI` → `Khu phố Lộ 25 Phường, GIÂY, Ấp 3`.

Không nên vá riêng từ `Dầu Giây`. Cần sửa cách xác định boundary giữa cụm tên riêng địa danh và marker hành chính.

146 trường hợp `DETAIL_ADDRESS_EMPTY` phải được phân loại thêm:
- Input thực sự chỉ có thông tin hành chính.
- Input có địa chỉ chi tiết nhưng bị loại bỏ nhầm.
- Input chỉ có landmark/tên cơ sở.
- Input không đủ dữ liệu.
Không kết luận tất cả 146 trường hợp đều là lỗi mất dữ liệu nếu chưa xem từng input.

---

## 3. Nguyên tắc thiết kế bất biến (Invariants)

Các nguyên tắc dưới đây có mức ưu tiên cao hơn mọi rule nhận diện cụ thể. Rule không được phép vi phạm các invariant này.

### INV-01 – Raw input bất biến

- Lưu nguyên văn input trước mọi bước xử lý.
- Không ghi đè raw input bằng chuỗi đã trim, sửa dấu, bỏ ngoặc hoặc chuẩn hóa.
- Mọi kết quả phải truy ngược được về raw input.

### INV-02 – Không làm mất thông tin có ý nghĩa

- Mỗi đoạn text/token đầu vào phải được theo dõi.
- Nếu token được đưa vào component, ghi nhận component đó.
- Nếu token được xác định là thông tin thừa và loại bỏ, phải có lý do và loại bỏ được audit.
- Nếu chưa biết phân loại, giữ nguyên token trong vùng chưa phân loại.
- Không được âm thầm bỏ token.

### INV-03 – Không ép phân loại khi thiếu bằng chứng

- Một đoạn text có thể có nhiều candidate.
- Nếu các candidate không thể phân biệt bằng rule có căn cứ, giữ trạng thái chưa xác định.
- Không mặc định chuỗi sau từ `TÒA` luôn là một BUILDING độc lập.
- Không mặc định số đứng trước từ `TÒA` là HOUSE_NUMBER hoặc UNIT.
- Không mặc định một từ viết hoa là STREET/BUILDING.

### INV-04 – Không tự chia mã ghép

- Bảo toàn các cụm như `N07 B2`, `N01 T2`, `CT3 X2` khi chưa đủ căn cứ tách.
- Rule nhận diện mã tòa đơn không được tự động áp dụng cho mọi token số/chữ đứng cạnh nhau.
- Việc tách một cụm thành nhiều component phải có bằng chứng ranh giới.

### INV-05 – Không split dấu `/` một cách mù quáng

- Dấu `/` có thể thuộc số nhà, ngõ, ngách hoặc cấu trúc địa chỉ lồng nhau.
- Giữ nguyên token gốc.
- Chỉ diễn giải cấu trúc khi có marker/ngữ cảnh đủ mạnh.
- Không làm mất thứ tự và số lượng phần tử trong token.

### INV-06 – Không mặc định xóa nội dung trong ngoặc

- Ngoặc là một vùng nội dung cần được phân tích riêng.
- Chỉ xóa khi xác định rõ là noise theo danh sách/điều kiện được phê duyệt.
- Địa chỉ cũ, địa chỉ thay thế, lối vào, sảnh, cổng, alias phải được giữ.
- Nếu chưa phân loại được, giữ nguyên và đánh dấu.

### INV-07 – Không để rule cục bộ ghi đè kết quả chắc chắn

- Rule không trực tiếp mutate một chuỗi kết quả chung.
- Rule đưa ra candidate/span/annotation.
- Resolver quyết định candidate được chấp nhận.
- Candidate bị loại phải có lý do.
- Không dùng thứ tự chạy rule như một cơ chế ưu tiên ngầm.

### INV-08 – Không tự suy diễn thông tin không có trong input hoặc nguồn dữ liệu được ủy quyền

- Không tự tạo số nhà, tên đường, tòa nhà, phường/xã.
- Không tự điền cấp hành chính bị thiếu.
- Mapping địa giới chỉ thực hiện qua danh mục có phiên bản và nguồn rõ ràng.
- Phải phân biệt `recognized` (nhận diện được chuỗi) với `verified` (đã xác minh qua nguồn).

### INV-09 – Không cấp NORMALIZED khi còn lỗi nghiêm trọng

- Có lỗi mất dữ liệu, FULL_ADDRESS_MISMATCH, xung đột hành chính chưa giải quyết hoặc component cốt lõi bị phân loại sai thì không được NORMALIZED sạch.
- Warning về xác minh nguồn như STREET_UNVERIFIED không nhất thiết là lỗi cấu trúc; phải phân biệt severity.
- Trạng thái phải được tính từ kết quả validation cuối, không được quyết định chỉ vì pipeline đã chạy hết.

### INV-10 – Mọi quyết định phải giải thích và truy vết được

Mỗi component/candidate cần có:
- Span/token nguồn trong raw input.
- Candidate type.
- Rule ID tạo candidate.
- Evidence/matched pattern.
- Confidence/priority nếu hệ thống đang dùng.
- Resolver decision: ACCEPTED / REJECTED / UNRESOLVED.
- Lý do quyết định.
- Các candidate xung đột nếu có.

---

## 4. Kiến trúc xử lý đề xuất

Không yêu cầu Agent viết lại toàn bộ ngay. Trước tiên khảo sát code hiện tại, ánh xạ các class/rule vào kiến trúc mục tiêu, sau đó refactor từng bước.

### 4.1. Pipeline tổng thể

```text
RawAddress (immutable)
        |
        v
Input Validation
        |
        v
Tokenizer / Span Builder
        |
        v
Candidate Extractors (independent rules)
        |
        v
Candidate Registry
        |
        v
Context & Constraint Resolver
        |
        v
Accepted Components + Unresolved Spans
        |
        v
Normalizer / Formatter
        |
        v
Information Preservation Validator
        |
        v
Address Consistency Validator
        |
        v
Status Evaluator
        |
        v
Normalization Result + Audit Trace
```

### 4.2. RawAddress / Input Validation

- Giữ nguyên raw text.
- Chuẩn hóa kỹ thuật ở bản copy phục vụ matching (ví dụ uppercase, chuẩn hóa whitespace) nhưng phải giữ offset/span map về raw text.
- Validate wardCode/provinceCode trước khi chạy parser.
- `wardCode = NULL` hoặc không tồn tại trong danh mục phải trả lỗi input rõ ràng, không tính là lỗi parser.

Dữ liệu kiểm thử hiện có: 112 HTTP 400 đều liên quan `wardCode = NULL` và lỗi `wardCode không tồn tại trong danh mục hiện hành: NULL`. Cần xử lý ở input validation.

### 4.3. Tokenizer / Span Builder

Tokenizer không quyết định component cuối cùng. Nhiệm vụ:
- Tách token và cụm token.
- Giữ dấu câu, ngoặc, slash, dấu gạch nối và vị trí ban đầu.
- Tạo span theo ký tự hoặc token index.
- Không tách các cụm có thể là tên/mã ghép chỉ vì gặp khoảng trắng.
- Có thể tạo nhiều cách phân đoạn candidate; không xóa dữ liệu gốc.

Ví dụ `N07 B2` có thể có candidate span toàn cụm và candidate con, nhưng chưa được quyết định thành hai tòa ở bước tokenizer.

### 4.4. Candidate Extractors

Tổ chức extractor độc lập theo nhóm, ví dụ:
- `UnitCandidateExtractor`
- `RoomCandidateExtractor`
- `FloorCandidateExtractor`
- `BuildingCandidateExtractor`
- `HouseNumberCandidateExtractor`
- `AlleyCandidateExtractor`
- `StreetCandidateExtractor`
- `UrbanAreaCandidateExtractor`
- `AdministrativeCandidateExtractor`
- `OrganizationCandidateExtractor`
- `FacilityCandidateExtractor`
- `DepartmentCandidateExtractor`
- `LandmarkCandidateExtractor`
- `AccessInformationCandidateExtractor`
- `ParentheticalCandidateExtractor`

Mỗi extractor:
- Đọc token/span.
- Đề xuất 0..n candidate.
- Không sửa raw input.
- Không xóa candidate của extractor khác.
- Không trực tiếp tạo normalizedDetail cuối.
- Phải có Rule ID ổn định và test riêng.

Candidate đề xuất có thể gồm:

```java
class ComponentCandidate {
    String candidateId;
    ComponentType type;
    String rawText;
    int startOffset;
    int endOffset;
    String ruleId;
    EvidenceType evidenceType;
    int priority;
    CandidateStatus status;
    String reason;
}
```

Đây là cấu trúc tham khảo; Agent phải điều chỉnh theo coding convention và model hiện tại, không tạo class trùng lặp nếu dự án đã có cấu trúc tương đương.

### 4.5. Candidate Registry

- Thu thập candidate từ tất cả extractor.
- Lưu candidate trùng span, candidate lồng nhau và candidate xung đột.
- Không loại candidate chỉ vì cùng type.
- Phân biệt duplicate thực sự với quan hệ cha-con hoặc nhiều cấp cùng loại.

Ví dụ:
- `Tòa N07 B2`: candidate toàn cụm BUILDING có thể cạnh tranh với candidate `N07` và `B2`.
- `Nhà CT1 A`: candidate toàn cụm BUILDING/HOUSE_NAME phải được giữ, không tự tách `A` thành component riêng.
- `Tầng 1, Tòa A2`: hai component khác loại, không phải duplicate.

### 4.6. Context & Constraint Resolver

Resolver là nơi duy nhất chọn candidate được chấp nhận.

Thứ tự đánh giá đề xuất:

1. Hard constraints/invariants.
2. Explicit labels (ví dụ `Căn hộ`, `Phòng`, `Tầng`, `Ngõ`, `Ngách`, `Số nhà`).
3. Cấu trúc cú pháp và quan hệ giữa các span.
4. Context lân cận.
5. Danh mục/lookup nội bộ được cho phép.
6. Soft rules và fallback.
7. Nếu vẫn mơ hồ: UNRESOLVED_COMPONENT, giữ nguyên raw span.

Không sử dụng một điểm số đơn độc để cho phép candidate vi phạm hard constraint. Nếu có scoring, scoring chỉ dùng trong nhóm candidate hợp lệ và phải có ngưỡng/độ chênh rõ ràng.

Resolver phải trả:
- Candidate được chấp nhận.
- Candidate bị từ chối và lý do.
- Span chưa phân loại.
- Conflict cần xử lý.
- Rule ID/evidence đã quyết định.

### 4.7. Normalizer / Formatter

Chỉ nhận các component đã được resolver chấp nhận cùng các unresolved span.

- Áp dụng thứ tự component VADS đã thống nhất.
- Chuẩn hóa viết tắt theo nguyên tắc đã thống nhất: viết đầy đủ khi có ánh xạ chắc chắn.
- Chuyển đổi địa chỉ hành chính cũ theo danh mục có thẩm quyền.
- Không tự thêm component không có trong dữ liệu.
- Không loại bỏ unresolved span.
- Không tự ghép các span khác nhau nếu chưa có quyết định resolver.

Nếu schema hiện tại chưa có trường cho unresolved span, cần đề xuất mở rộng tương thích ngược thay vì bỏ dữ liệu.

### 4.8. Preservation Validator

Đây là lớp bắt buộc mới.

Mục tiêu: phát hiện token/span có ý nghĩa trong input nhưng không được giải thích trong output.

Cần kiểm tra:
- Span đã được gán component.
- Span được lưu dưới dạng unresolved.
- Span được loại bỏ có reason code được phép.
- Nội dung trong ngoặc được bảo toàn hoặc có phân loại rõ.
- Các số, mã, tên riêng và dấu `/` không bị mất.
- Không có text tự sinh không truy được về input hoặc nguồn dữ liệu được ủy quyền.

Không dùng so sánh chuỗi đơn giản giữa raw và normalized vì thứ tự, viết hoa, viết tắt và dấu câu có thể thay đổi hợp lệ. Cần dựa trên token/span provenance và danh sách phép biến đổi được phép.

### 4.9. Address Consistency Validator

Kiểm tra:
- Một span không bị gán hai component loại trừ nhau, trừ khi có quan hệ được định nghĩa.
- Component cha-con không bị báo duplicate sai.
- Unit/Room/Floor/Building/HouseNumber không mâu thuẫn.
- Tên hành chính không bị cắt thành các mảnh vô nghĩa.
- `normalizedDetail` không rỗng nếu input có thông tin chi tiết có ý nghĩa.
- Kết quả không chứa component chỉ được tạo ra từ từ nối/noise, ví dụ `Tòa Tại`.
- Các conflict hành chính được giữ lại và phân loại đúng.

### 4.10. Status Evaluator

Trạng thái phải được tính sau tất cả validator.

Đề xuất:

| Status | Điều kiện |
|---|---|
| NORMALIZED | Các component cốt lõi được xác định; không có lỗi nghiêm trọng; không có unresolved span quan trọng |
| NORMALIZED_WITH_WARNINGS | Cấu trúc đã chuẩn hóa; chỉ còn cảnh báo không ảnh hưởng tính đúng của cấu trúc, ví dụ chưa xác minh nguồn đường |
| PARTIALLY_NORMALIZED | Có phần chuẩn hóa được nhưng còn component quan trọng chưa xác định hoặc conflict chưa giải quyết |
| UNRESOLVED | Không thể tạo ra cấu trúc chi tiết đáng tin cậy |
| INVALID_INPUT | Input/field bắt buộc không hợp lệ, ví dụ wardCode không tồn tại |

Nếu API hiện tại chỉ hỗ trợ bốn status, Agent phải đề xuất phương án tương thích, không tự ý đổi contract. Có thể giữ status cũ và bổ sung quality/severity fields.

Không được:
- Nâng PARTIALLY_NORMALIZED thành NORMALIZED chỉ vì số component đã tăng.
- Coi STREET_UNVERIFIED là lỗi cấu trúc nếu chỉ có nghĩa là chưa có nguồn xác minh.
- Coi ADMIN_INPUT_CONFLICT là warning vô hại.
- Coi mọi `COMPONENT_TYPE_UNRESOLVED` có mức độ nghiêm trọng giống nhau.

---

## 5. Mô hình dữ liệu và audit đề xuất

### 5.1. Component type

Giữ các type hiện tại nếu đã có, đồng thời xem xét hỗ trợ rõ:
- UNIT
- ROOM
- FLOOR
- BUILDING
- HOUSE_NUMBER
- ALLEY
- LANE
- HAMLET / RESIDENTIAL_GROUP (theo taxonomy hiện tại)
- STREET
- URBAN_AREA
- WARD / COMMUNE
- DISTRICT (nếu còn trong mô hình địa chỉ hiện hành)
- PROVINCE / CITY
- ORGANIZATION
- FACILITY
- DEPARTMENT
- LANDMARK
- ACCESS_INFORMATION
- ALIAS / FORMER_ADDRESS
- UNRESOLVED

Không tự thêm type vào API nếu chưa đánh giá tương thích. Có thể dùng `UNRESOLVED_SPAN` riêng thay vì coi nó là một component địa chỉ.

### 5.2. Provenance

Mỗi component cần có nguồn gốc:
- raw span.
- normalized value.
- component type.
- rule ID.
- evidence.
- resolver decision.
- transformation applied.
- validation result.

### 5.3. Removed content ledger

Nếu có nội dung bị loại:
- raw span.
- nội dung.
- reason code.
- rule ID.
- có được phép loại hay không.
- người/phiên bản rule phê duyệt (nếu có workflow review).

Không cho phép xóa text mà không ghi nhận.

---

## 6. Chiến lược xử lý các nhóm lỗi cụ thể

### 6.1. UNIT / ROOM / FLOOR / HOUSE_NUMBER

- Ưu tiên explicit label.
- `P` có thể là viết tắt của Phòng hoặc cách ghi căn hộ tùy convention/dữ liệu; không được áp dụng một nghĩa toàn cục khi thiếu ngữ cảnh.
- `FLAT` → UNIT/Căn hộ khi dùng như nhãn loại.
- `FLOOR` → FLOOR/Tầng khi dùng như nhãn loại.
- Số đứng cạnh `TÒA` không tự động là HOUSE_NUMBER.
- Không suy luận `1301` là căn hộ chỉ dựa vào việc phía sau có từ `TÒA`; phải dựa trên rule có bằng chứng được kiểm thử.
- Nếu không đủ bằng chứng, giữ nguyên token và unresolved.

### 6.2. Mã tòa ghép

Các regression test bắt buộc:
- `TÒA N07 B2 KĐT DỊCH VỌNG`
- `TÒA N01 T2 KHU NGOẠI GIAO ĐOÀN`
- `TÒA CT3 X2 ĐẠI KIM`
- `NHÀ CT1 A, P 811, ĐƠN NGUYÊN 2 ĐÔ THỊ ĐỊNH CÔNG`

Yêu cầu:
- Không tách các mã ghép nếu chưa có rule xác định ranh giới.
- Không dùng rule “mỗi token sau TÒA là một tòa”.
- Cho phép một BUILDING component có tên/mã gồm nhiều token.
- Nếu dữ liệu danh mục building xác nhận riêng từng mã, chỉ dùng khi có nguồn và phạm vi áp dụng rõ ràng.

### 6.3. Nội dung trong ngoặc

Các regression test bắt buộc:
- `81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)`
- `PACIFIC PLACE 83B LÝ THƯỜNG KIỆT (SẢNH 33 PHAN BỘI CHÂU)`
- `26 NGÕ 349 (MỚI) MINH KHAI CŨ (379 CŨ)`

Yêu cầu:
- Không xóa toàn bộ ngoặc theo một regex tổng quát.
- Parse nội dung trong ngoặc thành candidate riêng.
- Phân biệt alternate address, former address, access information, alias và noise.
- Nếu không rõ, lưu nguyên văn ở `unresolved/additionalInformation`.

### 6.4. Slash structure

Regression test:
- `SỐ 18 NGÕ 84/24 PHỐ NGỌC KHÁNH`
- `SN 55, NGÕ 1/62/23 PHỐ BÙI XƯƠNG TRẠCH`
- `30/83/4 ĐƯỜNG AN PHÚ ĐÔNG 12`
- `SỐ 60 NGÕ 466/67 NGÔ GIA TỰ`
- `PHÒNG 104, NHÀ A2 TẬP THỂ BƯU ĐIỆN, NGÁCH 27/24 NGÕ THỔ QUAN`

Yêu cầu:
- Giữ token số gốc.
- Marker xác định phạm vi cho token.
- Không split `/` nếu không có grammar cụ thể.
- Cảnh báo unresolved không đồng nghĩa với dữ liệu sai; cần thể hiện đúng mức độ.

### 6.5. Administrative boundary và tên riêng

Regression test:
- `84 TỔ 3 ẤP LỘ 25 - XÃ DẦU GIÂY`
- `ẤP 3 KHU PHỐ LỘ 25 PHƯỜNG DẦU GIÂY TP ĐỒNG NAI`

Yêu cầu:
- Không cắt `Dầu Giây` thành `Xã` + `Giây`.
- Không mặc định mọi từ đứng sau marker là một component riêng.
- Administrative parser phải nhận diện cụm tên đầy đủ theo danh mục/grammar, không chỉ tách token đơn.
- Phân biệt tên địa danh có chứa từ giống marker hành chính với marker thực sự.

### 6.6. Tên tổ chức/cơ sở và thông tin tiếp cận

Các trường hợp:
- `TRUNG TÂM DƯỠNG LÃO TÂM AN, VINHOME OCEAN PARK 2, NGHĨA TRỤ, HƯNG YÊN`
- `TRUNG TÂM HÔ HẤP BV BẠCH MAI TẦNG 17 P1710`
- `NGÁCH CUỐI CÙNG CỦA NGÕ 6 ĐÔNG NGẠC`
- `CUỐI NGÁCH 23 NGÕ 128 ĐƯỜNG 422 TÂN LẬP`

Yêu cầu:
- Không ép `Trung tâm`, `Bệnh viện`, `Khoa/Phòng`, `Cổng`, `Sảnh`, `Cuối ngõ`, `Đối diện`, `Gần` vào STREET/BUILDING nếu chưa có type phù hợp.
- Bổ sung hoặc ánh xạ type ORGANIZATION, FACILITY, DEPARTMENT, ACCESS_INFORMATION, LANDMARK.
- Giữ thông tin chỉ dẫn tiếp cận như `cuối ngõ`, `đối diện`, `gần`, `cổng`, `sảnh`.

---

## 7. Regression test và kiểm soát thay đổi

### 7.1. Bộ dữ liệu cố định

Dùng 20.000 input hiện có làm baseline. Không sửa input gốc.

Tạo thêm bộ test có expected output được con người xác nhận:
- Tất cả ví dụ P0 trong tài liệu.
- Các ví dụ đã xử lý đúng ở phiên bản mới.
- Các trường hợp vừa được sửa nhưng có nguy cơ regression.
- Các trường hợp đại diện cho mỗi component type.
- Các trường hợp mơ hồ có expected behavior là giữ nguyên/unresolved.

Không tự coi output của phiên bản cũ hoặc mới là ground truth. Expected output phải được xác nhận.

### 7.2. Phân loại kết quả sau mỗi lần chạy

Mỗi input so sánh baseline và candidate version theo bốn nhóm:

1. **Correction:** Trước sai, sau đúng theo expected output.
2. **Regression:** Trước đúng, sau sai.
3. **Unchanged:** Không thay đổi.
4. **Changed but unverified:** Có thay đổi nhưng chưa có expected output để kết luận đúng/sai.

Không gộp `changed` thành `improved`.

### 7.3. Báo cáo bắt buộc

Mỗi lần chạy phải xuất:
- Tổng số input.
- API/input validation failures.
- Số status theo loại.
- Số normalizedDetail thay đổi.
- Số status thay đổi.
- Correction count.
- Regression count.
- Changed but unverified count.
- Warning added/cleared theo unique records.
- Chi tiết từng regression: row, raw input, old output, new output, old/new warnings, component types, rule trace.

### 7.4. Gate trước khi merge

Không merge nếu:
- Có regression trên test case đã được xác nhận đúng mà chưa được giải thích và phê duyệt.
- Có token có ý nghĩa bị mất.
- Có text tự sinh không có nguồn.
- Có hard invariant bị vi phạm.
- Có lỗi FULL_ADDRESS_MISMATCH mới.
- Có trạng thái NORMALIZED trong khi validator phát hiện lỗi nghiêm trọng.

Đối với 20.000 dòng chưa có expected output đầy đủ, mọi thay đổi phải được review theo nhóm affected rows; không được tuyên bố regression bằng 0 chỉ vì không có test assertion.

---

## 8. KPI chất lượng đề xuất

Đây là mục tiêu thiết kế cần hiệu chỉnh sau khi có ground truth; không phải số liệu chất lượng hiện tại.

| KPI | Mục tiêu |
|---|---:|
| Bảo toàn thông tin có ý nghĩa | 100% trên tập kiểm thử đã xác nhận |
| Tự ý thêm thông tin không có nguồn | 0 |
| Mất token không có audit/reason | 0 |
| Regression trên test case đã xác nhận | 0 |
| FULL_ADDRESS_MISMATCH trên test chuẩn | 0 |
| Phát hiện xung đột hành chính trên test chuẩn | 100% |
| Phân loại đúng component khi có bằng chứng rõ | ≥99% |
| Tỷ lệ tự động NORMALIZED | Tối ưu dần, không ép đạt 100% |

Không sử dụng tỷ lệ NORMALIZED làm KPI độc lập. Tăng tỷ lệ này bằng cách hạ tiêu chuẩn hoặc ép phân loại là không được chấp nhận.

---

## 9. Kế hoạch triển khai cho AI Agent

### Giai đoạn 0 – Khảo sát, không sửa code

Agent phải:
1. Đọc toàn bộ module Java chuẩn hóa địa chỉ.
2. Liệt kê các class, service, regex, rule và thứ tự thực thi hiện tại.
3. Xác định chỗ nào mutate chuỗi, xóa token, phân loại component và quyết định status.
4. Vẽ luồng xử lý hiện tại.
5. Mapping từng rule hiện tại vào nhóm chức năng.
6. Chỉ ra các rule chồng lấn/xung đột.
7. Đề xuất kế hoạch refactor nhỏ nhất.

**Deliverable:** `VADS_Current_Architecture_Assessment.md`.

Không sửa code trong giai đoạn này.

### Giai đoạn 1 – Thiết lập test và trace

1. Đóng băng 20.000 input.
2. Tạo regression suite từ ví dụ trong tài liệu.
3. Lưu output hiện tại làm baseline, không coi là expected truth.
4. Bổ sung trace tối thiểu cho các rule hiện có.
5. Xuất báo cáo correction/regression/changed.

**Deliverable:** test suite và báo cáo baseline.

### Giai đoạn 2 – Bảo toàn dữ liệu

1. Thêm raw span/token tracking.
2. Thêm unresolved span.
3. Thêm removed content ledger.
4. Bổ sung preservation validator.
5. Xử lý nội dung ngoặc và dấu `/` theo nguyên tắc bảo toàn trước, phân loại sau.

**Gate:** Không còn trường hợp mất token mà không có giải thích/audit trong bộ test được xác nhận.

### Giai đoạn 3 – Tách candidate extraction khỏi resolver

1. Chuyển dần rule hiện tại thành extractor độc lập.
2. Extractor chỉ tạo candidate, không mutate output chung.
3. Thêm candidate registry.
4. Thêm resolver với hard constraint, explicit evidence, context và fallback.
5. Giữ các rule hiện tại chưa refactor hoạt động qua adapter nếu cần để tránh thay đổi quá lớn.

**Gate:** Các regression test mã tòa ghép, UNIT/ROOM/FLOOR/BUILDING phải qua.

### Giai đoạn 4 – Validator và status

1. Thêm address consistency validator.
2. Thêm status evaluator sau validator.
3. Tách warning severity.
4. Ngăn NORMALIZED khi có lỗi nghiêm trọng.
5. Phân biệt INVALID_INPUT với lỗi chuẩn hóa.

**Gate:** Không có test case lỗi nghiêm trọng nào được trả NORMALIZED sạch.

### Giai đoạn 5 – Mở rộng và tối ưu

1. Bổ sung ORGANIZATION/FACILITY/DEPARTMENT/LANDMARK/ACCESS_INFORMATION.
2. Cải thiện administrative boundary.
3. Cải thiện duplicate detection.
4. Đánh giá hiệu năng và tương thích API.
5. Chạy lại toàn bộ 20.000 input và review mọi thay đổi.

Không triển khai tất cả giai đoạn cùng lúc. Mỗi giai đoạn phải có commit riêng, test riêng và báo cáo tác động.

---

## 10. Chỉ dẫn bắt buộc dành cho AI Agent

### 10.1. Cách làm việc

- Trước khi code, phải khảo sát code hiện tại và báo cáo kiến trúc.
- Không tự ý thay đổi contract API.
- Không tự ý đổi tên enum, component type hoặc status nếu chưa phân tích ảnh hưởng.
- Không viết lại toàn bộ parser khi chưa chứng minh cần thiết.
- Không thêm rule theo một ví dụ đơn lẻ mà không có test cho trường hợp đối nghịch.
- Mỗi rule mới phải có positive test, negative test và regression test.
- Mỗi thay đổi phải chỉ ra rule ID và các input bị ảnh hưởng.
- Chạy toàn bộ regression suite sau mỗi thay đổi.
- Nếu không đủ bằng chứng phân loại, giữ nguyên nội dung và đánh dấu unresolved.
- Không dùng AI/LLM để thay thế Java rule engine.

### 10.2. Quy tắc khi phát hiện một lỗi mới

Agent phải thực hiện theo thứ tự:

1. Tái hiện lỗi bằng test độc lập.
2. Xác định span/token bị phân loại sai hoặc bị mất.
3. Truy trace để tìm extractor/rule/resolver đã tác động.
4. Xác định nguyên nhân gốc: tokenization, extraction, conflict resolution, formatting, preservation hay status.
5. Tạo ít nhất một test cho trường hợp đối nghịch.
6. Đề xuất thay đổi phạm vi nhỏ nhất.
7. Chạy toàn bộ regression suite.
8. Báo cáo correction, regression và changed-but-unverified.
9. Chỉ sửa tiếp khi kết quả được đánh giá.

### 10.3. Những điều Agent tuyệt đối không được làm

- Không thêm `if/else` đặc biệt chỉ để hardcode một địa chỉ cụ thể.
- Không xóa token vì không biết phân loại.
- Không mặc định mọi nội dung trong ngoặc là noise.
- Không split mọi dấu `/`.
- Không tách mọi token sau `TÒA` thành một BUILDING.
- Không biến từ nối như `Tại` thành component.
- Không suy diễn tên hành chính từ một phần token.
- Không nâng status để làm đẹp tỷ lệ NORMALIZED.
- Không coi warning giảm ròng là bằng chứng không có regression.
- Không sửa expected output theo kết quả mới chỉ để làm test pass.

---

## 11. Tiêu chí nghiệm thu cuối cùng

Chỉ coi phương án triển khai đạt yêu cầu khi:

1. Raw input được giữ nguyên và có thể truy vết.
2. Mọi token/span có ý nghĩa được phân loại, giữ unresolved hoặc loại bỏ với reason được phép.
3. Extractor không trực tiếp ghi đè kết quả của nhau.
4. Resolver có quy tắc giải quyết candidate conflict minh bạch.
5. Mã tòa ghép và chuỗi slash không bị tách tùy tiện.
6. Nội dung trong ngoặc không bị xóa mặc định.
7. Administrative boundary không bị cắt sai thành các component rời.
8. NORMALIZED chỉ được cấp sau khi validator xác nhận.
9. Có báo cáo correction/regression/changed-but-unverified.
10. Các test case đã được xác nhận đúng không bị regression.
11. API contract và hiệu năng được kiểm tra trước khi triển khai production.

---

## 12. Kết luận

VADS không cần một bộ rule có thể đoán đúng mọi địa chỉ. VADS cần một bộ xử lý có thể:

- Nhận diện chắc chắn thì chuẩn hóa.
- Có nhiều cách hiểu thì giải quyết bằng evidence và context.
- Không đủ căn cứ thì giữ nguyên, đánh dấu unresolved.
- Không bao giờ âm thầm làm mất dữ liệu.
- Không để một thay đổi cục bộ phá vỡ kết quả đã đúng.
- Chứng minh chất lượng bằng regression test và audit trace, không chỉ bằng tỷ lệ NORMALIZED.

**Nguyên tắc quan trọng nhất: Ưu tiên tính đúng đắn và bảo toàn thông tin hơn tỷ lệ tự động chuẩn hóa.**
