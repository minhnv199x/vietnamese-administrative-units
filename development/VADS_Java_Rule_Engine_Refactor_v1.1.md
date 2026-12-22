# VADS – Kế hoạch refactor Java Rule Engine (tiếp theo)

**Phiên bản:** 1.1  
**Loại tài liệu:** Kế hoạch triển khai sau đánh giá kết quả refactor  
**Cơ sở:** `VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md` và bộ kết quả chạy 20.000 địa chỉ mới nhất (`results(3).csv`, `results(1).jsonl`, `summary(1).json`, `showcases(1).json`, `warning-samples(1).json`).  
**Mục tiêu:** Chỉ rõ những gì cần giữ, những vấn đề cần xử lý, thứ tự thực hiện, yêu cầu kỹ thuật và tiêu chí nghiệm thu cho vòng refactor kế tiếp.  
**Phạm vi:** Java Rule Engine chuẩn hóa địa chỉ VADS. Không đưa LLM vào runtime để suy luận hoặc phân loại địa chỉ.

---

## 1. Kết luận điều hành

### 1.1. Quyết định

**Tiếp tục phát triển trên phiên bản refactor hiện tại; không rollback và không viết lại kiến trúc từ đầu.** Kết quả mới có những cải thiện thực chất về bảo toàn dữ liệu, gom cụm mã tòa/nhà nhiều token, kiểm soát trạng thái và hiệu năng. Tuy nhiên, chưa đủ điều kiện nghiệm thu vì vẫn tồn tại lỗi phân loại thành phần nghiêm trọng, đặc biệt là:

1. Tên tổ chức/cơ sở/phòng ban bị tách và ép thành HOUSE_NUMBER, BUILDING hoặc TOWER.
2. Thông tin trong ngoặc được giữ lại nhưng bị nhập phẳng vào địa chỉ chính, gây trùng lặp hoặc sai ngữ nghĩa.
3. Ghi chú vận hành, thời gian, hướng dẫn vào cổng bị hiểu nhầm là thành phần địa chỉ.
4. Một số kết quả còn `COMPONENT_TYPE_UNRESOLVED`, `DUPLICATE_COMPONENT` hoặc `SLASH_STRUCTURE_UNRESOLVED` nhưng vẫn được gắn `NORMALIZED`.
5. Báo cáo chất lượng hiện tại đang gọi gần như toàn bộ kết quả NORMALIZED là `normalized_clean`, dù phần lớn trong số đó vẫn có warning.

### 1.2. Không làm trong vòng này

- Không thay toàn bộ parser hoặc viết lại toàn bộ rule.
- Không tiếp tục thêm hàng loạt regex nhận diện theo từng địa chỉ đơn lẻ.
- Không tối ưu để tăng tỷ lệ `NORMALIZED` bằng cách hạ tiêu chuẩn phân loại.
- Không tự động loại nội dung trong ngoặc.
- Không split mọi chuỗi có dấu `/`.
- Không coi tên tổ chức, bệnh viện, phòng khám, công ty hoặc khoa/phòng là BUILDING chỉ vì chúng đứng sau một số/từ khóa địa chỉ.
- Không tuyên bố kiến trúc Candidate Extractors/Resolver/provenance đã được triển khai đầy đủ nếu chưa kiểm tra source code.

### 1.3. Mục tiêu của vòng tiếp theo

Chuyển trọng tâm từ “nhận diện thêm nhiều mẫu” sang “quyết định đúng ranh giới, loại thông tin và quan hệ giữa các thành phần”. Mọi thay đổi phải có test trước khi sửa, có đo regression trên toàn bộ 20.000 dòng và có trace để giải thích quyết định.

---

## 2. Đánh giá kết quả mới nhất

### 2.1. So sánh tổng thể: trước và sau refactor

| Chỉ tiêu | Trước refactor (results(2)) | Sau refactor (results(3)) | Chênh lệch |
|---|---:|---:|---:|
| Tổng input | 20.000 | 20.000 | 0 |
| HTTP 200 | 19.888 | 19.888 | 0 |
| HTTP 400 | 112 | 112 | 0 |
| NORMALIZED | 16.581 (82,9%) | 15.943 (79,7%) | -638 / -3,2 điểm % |
| PARTIALLY_NORMALIZED | 2.448 (12,2%) | 3.146 (15,7%) | +698 |
| UNRESOLVED | 859 (4,3%) | 799 (4,0%) | -60 |
| Thời gian chạy | 329,72 giây | 276,28 giây | Nhanh hơn khoảng 16,2% |
| `normalizedDetail` thay đổi | – | 1.207 dòng | – |
| `status` thay đổi | – | 783 dòng | – |

**Diễn giải:** Tỷ lệ NORMALIZED giảm không tự động có nghĩa parser kém đi. Một phần kết quả được hạ trạng thái do warning/conflict được phát hiện tốt hơn. Tuy nhiên, các trường hợp phân loại sai thành phần vẫn là lỗi thực sự và phải sửa trước nghiệm thu.

Trong 783 dòng đổi status:
- 687: NORMALIZED → PARTIALLY_NORMALIZED.
- 36: PARTIALLY_NORMALIZED → NORMALIZED.
- 47: UNRESOLVED → PARTIALLY_NORMALIZED.
- 13: UNRESOLVED → NORMALIZED.

Trong 687 dòng NORMALIZED → PARTIALLY_NORMALIZED, có 204 dòng giữ nguyên `normalizedDetail` và chỉ thay đổi status. Đây có thể là cải thiện của validation/gating nếu warning mới phản ánh đúng vấn đề; cần xác nhận theo từng loại warning, không mặc định tất cả là đúng.

### 2.2. Những cải thiện cần giữ

| Nhóm | Kết quả ghi nhận | Hướng xử lý |
|---|---|---|
| Gom cụm mã tòa/nhà | `N07 B2`, `N01 T2`, `CT3 X2`, `CT1 A` được bảo toàn tốt hơn trong các case đã kiểm tra | Khóa bằng regression test; không để rule đơn token tách lại |
| Cụm địa danh/cơ sở nhiều token | Một số cụm như `KHU ĐẤU GIÁ ĐẤT MẬU LƯƠNG`, `CHỢ ĐẦU MỐI VĨNH TƯỜNG` ít bị cắt vụn hơn | Giữ nguyên cơ chế gom cụm đã cải thiện; kiểm tra boundary ở Resolver |
| Bảo toàn ngoặc | Warning `PARENTHETICAL_NOTE_REMOVED` giảm mạnh từ 1.080 xuống 3 theo thống kê so sánh trước/sau | Giữ hành vi không xóa tùy tiện; bước kế tiếp là phân loại đúng nội dung ngoặc |
| Noise hướng dẫn | `INSTRUCTION_NOISE_REMOVED` giảm từ 139 xuống 6 | Giữ nhưng bổ sung phân loại ACCESS_INFORMATION/OPERATIONAL_NOTE; không xóa nhầm thông tin hữu ích |
| Status gating | Các bản ghi có `ADMIN_INPUT_CONFLICT`, `ADMIN_MAPPING_UNRESOLVED`, `FULL_ADDRESS_MISMATCH` trong tập kiểm tra không còn bị gắn NORMALIZED | Giữ nguyên nguyên tắc; chuẩn hóa severity và điều kiện trạng thái |
| Hiệu năng | Thời gian chạy giảm khoảng 16,2% | Giữ kết quả tối ưu; không đánh đổi correctness để tăng tốc |
| Detail rỗng | `DETAIL_ADDRESS_EMPTY` giảm từ 146 xuống 131 bản ghi | Tiếp tục phân loại 131 trường hợp; không mặc định tất cả là lỗi |

### 2.3. Các vấn đề còn lại hoặc phát sinh

| Vấn đề | Trước | Sau | Nhận định |
|---|---:|---:|---|
| COMPONENT_TYPE_UNRESOLVED | 3.093 | 3.502 | Tăng 409; cần phân loại severity và xem các trường hợp vẫn NORMALIZED |
| DUPLICATE_COMPONENT | 1.837 | 2.018 | Tăng 181; phải phân biệt duplicate thật với component cha-con/quan hệ hợp lệ |
| ADMIN_INPUT_CONFLICT | 310 | 326 | Tăng 16; không nhất thiết xấu nếu phát hiện conflict đúng hơn, nhưng cần kiểm tra false positive |
| ADMIN_MAPPING_UNRESOLVED | 104 | 118 | Tăng 14; cần xem nguồn mapping và điều kiện hạ status |
| FULL_ADDRESS_MISMATCH | 2 | 3 | Có thêm một mismatch; phải xử lý trước nghiệm thu |
| SLASH_STRUCTURE_UNRESOLVED | 1.910 | 1.919 | Gần như không cải thiện |
| STREET_UNVERIFIED | 9.516 | 9.579 | Tăng 63; cần phân biệt chưa xác minh với phân loại sai |
| BUILDING_UNVERIFIED | 251 | 248 | Cải thiện nhẹ |
| PARENTHETICAL_NOTE_REMOVED | 1.080 | 3 | Cải thiện lớn về bảo toàn, nhưng chưa giải quyết semantics |

Lưu ý: số lượng warning trong summary có thể là số lần xuất hiện warning; số liệu so sánh ở bảng này là số bản ghi có warning theo thống kê đánh giá. Báo cáo về sau phải ghi rõ đang đo `warning_occurrences` hay `rows_affected`, không trộn hai loại.

### 2.4. Vấn đề báo cáo chất lượng

Summary mới ghi:
- `NORMALIZED`: 15.943.
- `normalized_clean`: 15.941.
- `normalized_other`: 2.

Nhưng kiểm tra trực tiếp CSV cho thấy:
- Chỉ khoảng 2.171 dòng NORMALIZED không có warning.
- Khoảng 13.772 dòng NORMALIZED có ít nhất một warning.
- Có 25 dòng NORMALIZED còn `COMPONENT_TYPE_UNRESOLVED`.
- Có 1.636 dòng NORMALIZED còn `DUPLICATE_COMPONENT`.
- Có 1.749 dòng NORMALIZED còn `SLASH_STRUCTURE_UNRESOLVED`.

Vì vậy, `normalized_clean` hiện không phản ánh đúng nghĩa “sạch”. Cần thay bằng quality classification dựa trên severity và validation outcome. Không được coi mọi warning là lỗi nghiêm trọng, nhưng cũng không được bỏ qua warning chỉ để làm đẹp KPI.

---

## 3. Danh sách vấn đề ưu tiên

### P0 – Phải xử lý trước khi nghiệm thu

#### P0.1. Sai ranh giới và phân loại tên tổ chức/cơ sở

Các ví dụ đã quan sát:

| Input | Output hiện tại | Sai lệch |
|---|---|---|
| `TRUNG TÂM CHĂM SÓC NGƯỜI CAO TUỔI KIDA SỐ TT021 -TT022 KHU ĐÔ THỊ PHÚ LƯƠNG` | `Số nhà TT021, -TT022, Sóc Người Cao Tuổi Kida, Phân khu Trung Tâm Chăm, Khu đô thị Phú Lương` | Tên cơ sở bị cắt thành nhiều component; mã TT021/TT022 bị hiểu là HOUSE_NUMBER |
| `TRUNG TÂM CHĂM SÓC NGƯỜI CAO TUỔI KEYDA, SỐ TT02-1 VÀ TT02-2...` | Bị phân mảnh tương tự | Mã nội bộ của cơ sở không phải số nhà |
| `SỐ 88 TRƯỜNG CHINH, TẦNG 3 CTY THUỐC THÚ Y TW1` | `Tầng 3, Tòa CTY Thuốc Thú Y TW1, Số nhà 88, Trường Chinh` | `CTY...` là tổ chức, không phải TOWER/BUILDING |
| `PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)` | `PK 140, CHÙA LÁNG, Số nhà 17H30, Phòng khám Đóng Cửa` | 17H30 là thời gian; `PK Đóng Cửa` là ghi chú vận hành, không phải phòng khám |

**Phương án xử lý:**

1. Tách khái niệm `ADDRESS_COMPONENT` khỏi `ENTITY_NAME` và `NOTE`.
2. Bổ sung/hoàn thiện nhóm candidate cho `ORGANIZATION`, `FACILITY`, `DEPARTMENT`, `SERVICE_POINT` (nếu taxonomy hiện tại cần phân biệt); không ép các nhóm này thành BUILDING/TOWER.
3. Mã như `TT021`, `TT02-1`, `TT022` phải được giữ nguyên trong span tên cơ sở/mã cơ sở nếu không có marker địa chỉ rõ ràng.
4. Các marker `SỐ`, `SN`, `SỐ NHÀ` chỉ tạo HOUSE_NUMBER khi token theo sau phù hợp cấu trúc số nhà. Không được coi mọi chuỗi chữ-số là số nhà.
5. Từ `PK` cần được phân giải theo ngữ cảnh: có thể là phòng khám, nhưng không được coi mọi cụm `PK ...` là địa chỉ độc lập nếu phần sau là thời gian/ghi chú.
6. Cụm thời gian (ví dụ `17H30`) phải được nhận diện là TIME/OPERATIONAL_NOTE, không tham gia HOUSE_NUMBER.
7. Resolver phải xét toàn cụm và ngữ cảnh trước/sau; không để extractor của từng token quyết định component cuối.

**Không xử lý bằng cách:** thêm blacklist riêng cho `TT021`, `KIDA`, `17H30`, `ĐÓNG CỬA`. Phải sửa nguyên tắc phân loại và boundary để bao phủ cả các biến thể chưa xuất hiện.

#### P0.2. Phân loại nội dung trong ngoặc và quan hệ với địa chỉ chính

Các ví dụ:

| Input | Output hiện tại | Vấn đề |
|---|---|---|
| `81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)` | `Số nhà 81, Số nhà 81, Ngõ 323/83, Đỗ Cao Mại, Xuân Đỉnh` | Địa chỉ thay thế bị nhập phẳng; số nhà bị lặp |
| `PACIFIC PLACE 83B LÝ THƯỜNG KIỆT (SẢNH 33 PHAN BỘI CHÂU)` | Giữ `Sảnh 33, PHAN BỘI CHÂU` nhưng còn unresolved | Có thể là lối vào/sảnh phụ, không phải địa chỉ chính |
| `26 NGÕ 349 (MỚI) MINH KHAI CŨ (379 CŨ)` | Có cả số 26 và 379; `Mới`, `Cũ` thành token rời | Quan hệ mới/cũ bị mất; số cũ bị hiểu như số nhà cùng cấp |

**Phương án xử lý:**

- Xây dựng `ParentheticalSegment`/`AddressContextSegment` có loại ngữ nghĩa riêng.
- Phân loại tối thiểu: `ALTERNATE_ADDRESS`, `FORMER_ADDRESS`, `ACCESS_INFORMATION`, `ALIAS`, `LANDMARK_RELATION`, `OPERATIONAL_NOTE`, `UNKNOWN_NOTE`.
- Không đưa component thuộc `ALTERNATE_ADDRESS` hoặc `FORMER_ADDRESS` vào cùng danh sách component của địa chỉ chính.
- Không loại bỏ ngoặc ở bước tiền xử lý. Giữ nguyên raw span và nội dung đã phân tích.
- Nếu không đủ bằng chứng để phân loại, lưu `UNKNOWN_NOTE`, giữ nguyên nội dung và tạo warning phù hợp.
- Chỉ hiển thị/format nội dung phụ theo schema tương thích; nếu API chưa hỗ trợ field riêng, đề xuất field mở rộng hoặc giữ nguyên dưới `unresolved/notes`, không làm mất dữ liệu.

#### P0.3. Tách biệt địa chỉ với thông tin tiếp cận/vận hành

Ví dụ:

`HƯỚNG DƯƠNG 1-19 VINHOME RIVER SIDE PHÚC ĐỒNG (VÀO CỔNG AN NINH 28,29,30)`

Output hiện tại đã tách `VÀO`, `Cổng An Ninh 28`, `Số nhà 29`, `Số nhà 30` – sai vì các số 28, 29, 30 là số cổng/điểm kiểm soát, không phải số nhà.

**Phương án xử lý:**

- Có loại `ACCESS_INFORMATION` cho cổng, sảnh, lối vào, hướng dẫn tiếp cận, chốt bảo vệ.
- Khi cụm có marker `VÀO`, `QUA`, `ĐI QUA`, `CỔNG`, `SẢNH`, `BẢO VỆ`, các số phía sau phải được xét trong phạm vi cụm access, không được extractor HOUSE_NUMBER lấy độc lập.
- `ACCESS_INFORMATION` không được làm thay đổi địa chỉ chính và không được tính là component địa chỉ chính.
- Giữ nguyên nội dung access trong kết quả hoặc trường phụ; không xóa như noise.

#### P0.4. Sửa status gating và severity

Hiện có kết quả NORMALIZED đi kèm các warning có thể phản ánh lỗi cấu trúc nghiêm trọng. Không phải mọi warning đều phải hạ status, nhưng phải có severity và rule quyết định rõ.

**Phương án xử lý:**

- Chuẩn hóa warning catalog thành `INFO`, `WARNING`, `ERROR`, `FATAL`.
- Mỗi warning code phải có: mô tả, severity mặc định, điều kiện override, ảnh hưởng đến status, validator phát sinh.
- `COMPONENT_TYPE_UNRESOLVED` đối với span quan trọng phải chặn NORMALIZED; unresolved phụ có thể chỉ là WARNING nếu nội dung được bảo toàn và không làm sai địa chỉ.
- `DUPLICATE_COMPONENT` phải phân biệt duplicate thật, duplicate do cùng span bị nhận hai lần, và quan hệ cha-con hợp lệ.
- `SLASH_STRUCTURE_UNRESOLVED` không tự động là lỗi nghiêm trọng nếu token slash được giữ nguyên và không bị diễn giải sai; nếu cấu trúc bị split/mất thành phần thì phải là ERROR.
- `ADMIN_INPUT_CONFLICT`, `ADMIN_MAPPING_UNRESOLVED`, `FULL_ADDRESS_MISMATCH`, `PRESERVATION_FAILURE` phải có quy tắc chặn NORMALIZED rõ ràng.
- Status được tính một lần ở cuối pipeline từ kết quả validators, không được set rải rác trong extractor/normalizer.

#### P0.5. Khắc phục FULL_ADDRESS_MISMATCH và lỗi cắt tên riêng

Ví dụ mới:

`TDP HÀ MÃN, PHƯỜNG PHONG LIỄU, BẮC NINH (ĐỐI DIỆN ĐIỆN MÁY XANH PHỐ DÂU)`

Output làm mất `DÂU`, để lại `LIỄU` unresolved và cắt cụm landmark.

**Phương án xử lý:**

- Bảo toàn span tên riêng trước khi áp dụng marker hành chính.
- Không tách hậu tố của tên riêng chỉ vì trùng một từ/cụm có thể là marker ở ngữ cảnh khác.
- Kiểm tra round-trip/provenance: mọi token bị loại hoặc đổi phải có transformation hợp lệ.
- Thêm test cho `HÀNG ĐẬU` và các trường hợp tên riêng chứa từ trùng marker; không chỉ sửa riêng `PHỐ DÂU`.

### P1 – Xử lý sau khi P0 ổn định

#### P1.1. Slash structure

Các dạng cần bảo toàn gồm `192/12/223`, `Ngách 95/34`, `Ngõ 84/24`, `Ngõ 1/62/23`, `Số nhà 30/83/4`. Không split `/` toàn cục.

Case còn lỗi: `SỐ NHÀ 34/ NGÕ 38/ XÓM CỔNG NỘI 2` → `Số nhà 34/, Ngõ 38/, Xóm Cổng Nội 2` (slash treo cuối token).

Phương án:
- Giữ `rawNumericPath`/raw span.
- Tách marker và giá trị bằng parser cấu trúc có trạng thái, không dùng split đơn giản.
- Chuẩn hóa dấu `/` thừa ở ranh giới chỉ khi chứng minh được dấu đó là dấu phân cách, không phải một phần số nhà.
- Trường hợp không đủ căn cứ: giữ nguyên và đánh dấu unresolved; không tự suy diễn cấu trúc.

#### P1.2. Duplicate component

- Xác định duplicate bằng span/provenance và quan hệ component, không chỉ bằng chuỗi normalized giống nhau.
- Một tên có thể xuất hiện ở nhiều ngữ cảnh: địa chỉ chính, địa chỉ cũ, landmark, access note; không được gộp nếu vai trò khác nhau.
- Chỉ gắn `DUPLICATE_COMPONENT` khi hai component cùng vai trò/cùng cấp và có bằng chứng trùng lặp thực sự.

#### P1.3. Detail address empty

131 trường hợp phải được chia thành:
1. Input chỉ có thông tin hành chính.
2. Input có địa chỉ chi tiết nhưng bị loại bỏ nhầm.
3. Input chỉ có landmark/tên cơ sở.
4. Input thực sự không đủ dữ liệu.

Không dùng một rule chung để tự tạo nội dung cho cả nhóm.

#### P1.4. STREET_UNVERIFIED / BUILDING_UNVERIFIED

Tách rõ:
- `RECOGNIZED`: parser nhận diện được chuỗi là tên đường/tòa.
- `VERIFIED`: có danh mục/nguồn dữ liệu được cấu hình xác minh.
- `UNVERIFIED`: chưa xác minh được, không đồng nghĩa với nhận diện sai.

Không nâng/giảm status chỉ dựa trên unverified nếu cấu trúc vẫn hợp lệ.

### P2 – Kỹ thuật và chất lượng vận hành

1. Prevalidate `wardCode` trước khi chạy parser. 112 HTTP 400 hiện tại đều do `wardCode = NULL`; đây là lỗi input contract, không phải lỗi chuẩn hóa.
2. Chuẩn hóa báo cáo KPI: warning occurrences, rows affected, status rate, preservation failures, false classification, regression count.
3. Bổ sung trace theo component/candidate để truy được rule và span nguồn.
4. Giữ performance baseline; chỉ tối ưu sau khi correctness pass.

---

## 4. Thiết kế xử lý mục tiêu cho vòng này

### 4.1. Phân lớp thông tin trước khi format

Không nên đưa tất cả text được nhận diện vào một danh sách component phẳng. Tối thiểu cần phân biệt các nhóm:

| Nhóm | Ví dụ | Có tham gia địa chỉ chính? |
|---|---|---|
| `PRIMARY_ADDRESS_COMPONENT` | UNIT, ROOM, FLOOR, BUILDING, HOUSE_NUMBER, ALLEY, STREET, URBAN_AREA | Có |
| `ADMIN_COMPONENT` | WARD, PROVINCE và cấp hành chính được contract hỗ trợ | Có, theo thứ tự VADS |
| `ENTITY_NAME` | Công ty, bệnh viện, phòng khám, trung tâm, trường học, khoa/phòng | Tùy quan hệ; không tự ép thành BUILDING |
| `ACCESS_INFORMATION` | Cổng 28, sảnh 33, vào cổng an ninh, lối vào từ đường khác | Không; lưu thành thông tin tiếp cận |
| `ALTERNATE_OR_FORMER_ADDRESS` | Địa chỉ cũ, số nhà cũ, ngõ/đường thay thế | Không nhập phẳng vào địa chỉ chính |
| `LANDMARK_RELATION` | Đối diện, cạnh, gần, phía sau một địa điểm | Không; lưu thành quan hệ landmark |
| `OPERATIONAL_NOTE` | Giờ mở cửa/đóng cửa, giờ hẹn, hướng dẫn nội bộ | Không |
| `UNKNOWN_UNRESOLVED` | Đoạn text chưa đủ bằng chứng phân loại | Không; phải được bảo toàn |

Tên nhóm có thể điều chỉnh theo model hiện tại, nhưng phải giữ được sự phân biệt ngữ nghĩa trên.

### 4.2. Resolver là nơi duy nhất quyết định

Các extractor chỉ đề xuất candidate. Resolver phải:

1. Tôn trọng hard constraints và span gốc.
2. Xét candidate toàn cụm trước khi chọn candidate con nếu có khả năng là tên/mã ghép.
3. Xét ngữ cảnh phủ định/ghi chú/ngoặc và quan hệ với địa chỉ chính.
4. Phân biệt marker địa chỉ với marker tổ chức/cơ sở.
5. Không để candidate HOUSE_NUMBER lấy token đã thuộc một cụm mã cơ sở hoặc access note có bằng chứng mạnh hơn.
6. Chấp nhận nhiều candidate cùng span chỉ khi mô hình quan hệ cho phép; nếu không, tạo conflict.
7. Nếu không phân giải được, giữ unresolved span thay vì ép loại.

### 4.3. Không phá API contract trong vòng này

- Trước khi thêm field mới, kiểm tra schema response hiện tại và backward compatibility.
- Nếu chưa thể trả `notes`, `accessInformation`, `alternateAddresses` thành field riêng, vẫn phải giữ chúng trong internal result/audit và đề xuất thay đổi contract có version.
- Không âm thầm nhét nội dung phụ vào `normalizedDetail` như thể đó là địa chỉ chính.
- Không đổi tên status hoặc warning code đang được consumer sử dụng nếu chưa có migration plan.

---

## 5. Quy trình triển khai bắt buộc

### Giai đoạn 0 – Đóng băng baseline và khảo sát source code

**Mục tiêu:** Biết chính xác code hiện tại đang làm gì trước khi chỉnh sửa.

Agent phải:
1. Xác định entry point của API và luồng xử lý thực tế.
2. Liệt kê các class/module tokenizer, extractor, resolver, normalizer, validator, status evaluator hiện có.
3. Lập bảng mapping: class/rule hiện tại → trách nhiệm kiến trúc → có mutate raw/result hay không.
4. Xác định nơi phát sinh từng warning code P0.
5. Kiểm tra `ComponentType`, model response, status enum, warning enum và cách format `normalizedDetail`.
6. Xác định trace/provenance đã có đến mức nào; không giả định chỉ vì CSV có `componentTypes` là đã có candidate provenance.
7. Chạy test hiện tại và lưu baseline commit/hash, config, dataset version, summary.

**Deliverable:** `refactor-audit.md` gồm sơ đồ call flow, class map, rule map, warning map, các điểm mutate dữ liệu và các khoảng trống so với kiến trúc mục tiêu.

**Gate:** Chưa được sửa logic nếu chưa xác định được nơi tạo ra các lỗi P0.

### Giai đoạn 1 – Phân tích 1.207 dòng thay đổi

**Mục tiêu:** Xác định chính xác refactor vừa rồi đã sửa gì và gây regression gì.

Phân loại mỗi dòng thay đổi `normalizedDetail` hoặc `status` vào đúng một nhóm chính:
1. `CORRECTION`: trước sai, sau đúng.
2. `REGRESSION`: trước đúng, sau sai.
3. `PRESERVATION_IMPROVEMENT`: trước làm mất thông tin, sau giữ lại nhưng semantics chưa rõ.
4. `STATUS_ONLY`: normalizedDetail không đổi, chỉ status đổi.
5. `UNVERIFIED`: không đủ dữ kiện kết luận.

Với mỗi dòng, lưu:
- row ID, raw input.
- output trước và sau.
- status trước và sau.
- warnings trước và sau.
- nhóm phân loại.
- mức độ: P0/P1/P2.
- lý do đánh giá.
- test case ID cần tạo.

**Không được** dùng AI Agent tự động gán nhãn rồi coi kết quả là chân lý. Agent có thể đề xuất phân loại, nhưng các P0 và các trường hợp mơ hồ phải được review thủ công.

**Deliverable:** `change-impact-review.csv` hoặc `.md`, có tổng số theo 5 nhóm và danh sách regression.

**Gate:** Không bắt đầu chỉnh sửa rule cho đến khi có danh sách regression P0 và danh sách cải thiện cần bảo vệ.

### Giai đoạn 2 – Tạo regression test trước khi sửa

Tạo test từ các case đã biết ở mục 6. Mỗi test phải kiểm tra:
- component type;
- raw span được giữ;
- nội dung nào thuộc địa chỉ chính/phụ/ghi chú;
- warning code và severity;
- status kỳ vọng;
- không tạo component giả;
- không làm mất token.

Ưu tiên test ở cấp Resolver/Normalizer và integration test qua API. Không chỉ viết test cho regex/extractor riêng lẻ.

**Gate:** Tất cả case P0 phải tái hiện được lỗi trên code hiện tại trước khi sửa. Nếu không tái hiện, cần xác định khác biệt config/dataset/version.

### Giai đoạn 3 – Refactor semantics và Resolver

Thực hiện theo thứ tự:

1. Phân tách `PRIMARY_ADDRESS_COMPONENT` khỏi `ENTITY_NAME`, `ACCESS_INFORMATION`, `OPERATIONAL_NOTE`, `ALTERNATE_ADDRESS`.
2. Sửa quan hệ span/candidate để giữ cụm nhiều token và mã ghép.
3. Sửa resolver ưu tiên candidate theo evidence và context, không theo thứ tự chạy rule.
4. Xử lý parenthetical segment riêng, không flatten vào địa chỉ chính.
5. Sửa conflict duplicate/overlap và unresolved span.
6. Chỉ sau khi semantics đúng mới chỉnh formatter để render theo thứ tự VADS.

**Nguyên tắc:** Mỗi thay đổi phải nhỏ, có test bảo vệ, có thể rollback riêng. Không refactor đồng thời nhiều nhóm rule không liên quan.

### Giai đoạn 4 – Status evaluator và warning catalog

1. Xây warning catalog có severity, owner validator, điều kiện phát sinh, điều kiện chặn status.
2. Tách `processingStatus` (API/input execution) khỏi `normalizationStatus` (chất lượng địa chỉ) nếu contract cho phép; nếu chưa, giữ tương thích và ghi rõ mapping.
3. Định nghĩa `NORMALIZED` chỉ khi không có lỗi cấu trúc nghiêm trọng và không có unresolved span quan trọng.
4. Không xem `STREET_UNVERIFIED` hoặc `BUILDING_UNVERIFIED` mặc nhiên là lỗi cấu trúc.
5. Không để `COMPONENT_TYPE_UNRESOLVED` nghiêm trọng lọt qua NORMALIZED.
6. Đảm bảo status chỉ được tính sau preservation và consistency validation.

### Giai đoạn 5 – Regression toàn bộ dataset và phân tích tác động

Chạy đủ 20.000 input với cùng:
- dataset và thứ tự dòng;
- ward/province master data version;
- config và API contract;
- môi trường chạy;
- timeout/concurrency nếu có.

So sánh theo row ID và xuất:
- tổng quan status/API/performance;
- thay đổi normalizedDetail;
- thay đổi status;
- warning rows affected và occurrences;
- component type distribution;
- preservation failures;
- P0/P1 regression;
- các thay đổi không xác định.

Không chỉ gửi summary. Phải có file chi tiết cho tất cả row thay đổi.

### Giai đoạn 6 – Review và nghiệm thu

Chỉ nghiệm thu khi đạt các tiêu chí mục 7. Nếu một tiêu chí chưa đạt, ghi rõ blocker và không bù bằng KPI khác. Ví dụ: tốc độ nhanh hơn không bù được lỗi phân loại số nhà hoặc mất dữ liệu.

---

## 6. Bộ regression test bắt buộc

Các output kỳ vọng dưới đây mô tả **ngữ nghĩa mong muốn**, không bắt buộc phải đúng nguyên văn format cho đến khi đối chiếu schema VADS hiện hành.

| ID | Input | Kết quả/nguyên tắc bắt buộc | Mức |
|---|---|---|---|
| VADS-RF-001 | `PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)` | `PK 140` được giữ theo vai trò cơ sở/địa chỉ phù hợp; `17H30 PK ĐÓNG CỬA` là OPERATIONAL_NOTE/TIME; tuyệt đối không tạo HOUSE_NUMBER 17H30 hoặc FACILITY `Phòng khám Đóng Cửa` | P0 |
| VADS-RF-002 | `TRUNG TÂM CHĂM SÓC NGƯỜI CAO TUỔI KIDA SỐ TT021 -TT022 KHU ĐÔ THỊ PHÚ LƯƠNG` | Giữ tên trung tâm và mã TT021/TT022; không biến mã thành HOUSE_NUMBER; giữ KĐT Phú Lương đúng vai trò | P0 |
| VADS-RF-003 | `TRUNG TÂM CHĂM SÓC NGƯỜI CAO TUỔI KEYDA, SỐ TT02-1 VÀ TT02-2...` | Mã cơ sở không phải số nhà; không cắt tên tổ chức thành các mảnh địa chỉ | P0 |
| VADS-RF-004 | `81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)` | Địa chỉ chính và địa chỉ thay thế được lưu riêng; không lặp số nhà trong primary address | P0 |
| VADS-RF-005 | `PACIFIC PLACE 83B LÝ THƯỜNG KIỆT (SẢNH 33 PHAN BỘI CHÂU)` | Địa chỉ chính giữ 83B Lý Thường Kiệt/Pacific Place; sảnh 33 Phan Bội Châu là ACCESS_INFORMATION hoặc access location; không flatten thành street chính | P0 |
| VADS-RF-006 | `26 NGÕ 349 (MỚI) MINH KHAI CŨ (379 CŨ)` | Bảo toàn quan hệ mới/cũ; không để `Mới`, `Cũ` thành component rời; số 379 thuộc địa chỉ cũ nếu evidence xác nhận | P0 |
| VADS-RF-007 | `HƯỚNG DƯƠNG 1-19 VINHOME RIVER SIDE PHÚC ĐỒNG (VÀO CỔNG AN NINH 28,29,30)` | Cụm hướng dẫn vào cổng là ACCESS_INFORMATION; 28/29/30 không được thành HOUSE_NUMBER | P0 |
| VADS-RF-008 | `SỐ 88 TRƯỜNG CHINH, TẦNG 3 CTY THUỐC THÚ Y TW1` | HOUSE_NUMBER 88, STREET Trường Chinh, FLOOR 3; CTY Thuốc Thú Y TW1 là ENTITY_NAME/ORGANIZATION, không phải TOWER | P0 |
| VADS-RF-009 | `CĂN HỘ SỐ S2403, TÒA CHUNG CƯ THE ONE, KĐT GAMUDA...` | S2403 là UNIT; không phải HOUSE_NUMBER; `Căn hộ` không phải SUBDIVISION; giữ Tòa The One và KĐT Gamuda | P0 |
| VADS-RF-010 | `84 TỔ 3 ẤP LỘ 25 - XÃ DẦU GIÂY` | Không cắt `DẦU GIÂY` thành marker `Xã` + token `GIÂY`; giữ đúng boundary tên địa danh; không để dấu `-` treo nếu có thể xử lý chắc chắn | P0 |
| VADS-RF-011 | `TDP HÀ MÃN, PHƯỜNG PHONG LIỄU, BẮC NINH (ĐỐI DIỆN ĐIỆN MÁY XANH PHỐ DÂU)` | Bảo toàn cụm `PHỐ DÂU`; landmark relation được giữ riêng; không mất DÂU hoặc để LIỄU thành mảnh vô nghĩa | P0 |
| VADS-RF-012 | `TÒA N07 B2 KĐT DICH VỌNG` | Không tự tách N07 B2 thành hai tòa nếu không có bằng chứng; bảo vệ cải thiện đã đạt | P0 |
| VADS-RF-013 | `P1701 TÒA N01 T2 KHU NGOẠI GIAO ĐOÀN` | Bảo toàn mã tòa ghép N01 T2; không tách T2 thành tòa độc lập | P0 |
| VADS-RF-014 | `TÒA CT3 X2 ĐẠI KIM` | Không tự split CT3/X2; nếu không đủ bằng chứng cho toàn cụm thì giữ unresolved thay vì ép phân loại | P0 |
| VADS-RF-015 | `NHÀ CT1 A, P 811, ĐƠN NGUYÊN 2 ĐÔ THỊ ĐỊNH CÔNG` | Bảo toàn mã `CT1 A`; không tách A; không biến `Đô thị Định Công` thành Tòa | P0 |
| VADS-RF-016 | `SỐ NHÀ 34/ NGÕ 38/ XÓM CỔNG NỘI 2` | Không để slash treo trong normalized output nếu có thể xác định là dấu phân cách; không làm thay đổi số/đường dẫn gốc khi mơ hồ | P1 |
| VADS-RF-017 | `NGÕ 84/24` | Bảo toàn nguyên token 84/24; không split thành hai ngõ | P1 |
| VADS-RF-018 | `NGÕ 1/62/23` | Bảo toàn nguyên token 1/62/23 | P1 |
| VADS-RF-019 | `SỐ NHÀ 30/83/4` | Bảo toàn cấu trúc số nhà; không split `/` toàn cục | P1 |
| VADS-RF-020 | `NGÁCH 95/34` | Bảo toàn cấu trúc ngách; không coi 95 và 34 là hai số độc lập | P1 |
| VADS-RF-021 | `SỐ 24, NGÕ 2, NGỌC LÂM, BỒ ĐỀ, HÀ NỘI` | Bảo vệ kết quả đúng: số nhà 24, ngõ 2; phần hành chính trùng lặp xử lý theo VADS; không làm mất cải thiện cũ | P1 |
| VADS-RF-022 | `P2412 TẠI TÒA T5...` | Không tạo `Tòa Tại`; giữ căn hộ và tòa đúng | P1 |
| VADS-RF-023 | `1301 TÒA 101 USILK VĂN KHÊ` | Bảo vệ việc nhận 1301 là UNIT/Căn hộ nếu ngữ cảnh đủ căn cứ; không quay lại HOUSE_NUMBER | P1 |

Với các input có dấu `...`, phải lấy nguyên văn đầy đủ từ dataset gốc trước khi tạo test tích hợp. Không được tự hoàn thiện phần bị lược bằng suy đoán.

---

## 7. Tiêu chí nghiệm thu

### 7.1. Correctness – điều kiện bắt buộc

- 100% test P0 ở mục 6 pass.
- Không có P0 regression mới trong 20.000 dòng.
- Không có token/span có ý nghĩa bị mất mà không có transformation reason được cho phép.
- Không có thời gian, mã tổ chức hoặc số cổng bị phân loại thành HOUSE_NUMBER trong các nhóm test đã xác định.
- Không có tên tổ chức/cơ sở bị ép thành BUILDING/TOWER nếu không có evidence.
- Nội dung ngoặc được giữ và phân loại; không nhập phẳng địa chỉ cũ/lối vào vào địa chỉ chính.
- Không có `FULL_ADDRESS_MISMATCH` chưa giải thích.

### 7.2. Status và warning

- Không có `ERROR`/`FATAL` unresolved bị gắn NORMALIZED.
- `NORMALIZED` chỉ biểu thị cấu trúc địa chỉ chính đạt tiêu chuẩn; warning xác minh nguồn phải được phân biệt với lỗi cấu trúc.
- Mọi warning code có severity và quy tắc tác động status.
- KPI tách `warning_occurrences` và `rows_affected`.
- `normalized_clean` chỉ tính các dòng không có warning ERROR/FATAL và không có unresolved quan trọng; định nghĩa phải được ghi trong summary.

### 7.3. Preservation và traceability

- Mọi span raw được gán component, giữ unresolved, hoặc loại bỏ với reason code.
- Có thể truy ngược component về raw span và rule ID.
- Có thể xem candidate được accept/reject/unresolved và lý do.
- Không có component tự sinh ngoài raw input hoặc nguồn mapping được ủy quyền.

### 7.4. API và performance

- 112 lỗi `wardCode = NULL` được xử lý ở input validation; không tính là lỗi parser. API contract và mã lỗi cần được thống nhất với consumer.
- Không phát sinh HTTP 500 hoặc lỗi kỹ thuật mới.
- Thời gian chạy không được suy giảm đáng kể so với baseline 276,28 giây nếu cùng môi trường/dataset; nếu suy giảm phải có profiling và lý do.
- Không chấp nhận đánh đổi correctness để cải thiện performance hoặc tỷ lệ NORMALIZED.

### 7.5. Báo cáo nghiệm thu tối thiểu

Phải có:
1. `summary.json` với định nghĩa rõ từng KPI.
2. `diff.csv` chứa tất cả dòng thay đổi.
3. `regression.csv` chứa mọi case regression và mức độ.
4. `warning-summary.json` phân biệt occurrences/rows affected/severity.
5. `component-type-summary.json`.
6. `preservation-failures.csv`.
7. Test report và commit/hash code được chạy.

---

## 8. Yêu cầu bắt buộc đối với AI Agent khi chỉnh sửa code

Có thể giao Agent thực hiện theo từng phase, nhưng prompt giao việc phải tuân thủ:

1. Đọc source code và tài liệu VADS hiện tại trước khi sửa.
2. Không giả định class hoặc kiến trúc đã tồn tại; phải báo cáo class thực tế.
3. Không sửa code ngay khi chưa có audit và test tái hiện lỗi.
4. Không tạo rule riêng chỉ để pass một input mẫu.
5. Không xóa hoặc thay thế logic đang đúng mà không có regression test.
6. Không thay đổi API response contract nếu chưa nêu impact và phương án tương thích.
7. Không dùng LLM trong runtime; đây là Java deterministic rule engine.
8. Mỗi thay đổi phải chỉ rõ: file/class, nguyên nhân, logic cũ, logic mới, test thêm, regression risk.
9. Chạy unit test, integration test và toàn bộ dataset 20.000 dòng sau mỗi milestone phù hợp.
10. Báo cáo các case chưa giải quyết; không ép chúng thành NORMALIZED để làm đẹp thống kê.
11. Không tuyên bố “đã bảo toàn dữ liệu” nếu chưa có preservation validator hoặc kiểm tra span tương đương.
12. Không tuyên bố “đã có Resolver” nếu quyết định vẫn phụ thuộc vào thứ tự mutate kết quả của các rule.

### Prompt mở đầu đề xuất cho Agent

> Hãy tiếp tục refactor Java VADS Rule Engine theo tài liệu `VADS_Java_Rule_Engine_Refactor_v1.1.md` và kế hoạch nền `VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md`.
>
> Giai đoạn đầu chỉ được khảo sát source code và lập `refactor-audit.md`; chưa chỉnh sửa logic. Xác định call flow thực tế, class/rule hiện tại, nơi phát sinh warning, nơi quyết định component type/status, các điểm mutate dữ liệu và mức độ có provenance/span trace. Đối chiếu với các P0 trong tài liệu v1.1.
>
> Sau khi audit, đề xuất thay đổi nhỏ nhất để xử lý P0.1–P0.5. Không viết lại toàn bộ parser, không thêm regex theo từng địa chỉ riêng lẻ, không làm mất raw span, không flatten alternate address/access note vào địa chỉ chính. Phải tạo regression test trước khi sửa. Không đưa LLM vào runtime.
>
> Mỗi milestone phải báo cáo file/class đã sửa, lý do, test trước/sau, kết quả toàn bộ regression suite và rủi ro còn lại. Không được tự đánh giá một case là đúng nếu không có căn cứ từ input, VADS hoặc danh mục được ủy quyền.

---

## 9. Thứ tự ưu tiên triển khai

| Thứ tự | Hạng mục | Kết quả cần có | Không chuyển bước nếu |
|---:|---|---|---|
| 0 | Audit source code | `refactor-audit.md`, rule map, warning map | Chưa xác định nơi phát sinh lỗi |
| 1 | Review 1.207 thay đổi | Change impact review, regression list | Chưa phân loại được các P0 regression |
| 2 | Regression tests | Bộ test P0/P1 chạy được | Test chưa tái hiện lỗi hiện tại |
| 3 | Semantics + Resolver | Tách địa chỉ chính/entity/access/note/alternate | Còn nhập phẳng các loại thông tin |
| 4 | Parenthetical handling | Phân loại ngoặc, giữ quan hệ chính/phụ | Còn mất hoặc duplicate thông tin ngoặc |
| 5 | Status/severity | Warning catalog và status evaluator thống nhất | ERROR/FATAL vẫn lọt NORMALIZED |
| 6 | Full regression | Báo cáo 20.000 dòng và diff | Còn P0 regression |
| 7 | Acceptance | Đạt toàn bộ mục 7 | Bất kỳ điều kiện correctness bắt buộc nào chưa đạt |

---

## 10. Những quyết định kỹ thuật cần giữ nhất quán

1. **Bảo toàn trước, chuẩn hóa sau:** không chắc loại thì giữ nguyên và đánh dấu unresolved.
2. **Candidate không phải kết quả:** extractor đề xuất, Resolver quyết định.
3. **Không flatten semantics:** địa chỉ chính, địa chỉ cũ, access, landmark và ghi chú vận hành là các vai trò khác nhau.
4. **Không suy diễn từ hình thức token:** chuỗi chữ-số không mặc định là số nhà; tên viết hoa không mặc định là đường/tòa.
5. **Không lấy thứ tự rule làm priority:** thứ tự thực thi không được quyết định component thắng.
6. **Không dùng NORMALIZED làm KPI duy nhất:** đo correctness, preservation, status severity, regression và performance riêng.
7. **Không coi chưa xác minh là sai:** recognized và verified là hai trạng thái khác nhau.
8. **Không vá từng địa danh:** sửa boundary/grammar/constraint tổng quát; tên riêng đặc thù phải được xử lý qua dictionary có nguồn nếu cần.
9. **Không làm mất dữ liệu để có output đẹp:** unresolved có kiểm soát tốt hơn một địa chỉ trông có vẻ chuẩn nhưng sai ngữ nghĩa.
10. **Mọi thay đổi phải có regression test:** không merge thay đổi parser chỉ dựa trên một vài ví dụ thành công.

---

## 11. Kết luận

Vòng refactor vừa rồi đã cải thiện nền tảng: bảo toàn thông tin tốt hơn, gom một số cụm nhiều token đúng hơn, status gating chặt hơn và tốc độ nhanh hơn. Những cải thiện này cần được giữ lại.

Vấn đề trọng tâm hiện tại không còn là thiếu thêm keyword nhận diện, mà là **phân định đúng loại thông tin và ranh giới của từng span**. Đặc biệt, Java Rule Engine phải phân biệt địa chỉ chính với tên tổ chức/cơ sở, địa chỉ cũ/thay thế, thông tin tiếp cận và ghi chú vận hành. Resolver và status evaluator phải dựa trên các phân biệt này.

Do đó, bước kế tiếp bắt buộc là audit source code → phân loại 1.207 thay đổi → tạo regression tests → sửa semantics/Resolver theo từng milestone → chạy lại toàn bộ 20.000 dòng. Không bắt đầu bằng việc thêm regex mới và không nghiệm thu chỉ dựa trên tỷ lệ NORMALIZED.
