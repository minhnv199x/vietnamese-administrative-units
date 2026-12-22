# Building Library -- Đặc tả thư viện tòa nhà cho dịch vụ khám chữa bệnh tại nhà

-   **Phiên bản:** 2.0
-   **Mục tiêu:** Chuẩn hóa địa chỉ khách hàng thành thực thể tòa nhà có
    `building_id` và tọa độ đại diện để hiển thị bản đồ, ghim vị trí,
    tính khoảng cách và dẫn đường.
-   **Định hướng:** Thiết kế đơn giản, đủ vận hành và quản trị; không
    xây dựng hệ thống GIS phức tạp khi nghiệp vụ không yêu cầu.

## 1. Bài toán và phạm vi

Khi khách hàng đặt lịch khám tại nhà, hệ thống gọi API chuẩn hóa địa
chỉ. Nếu địa chỉ thuộc tòa nhà/chung cư/công trình, API cần nhận diện
tòa và trả về:

-   `building_id`: ID ổn định của tòa/công trình.
-   `latitude`, `longitude`: tọa độ đại diện của tòa nếu đã có.
-   Trạng thái và nguồn tọa độ để hệ thống lịch hẹn biết có thể tin cậy
    đến mức nào.

Nghiệp vụ không cần tọa độ chính xác đến từng căn hộ/phòng. Các địa chỉ
như căn A1205, căn B1808 trong cùng tòa CT1 có thể dùng chung tọa độ đại
diện của CT1. Sai số khoảng 100--200m có thể chấp nhận tùy khu vực, vì
mục tiêu là dẫn đường và ghim vị trí gần đúng.

### Mục tiêu

1.  Một tòa/công trình định vị độc lập có một `building_id`.
2.  Mỗi tòa có tọa độ riêng; CT1 và CT2 không dùng chung tọa độ.
3.  Phân biệt tòa trùng tên bằng `province_code` và đặc biệt
    `ward_code`.
4.  Quản lý nhiều cách gọi tên của cùng một tòa bằng alias.
5.  Cho phép API chuẩn hóa phát hiện tòa mới và tạo candidate.
6.  Cho phép Photon/OSM bổ sung tọa độ tạm, lưu kèm nguồn và trạng thái
    chưa xác nhận.
7.  Dùng GPS check-in của cán bộ để xác nhận vị trí: 3 lịch hẹn khác
    nhau có check-in hợp lệ thì xác nhận.
8.  Cho phép Admin quản trị, thêm mới, sửa tên, sửa tọa độ và xác nhận
    thủ công qua CMS.

### Không nằm trong phạm vi

-   Không định vị chính xác từng căn hộ/phòng.
-   Không suy ra vị trí căn hộ từ số phòng/tầng.
-   Không bắt buộc tạo thực thể riêng cho mọi khu A/B/C nếu chúng không
    cần định vị độc lập.
-   Không lấy tọa độ khu đô thị cha làm tọa độ của các tòa con.

## 2. Nguyên tắc mô hình

### 2.1. Một thực thể định vị độc lập -- một building_id

Ví dụ CT1 và CT2 trong cùng dự án là hai thực thể khác nhau, có ID và
tọa độ riêng.

``` text
Khu đô thị Green
├── CT1: 1, tọa độ CT1
├── CT2: 2, tọa độ CT2
└── CT3: 3, tọa độ CT3
```

Một dự án/khu đô thị cũng có thể được quản lý như một thực thể nếu cần
tìm kiếm hoặc định vị ở cấp dự án. Nhưng tọa độ của dự án không thay thế
tọa độ của CT1/CT2/CT3.

### 2.2. Cấu trúc công trình tại Việt Nam linh hoạt

Có thể gặp:

-   Chỉ có tên dự án/khu đô thị.
-   Dự án + tòa.
-   Cụm chung cư + block.
-   Tòa + đơn nguyên A/B.
-   Tòa có tháp A/B/C.
-   Một khu đô thị có nhiều tòa.
-   Một tòa có khu A/B/C nhưng các khu này chỉ là phân khu nội bộ.

Chỉ tạo Building Entity riêng cho cấp có danh tính và cần vị trí độc
lập. Nếu A/B/C chỉ là cách gọi khu vực bên trong cùng tòa, giữ nó trong
component địa chỉ/ghi chú, không cần tạo ID riêng.

### 2.3. Địa giới hành chính là điều kiện phân biệt

Bảng building phải lưu `province_code` và `ward_code` khi xác định được.
Nên lưu thêm tên tỉnh/phường để hiển thị.

Tên `CT1` có thể xuất hiện ở nhiều phường. Vì vậy, không match chỉ theo
tên. Khi tìm kiếm cần xét:

1.  Alias/tên tòa.
2.  `ward_code`.
3.  `province_code`.
4.  Tên dự án/khu cha.
5.  Ngữ cảnh các component khác của địa chỉ.

Nếu có nhiều tòa trùng tên và thiếu địa giới/ngữ cảnh để phân biệt, phải
trả trạng thái mơ hồ hoặc cần làm rõ, không chọn tùy ý.

Địa giới hành chính có thể thay đổi; cần dùng bộ mã hành chính thống
nhất của hệ thống và có quy trình cập nhật mã khi thay đổi địa giới.

### 2.4. Tên chuẩn và alias

Ví dụ cùng một tòa có thể được nhập:

-   GEMEK 2
-   GEMEK TOWER 2
-   CC GEMEK2
-   CHUNG CƯ GEMEK 2

Nếu xác nhận cùng một tòa, các alias cùng trỏ về một `building_id`.
Không tạo nhiều building chỉ vì khác cách viết.

Lưu riêng: - `building.name`: tên chuẩn/hiển thị do Admin hoặc quy trình
xác nhận chọn. - `building_alias.alias_raw`: tên nguyên gốc từng được
nhập. - `building_alias.alias_normalized`: tên đã chuẩn hóa phục vụ tìm
kiếm.

Không lấy tên xuất hiện đầu tiên làm tên chuẩn mặc định. Không merge chỉ
dựa trên chuỗi giống nhau.

### 2.5. Tọa độ và trạng thái

Building status và location status độc lập:

  -----------------------------------------------------------------------
  Trường                  Giá trị                 Ý nghĩa
  ----------------------- ----------------------- -----------------------
  `building_status`       PENDING                 Tòa mới/chưa được xác
                                                  nhận để dùng như dữ
                                                  liệu tin cậy

                          VERIFIED                Danh tính tòa đã được
                                                  xác nhận, Resolver được
                                                  phép match

                          INACTIVE                Tạm ngừng sử dụng

                          MERGED                  Đã gộp vào ID khác

  `location_status`       EMPTY                   Chưa có tọa độ

                          PENDING                 Có tọa độ tạm, chưa xác
                                                  nhận

                          VERIFIED                Tọa độ đã xác nhận

                          NEEDS_REVIEW            Có xung đột/sai lệch
                                                  cần kiểm tra
  -----------------------------------------------------------------------

Một building có thể `building_status=VERIFIED` nhưng
`location_status=EMPTY`. Khi đó Resolver vẫn có thể trả ID, nhưng
lat/long là null.

## 3. Tổng quan ba luồng

``` text
LUỒNG A: CHUẨN HÓA
Địa chỉ khách hàng
  -> Resolver tra cứu building đã xác nhận
  -> Có: trả building_id + tọa độ verified nếu có
  -> NORMALIZED + building mới đủ căn cứ: tạo candidate, cấp building_id
  -> UNRESOLVED: không tạo building/alias, không cấp building_id mới
  -> Appointment Service có thể gọi Photon/OSM nếu chưa có tọa độ
  -> Lưu building_id + tọa độ snapshot vào lịch hẹn

LUỒNG B: BỔ SUNG DỮ LIỆU
API phát hiện tòa mới / Photon-OSM có kết quả / Admin nhập CMS
  -> Tạo hoặc cập nhật building/alias
  -> Tọa độ từ geocoder lưu trạng thái PENDING
  -> Không tự đưa tọa độ tạm vào dictionary tin cậy

LUỒNG C: XÁC NHẬN
Cán bộ check-in tại địa chỉ
  -> Backend lấy building_id từ lịch hẹn
  -> Tính khoảng cách GPS check-in với tọa độ thư viện
  -> Trong ngưỡng: một xác nhận hợp lệ cho appointment đó
  -> Ba appointment khác nhau hợp lệ: location VERIFIED
  -> Hoặc Admin xác nhận thủ công trên CMS
```

## 4. Luồng A -- Sử dụng thư viện trong chuẩn hóa địa chỉ

### 4.1. Tra cứu

Ví dụ input:

`Căn hộ A1205, tòa CT1, khu đô thị Green, phường X, Hà Nội`

Resolver phân tích các thành phần như UNIT, BUILDING, PROJECT/COMPLEX,
WARD, PROVINCE. Sau đó tra cứu Building Library.

Thứ tự match:

1.  Alias đã xác nhận, khớp chính xác.
2.  Tên đã chuẩn hóa kết hợp ward/province.
3.  Kết hợp tên dự án/khu cha.
4.  Nếu vẫn có nhiều khả năng, không tự chọn.

### 4.2. Nếu tìm thấy building đã xác nhận

-   Trả `building_id`.
-   Nếu `location_status=VERIFIED`, trả lat/long.
-   Nếu chưa có vị trí verified, trả lat/long null.
-   Giữ nguyên component căn hộ/phòng; tọa độ đại diện dùng ở cấp
    BUILDING.

### 4.3. Nếu không tìm thấy building

Chỉ tạo building candidate khi kết quả chuẩn hóa có `status=NORMALIZED`,
component BUILDING được nhận diện rõ ràng, không có warning chặn chuẩn hóa
(`blocksNormalized=true`) và đủ căn cứ xác định một thực thể riêng biệt.

- Tạo Building Entity candidate và cấp `building_id`.
- Ghi tên chuẩn; chỉ thêm alias khi đủ căn cứ xác định alias thuộc đúng building.
- Gắn ward/province nếu đã xác định.
- `building_status=PENDING`.
- Nếu chưa có tọa độ: `location_status=EMPTY`, lat/long null.

**Nếu `status=UNRESOLVED`: không tạo building, không tạo alias và không
cấp `building_id` mới.** Có thể lưu input/kết quả ở log hoặc luồng nghiệp vụ
riêng để phân tích, nhưng không ghi vào Building Library.

Cần idempotency: retry cùng request hoặc xử lý lại cùng địa chỉ không
tạo hàng loạt building candidate trùng.

### 4.4. Bổ sung tọa độ bằng Photon/OSM

Sau khi chuẩn hóa, nếu kết quả chưa có lat/long, Appointment Service có
thể gọi Photon, OSM hoặc geocoder khác.

Nếu tìm được kết quả phù hợp: - Ghi lat/long vào building. -
`location_source=PHOTON` hoặc `OSM`. - `location_status=PENDING`. -
`location_confirm_count=0`. - Gắn tọa độ tạm vào lịch hẹn hiện tại để
phục vụ hiển thị/dẫn đường. - Không coi tọa độ đó là verified cho
Resolver.

Nếu không tìm được, giữ lat/long null. Lịch hẹn vẫn có thể lưu địa chỉ
và building_id.

Nếu geocoder trả nhiều kết quả, cần đối chiếu tên, ward, province và tên
dự án. Không lấy kết quả đầu tiên một cách máy móc.

### 4.5. Lưu snapshot vào lịch hẹn

Bảng lịch hẹn hiện tại nên lưu: - `building_id` - `latitude` -
`longitude` - `location_source` - `location_status`

Đây là snapshot vị trí được dùng tại thời điểm tạo lịch. Nếu Building
Library thay đổi tọa độ sau này, không tự động thay đổi lịch cũ nếu chưa
có quy tắc đồng bộ rõ ràng.

### Sơ đồ xử lý

``` text
Address API
   |
   v
Lookup verified Building Library
   |
   +-- Found, location VERIFIED --> Return ID + lat/long
   |
   +-- Found, no verified location --> Return ID + null coordinates
   |
   +-- Not found --> Create candidate + ID + null coordinates
                                      |
                                      v
                         Appointment Service calls Photon/OSM
                                      |
                           +----------+----------+
                           |                     |
                         Found                Not found
                           |                     |
                           v                     v
                  Save PENDING location      Keep null
                           |
                           v
                 Save location snapshot to appointment
```

## 5. Luồng B -- Thêm mới và bổ sung dữ liệu

Có ba nguồn chính:

1.  **API chuẩn hóa:** chỉ từ kết quả `NORMALIZED` mới được xem xét tạo
    building candidate hoặc bổ sung alias. Kết quả `UNRESOLVED` không được
ghi vào Building Library.
2.  **Geocoder:** Photon/OSM đề xuất tọa độ cho building.
3.  **CMS/Admin:** con người chủ động nhập mới, sửa hoặc xác nhận
    building.

### 5.1. API phát hiện building mới

Chỉ thực hiện khi API trả `status=NORMALIZED`, component BUILDING được
nhận diện rõ ràng, không có warning `blocksNormalized=true` và đủ căn cứ
xác định đây là một building riêng biệt.

Ví dụ `Tòa CT9, Khu đô thị Green, phường X` được chuẩn hóa thành công.

Tạo building: cấp `building_id`; `name=CT9`; gắn `ward_code`,
`province_code` nếu xác định được; đặt `building_status=PENDING`,
`location_status=EMPTY`, lat/long null. Chỉ thêm alias nếu đã đủ căn cứ
xác định tên gọi đó thuộc đúng building.

Nếu API trả `UNRESOLVED`, không tạo building, không tạo alias và không
cấp `building_id`.

### 5.2. Geocoder tìm được tọa độ

Cập nhật cùng building: - lat/long theo kết quả chọn. -
`location_source=PHOTON` hoặc `OSM`. - `location_status=PENDING`. -
`location_confirm_count=0`.

Tọa độ tạm có thể dùng cho lịch hẹn hiện tại. Không được đánh dấu
VERIFIED chỉ vì geocoder trả kết quả.

### 5.3. Phát hiện alias mới

Chỉ bổ sung alias từ kết quả `NORMALIZED`. Nếu building đã tồn tại và
tên mới được xác định đủ chắc chắn là cách gọi khác của chính building
đó:

- Tạo alias trỏ trực tiếp tới `building_id` hiện tại.
- Thêm alias ngay, không cần trạng thái `PENDING` hoặc bước Admin xác minh.
- Lưu `source`, `created_at` và `usage_count` để truy vết/thống kê.
- Không tạo building mới nếu đã đủ căn cứ xác định cùng thực thể.

Nếu kết quả là `UNRESOLVED` hoặc chưa đủ căn cứ gán tên mới cho building
nào, không tạo alias.

### 5.4. Admin nhập mới

CMS cho phép Admin tạo building kể cả khi API chưa từng phát hiện: -
Nhập tên. - Chọn building_type. - Chọn province/ward. - Chọn building
cha nếu có. - Nhập tọa độ. - Thêm alias. - Xác nhận danh tính/vị trí
theo quyền. - Đưa vào sử dụng trong Resolver.

## 6. Luồng C -- Xác nhận vị trí qua check-in

### 6.1. Dữ liệu gửi khi check-in

Khi cán bộ bấm Check-in, ứng dụng gửi: - `appointment_id` - `latitude`,
`longitude` GPS hiện tại - thời điểm check-in - `staff_id` nếu có

Backend phải lấy `building_id` từ lịch hẹn đã lưu, không tin
`building_id` do client tự truyền mà không đối chiếu.

### 6.2. Quy trình

1.  Xác thực lịch hẹn.
2.  Lấy `building_id` từ lịch.
3.  Kiểm tra appointment chưa được tính xác nhận.
4.  Lấy tọa độ hiện tại của building.
5.  Tính khoảng cách giữa GPS check-in và tọa độ building.
6.  Nếu trong ngưỡng: lưu check-in hợp lệ, tăng
    `location_confirm_count`.
7.  Nếu ngoài ngưỡng: lưu sự kiện nhưng không tăng bộ đếm, chuyển review
    nếu cần.
8.  Khi có 3 xác nhận hợp lệ từ 3 appointment khác nhau:
    `location_status=VERIFIED`.

### 6.3. Ngưỡng khoảng cách

Đề xuất ban đầu: - `<= 100m`: chấp nhận. - `100–200m`: có thể chấp nhận
theo cấu hình khu vực; giai đoạn đầu có thể dùng một ngưỡng chung 150m
hoặc 200m. - `> 200m`: không tự động tính xác nhận, đưa vào review.

GPS cán bộ có thể nằm ở cổng/sảnh chứ không đúng tâm tòa. Với mục tiêu
dẫn đường và ghim vị trí gần đúng, sai số 100--200m có thể chấp nhận.
Đây không phải đo đạc chính xác footprint công trình.

### 6.4. Một lịch hẹn = một xác nhận

-   Mỗi appointment được tính tối đa một lần.
-   Retry API không tăng bộ đếm lần hai.
-   Ba xác nhận phải đến từ ba appointment khác nhau.
-   Nếu có nhiều lần check-in cho một appointment, chỉ một lần được chọn
    làm xác nhận.
-   Lưu được lịch sử check-in, nhưng chỉ check-in hợp lệ mới tăng bộ
    đếm.

### 6.5. Building chưa có tọa độ

Nếu lat/long đang null: - Check-in đầu tiên có thể tạo tọa độ tạm từ GPS
và lưu PENDING. - Các check-in sau so sánh với vị trí tạm. - Khi đủ ba
appointment khác nhau và các tọa độ tạo thành một cụm phù hợp, chuyển
VERIFIED.

Không nên cố định mù quáng tọa độ đầu tiên nếu các check-in sau phân tán
xa. Nếu tọa độ không tạo thành cụm hợp lý, chuyển NEEDS_REVIEW.

### 6.6. Building có tọa độ Photon/OSM

-   Dùng geocoder làm mốc tạm.
-   Check-in trong ngưỡng được tính xác nhận.
-   Đủ ba lượt hợp lệ thì chuyển VERIFIED.
-   Nếu nhiều check-in tập trung ở vị trí khác xa geocoder, không cộng
    vào tọa độ cũ; đưa ra review/đề xuất hiệu chỉnh.

### 6.7. Building đã VERIFIED

Một check-in mới lệch xa không được tự động ghi đè tọa độ đã xác nhận.
Lưu sự kiện, đánh dấu bất thường và để Admin xem xét.

## 7. CMS -- Quản trị thư viện

CMS cần hỗ trợ:

-   Danh sách/tìm kiếm building theo tên, alias, ID, tỉnh, phường.
-   Tạo building mới.
-   Sửa tên chuẩn.
-   Thêm/sửa alias.
-   Chọn province/ward.
-   Chọn building cha.
-   Xem và chỉnh tọa độ trên bản đồ.
-   Xem nguồn tọa độ: ADMIN, PHOTON, OSM, CHECKIN.
-   Xem số lượt check-in hợp lệ.
-   Xem lịch sử check-in và khoảng cách.
-   Xác nhận thủ công.
-   Tạm ngừng building.
-   Gộp hai bản ghi trùng có kiểm soát.

### Xác nhận bởi Admin

Admin có quyền có thể xác nhận danh tính và/hoặc vị trí mà không cần chờ
ba check-in. Cần lưu `verified_by`, `verified_at`,
`verification_method=ADMIN`.

Admin có thể thêm tòa đã biết từ trước, nhập tọa độ và xác nhận trực
tiếp. Đây là nguồn xác thực thứ hai, độc lập với check-in.

### Chỉnh sửa

-   Đổi tên không đổi building_id.
-   Tên cũ có thể được giữ thành alias.
-   Chỉnh tọa độ phải lưu lịch sử trước/sau.
-   Admin có thể chuyển trạng thái về PENDING/NEEDS_REVIEW nếu phát hiện
    dữ liệu sai.
-   Không xóa lịch sử check-in đã dùng xác nhận.

## 8. Thiết kế bảng tối giản

**Quy ước khóa:** tất cả bảng dùng cột `id` kiểu `INT` làm khóa chính, tự tăng bằng `IDENTITY`; không sử dụng INT. Các khóa ngoại dùng `INT` và tham chiếu tới `building.id`. Tên `building_id` vẫn được giữ ở các bảng nghiệp vụ để thể hiện rõ quan hệ tới building.

Đề xuất 4 bảng nghiệp vụ và bổ sung các trường snapshot vào bảng
appointment hiện có.

### 8.1. `building`

  ---------------------------------------------------------------------------
  Cột                         Kiểu PostgreSQL         Ý nghĩa
  --------------------------- ----------------------- -----------------------
  `id`                         INT PK                 ID ổn định

  `name`                      VARCHAR(255)            Tên chuẩn/hiển thị

  `building_type`             VARCHAR(30)             PROJECT, COMPLEX,
                                                      BUILDING, BLOCK,
                                                      UNIT_BLOCK, OTHER

  `province_code`             VARCHAR(20)             Mã tỉnh/thành

  `province_name`             VARCHAR(150)            Tên tỉnh/thành

  `ward_code`                 VARCHAR(20)             Mã phường/xã

  `ward_name`                 VARCHAR(150)            Tên phường/xã

  `parent_building_id`        INT nullable FK        Dự án/khu/tòa cha nếu
                                                      có

  `latitude`                  NUMERIC(10,7) nullable  Vĩ độ đại diện

  `longitude`                 NUMERIC(10,7) nullable  Kinh độ đại diện

  `location_source`           VARCHAR(30)             ADMIN, PHOTON, OSM,
                                                      CHECKIN, OTHER

  `location_status`           VARCHAR(20)             EMPTY, PENDING,
                                                      VERIFIED, NEEDS_REVIEW

  `building_status`           VARCHAR(20)             PENDING, VERIFIED,
                                                      INACTIVE, MERGED

  `location_confirm_count`    INTEGER                 Số check-in hợp lệ

  `usage_count`               BIGINT                  Số lần được sử dụng

  `merged_into_building_id`   INT nullable FK           ID thay thế nếu MERGED

  `created_source`            VARCHAR(30)             API, ADMIN, IMPORT

  `verification_method`       VARCHAR(20)             ADMIN, CHECKIN

  `verified_at`               TIMESTAMPTZ             Thời điểm xác nhận

  `verified_by`               VARCHAR(100)            Người xác nhận

  `note`                      TEXT                    Ghi chú

  `created_at`                TIMESTAMPTZ             Ngày tạo

  `updated_at`                TIMESTAMPTZ             Ngày cập nhật
  ---------------------------------------------------------------------------

`parent_building_id` là quan hệ cha mặc định, đủ cho giai đoạn đầu. Chỉ
tách bảng relation riêng khi thật sự cần nhiều quan hệ phức tạp.

### 8.2. `building_alias`

  Cột                  Kiểu PostgreSQL   Ý nghĩa
  -------------------- ----------------- -----------------------------
  `id`                  INT PK      ID alias
  `building_id`        INT FK           Building đích
  `alias_raw`          VARCHAR(255)      Tên gốc
  `alias_normalized`   VARCHAR(255)      Tên chuẩn hóa
  `source`             VARCHAR(30)       API, ADMIN, IMPORT
  `usage_count`        BIGINT            Số lần quan sát
  `created_at`         TIMESTAMPTZ       Ngày tạo

### 8.3. `building_checkin`

  -------------------------------------------------------------------------
  Cột                       Kiểu PostgreSQL         Ý nghĩa
  ------------------------- ----------------------- -----------------------
  `id`                       INT PK            ID check-in

  `appointment_id`          VARCHAR(100)            Mã lịch hẹn

  `building_id`             INT FK                 Tòa lấy từ lịch hẹn

  `latitude`                NUMERIC(10,7)           GPS check-in

  `longitude`               NUMERIC(10,7)           GPS check-in

  `distance_meters`         NUMERIC(10,2) nullable  Khoảng cách tới tọa độ
                                                    thư viện lúc check-in

  `is_valid_confirmation`   BOOLEAN                 Có được tính xác nhận
                                                    không

  `status`                  VARCHAR(20)             ACCEPTED, OUT_OF_RANGE,
                                                    REVIEW, DUPLICATE

  `checked_in_at`           TIMESTAMPTZ             Thời gian

  `staff_id`                VARCHAR(100)            Cán bộ

  `note`                    TEXT                    Ghi chú
  -------------------------------------------------------------------------

Nếu mỗi appointment chỉ có một địa chỉ/tòa thì unique `appointment_id`
là đủ để chống tính trùng. Nếu một lịch có thể check-in nhiều lần, lưu
mọi sự kiện nhưng chỉ một sự kiện được tính confirmation.

### 8.4. `building_location_history` (khuyến nghị)

  -----------------------------------------------------------------------
  Cột                     Kiểu PostgreSQL         Ý nghĩa
  ----------------------- ----------------------- -----------------------
  `id`                     INT PK            ID lịch sử

  `building_id`           INT FK                 Tòa nhà

  `old_latitude`,         NUMERIC(10,7) nullable  Tọa độ cũ
  `old_longitude`                                 

  `new_latitude`,         NUMERIC(10,7) nullable  Tọa độ mới
  `new_longitude`                                 

  `source`                VARCHAR(30)             ADMIN, PHOTON, OSM,
                                                  CHECKIN

  `reason`                TEXT                    Lý do thay đổi

  `changed_by`            VARCHAR(100)            Người/hệ thống

  `created_at`            TIMESTAMPTZ             Thời điểm
  -----------------------------------------------------------------------

### 8.5. Bảng appointment hiện có

Bổ sung vào bảng lịch hẹn:

  Cột                 Kiểu                     Ý nghĩa
  ------------------- ------------------------ -------------------------
  `building_id`       INT nullable            Tòa được chuẩn hóa
  `latitude`          NUMERIC(10,7) nullable   Tọa độ snapshot
  `longitude`         NUMERIC(10,7) nullable   Tọa độ snapshot
  `location_source`   VARCHAR(30) nullable     Nguồn tọa độ
  `location_status`   VARCHAR(20) nullable     Trạng thái lúc gắn lịch

Không tạo lại bảng appointment nếu hệ thống đã có. Snapshot giúp lịch cũ
không tự đổi vị trí khi thư viện cập nhật.

## 9. DDL tham khảo -- PostgreSQL

```sql
CREATE TABLE building (
    id INT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    building_type VARCHAR(30) NOT NULL DEFAULT 'BUILDING',

    province_code VARCHAR(20),
    province_name VARCHAR(150),
    ward_code VARCHAR(20),
    ward_name VARCHAR(150),

    parent_building_id INT NULL REFERENCES building(id),

    latitude NUMERIC(10,7),
    longitude NUMERIC(10,7),
    location_source VARCHAR(30),
    location_status VARCHAR(20) NOT NULL DEFAULT 'EMPTY',
    building_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    location_confirm_count INTEGER NOT NULL DEFAULT 0,
    usage_count BIGINT NOT NULL DEFAULT 0,

    merged_into_building_id INT NULL REFERENCES building(id),

    created_source VARCHAR(30) NOT NULL DEFAULT 'API',
    verification_method VARCHAR(20),
    verified_at TIMESTAMPTZ,
    verified_by VARCHAR(100),
    note TEXT,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CHECK ((latitude IS NULL AND longitude IS NULL)
        OR (latitude IS NOT NULL AND longitude IS NOT NULL)),
    CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    CHECK (location_status IN ('EMPTY','PENDING','VERIFIED','NEEDS_REVIEW')),
    CHECK (building_status IN ('PENDING','VERIFIED','INACTIVE','MERGED')),
    CHECK (merged_into_building_id IS NULL OR merged_into_building_id <> id)
);

CREATE INDEX idx_building_ward_name ON building (ward_code, name);
CREATE INDEX idx_building_parent ON building (parent_building_id);
CREATE INDEX idx_building_status ON building (building_status, location_status);

CREATE TABLE building_alias (
    id INT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    building_id INT NOT NULL REFERENCES building(id),
    alias_raw VARCHAR(255) NOT NULL,
    alias_normalized VARCHAR(255) NOT NULL,
    source VARCHAR(30) NOT NULL DEFAULT 'API',
    usage_count BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_building_alias_normalized
    ON building_alias (alias_normalized);
CREATE INDEX idx_building_alias_building
    ON building_alias (building_id);

CREATE TABLE building_checkin (
    id INT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    appointment_id VARCHAR(100) NOT NULL UNIQUE,
    building_id INT NOT NULL REFERENCES building(id),
    latitude NUMERIC(10,7) NOT NULL,
    longitude NUMERIC(10,7) NOT NULL,
    distance_meters NUMERIC(10,2),
    is_valid_confirmation BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'REVIEW',
    checked_in_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    staff_id VARCHAR(100),
    note TEXT,
    CHECK (status IN ('ACCEPTED','OUT_OF_RANGE','REVIEW','DUPLICATE')),
    CHECK (latitude BETWEEN -90 AND 90),
    CHECK (longitude BETWEEN -180 AND 180)
);

CREATE INDEX idx_building_checkin_building
    ON building_checkin (building_id, checked_in_at);

CREATE TABLE building_location_history (
    id INT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    building_id INT NOT NULL REFERENCES building(id),
    old_latitude NUMERIC(10,7),
    old_longitude NUMERIC(10,7),
    new_latitude NUMERIC(10,7),
    new_longitude NUMERIC(10,7),
    source VARCHAR(30) NOT NULL,
    reason TEXT,
    changed_by VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

Lưu ý DDL: - Các bảng dùng `id INT GENERATED BY DEFAULT AS IDENTITY` làm khóa chính; khóa ngoại tham chiếu tới `building.id`. -
`appointment_id UNIQUE` phù hợp khi mỗi lịch chỉ có một building và một
lượt xác nhận. Nếu một lịch có nhiều sự kiện check-in, đổi sang lưu
event và bảo đảm chỉ một event được tính. - Khi tăng
`location_confirm_count`, dùng transaction/locking để tránh race
condition. - Giai đoạn đầu có thể tính khoảng cách bằng Haversine; chưa
cần PostGIS nếu chỉ có nhu cầu khoảng cách điểm--điểm.

## 10. Ví dụ dữ liệu theo các loại địa chỉ

Các ID/tọa độ sau chỉ là dữ liệu minh họa.

### 10.1. Chỉ có tên dự án/khu đô thị

Input: `Khu đô thị Green, phường X, Hà Nội`

`building`:

  --------------------------------------------------------------------------------------------------------------------
  building_id   name     building_type   ward_code   parent_building_id       latitude     longitude location_status
  ------------- -------- --------------- ----------- -------------------- ------------ ------------- -----------------
  1       Khu đô   PROJECT         WARD-X      null                   21.0123000   105.8123000 VERIFIED
                thị                                                                                  
                Green                                                                                

  --------------------------------------------------------------------------------------------------------------------

Nếu khu đô thị được quản lý như một thực thể thì có thể trả ID và tọa độ
đại diện của khu. Không coi đây là tọa độ của các tòa con.

### 10.2. Tên dự án + tên tòa

Input: `Tòa CT1, Khu đô thị Green, phường X, Hà Nội`

  ---------------------------------------------------------------------------------------------------
  building_id   name      building_type   ward_code   parent_building_id       latitude     longitude
  ------------- --------- --------------- ----------- -------------------- ------------ -------------
  1       Khu đô    PROJECT         WARD-X      null                   21.0123000   105.8123000
                thị Green                                                               

  2       CT1       BUILDING        WARD-X      1                21.0131000   105.8131000
  ---------------------------------------------------------------------------------------------------

Component BUILDING trả 2 và tọa độ CT1, không trả tọa độ khu đô
thị.

### 10.3. Một dự án có nhiều tòa

  ---------------------------------------------------------------------------------------------------
  building_id   name      building_type   ward_code   parent_building_id       latitude     longitude
  ------------- --------- --------------- ----------- -------------------- ------------ -------------
  1       Khu đô    PROJECT         WARD-X      null                   21.0123000   105.8123000
                thị Green                                                               

  2       CT1       BUILDING        WARD-X      1                21.0131000   105.8131000

  3       CT2       BUILDING        WARD-X      1                21.0141000   105.8141000

  4       CT3       BUILDING        WARD-X      1                      null          null
  ---------------------------------------------------------------------------------------------------

CT1, CT2, CT3 có ID riêng và tọa độ riêng. CT3 chưa có tọa độ thì trả
null dù dự án cha có tọa độ.

### 10.4. Tòa có đơn nguyên A/B

Nếu định vị độc lập:

  -------------------------------------------------------------------------------------------
  building_id   name       building_type   parent_building_id         latitude      longitude
  ------------- ---------- --------------- -------------------- -------------- --------------
  5       Tòa CT1    BUILDING        null                     21.0131000    105.8131000

  6       Đơn nguyên UNIT_BLOCK      5                  21.0131500    105.8131500
                A                                                              

  7       Đơn nguyên UNIT_BLOCK      5                  21.0132500    105.8132500
                B                                                              
  -------------------------------------------------------------------------------------------

Nếu A/B chỉ là khu nội bộ không cần tọa độ riêng, chỉ lưu tòa CT1.

### 10.5. Một tòa có nhiều cách nhập tên

`building`:

  building_id   name      ward_code       latitude     longitude
  ------------- --------- ----------- ------------ -------------
  8       GEMEK 2   WARD-Y        20.9981000   105.8121000

`building_alias`:

  building_id   alias_raw          alias_normalized
  ------------- ------------------ ------------------
  8       GEMEK 2            GEMEK 2
  8       GEMEK TOWER 2      GEMEK TOWER 2
  8       CC GEMEK2          CC GEMEK2
  8       Chung cư Gemek 2   CHUNG CU GEMEK 2

Tất cả alias đã được thêm hợp lệ đều trả 8.

### 10.6. Hai phường có tòa trùng tên

  ----------------------------------------------------------------------------------
  building_id   name       province_code   ward_code         latitude      longitude
  ------------- ---------- --------------- ----------- -------------- --------------
  9       CT1        PROV-01         WARD-A          21.0100000    105.8100000

  10       CT1        PROV-01         WARD-B          21.0200000    105.8200000
  ----------------------------------------------------------------------------------

Địa chỉ thuộc WARD-A phải match 9. Nếu không xác định được ward và
có nhiều CT1 phù hợp, trả mơ hồ thay vì chọn ngẫu nhiên.

### 10.7. Tòa mới do API phát hiện, chưa có tọa độ

Input: `Tòa CT9, Khu đô thị Green, phường X`

  -------------------------------------------------------------------------------------------------
  building_id   name      ward_code       latitude    longitude building_status   location_status
  ------------- --------- ----------- ------------ ------------ ----------------- -----------------
  11       CT9       WARD-X              null         null PENDING           EMPTY

  -------------------------------------------------------------------------------------------------

API vẫn trả `building_id=11`; lat/long null.

### 10.8. Photon/OSM bổ sung tọa độ tạm

  --------------------------------------------------------------------------------------------------------------
  building_id   name         latitude     longitude location_source   location_status     location_confirm_count
  ------------- -------- ------------ ------------- ----------------- ----------------- ------------------------
  11       CT9        21.0150000   105.8150000 PHOTON            PENDING                                  0

  --------------------------------------------------------------------------------------------------------------

Tọa độ có thể được gắn vào lịch hẹn hiện tại để hiển thị/dẫn đường. Chưa
được xem là tọa độ verified của thư viện.

### 10.9. Ba lịch hẹn xác nhận vị trí

  --------------------------------------------------------------------------------------
  appointment_id   building_id     distance_meters is_valid_confirmation   status
  ---------------- ------------- ----------------- ----------------------- -------------
  AP-001           11                      25 true                    ACCEPTED

  AP-002           11                      60 true                    ACCEPTED

  AP-003           11                      85 true                    ACCEPTED
  --------------------------------------------------------------------------------------

Sau ba appointment khác nhau hợp lệ:

  building_id     location_confirm_count location_status
  ------------- ------------------------ -----------------
  11                              3 VERIFIED

Từ đó tọa độ được dùng như vị trí đã xác nhận trong Resolver.

### 10.10. Check-in ngoài ngưỡng

Nếu tọa độ thư viện cách GPS check-in 450m: - Lưu check-in. -
`status=OUT_OF_RANGE`. - `is_valid_confirmation=false`. - Không tăng bộ
đếm. - Không tự ghi đè tọa độ. - Đưa vào CMS/review để xác định geocoder
sai hay check-in sai địa điểm.

### 10.11. Căn hộ/phòng dùng tọa độ tòa

Input: `Căn 1804, tòa CT2, Khu đô thị Green, phường X, Hà Nội`

Response minh họa:

``` json
{
  "components": [
    {"type": "UNIT", "value": "Căn 1804"},
    {
      "type": "BUILDING",
      "value": "CT2",
      "building_id": "3",
      "latitude": 21.0141000,
      "longitude": 105.8141000,
      "location_status": "VERIFIED"
    },
    {"type": "PROJECT", "value": "Khu đô thị Green"},
    {"type": "WARD", "value": "Phường X"}
  ],
  "location": {
    "latitude": 21.0141000,
    "longitude": 105.8141000,
    "location_level": "BUILDING",
    "note": "Tọa độ đại diện tòa nhà, không phải vị trí chính xác của căn hộ."
  }
}
```

Đây là kết quả đúng với nghiệp vụ: giữ thông tin căn hộ để cán bộ tìm
đúng nhà, dùng tọa độ tòa để điều phối.

## 11. API gợi ý

### 11.1. Chuẩn hóa địa chỉ

Request:

``` json
{
  "address": "Căn 1804, tòa CT2, Khu đô thị Green, phường X, Hà Nội"
}
```

Response khi có tọa độ verified:

``` json
{
  "status": "NORMALIZED",
  "components": [
    {
      "type": "BUILDING",
      "value": "CT2",
      "building_id": "3",
      "latitude": 21.0141000,
      "longitude": 105.8141000,
      "building_status": "VERIFIED",
      "location_status": "VERIFIED",
      "location_source": "CHECKIN"
    }
  ],
  "location": {
    "latitude": 21.0141000,
    "longitude": 105.8141000,
    "level": "BUILDING"
  }
}
```

Response khi building mới chưa có tọa độ:

``` json
{
  "status": "NORMALIZED",
  "components": [
    {
      "type": "BUILDING",
      "value": "CT9",
      "building_id": "11",
      "latitude": null,
      "longitude": null,
      "building_status": "PENDING",
      "location_status": "EMPTY"
    }
  ],
  "location": null
}
```

### 11.2. Lưu tọa độ geocoder

Appointment Service có thể gọi Photon/OSM rồi gửi kết quả về API nội bộ:

``` json
{
  "building_id": "11",
  "latitude": 21.0150000,
  "longitude": 105.8150000,
  "source": "PHOTON",
  "provider_reference": "optional-result-id"
}
```

Backend kiểm tra building, tọa độ và lưu trạng thái PENDING. Client
không được tự yêu cầu đặt location_status=VERIFIED.

### 11.3. Check-in

Request:

``` json
{
  "appointment_id": "AP-001",
  "latitude": 21.0151000,
  "longitude": 105.8151000,
  "checked_in_at": "2026-12-18T09:30:00+07:00"
}
```

Backend lấy building_id từ appointment, tính khoảng cách, ghi check-in,
chống trùng và cập nhật bộ đếm.

## 12. Logic xác nhận tham khảo

``` pseudo
function processCheckin(appointmentId, gpsLat, gpsLon):
    appointment = getAppointment(appointmentId)
    if appointment is invalid:
        reject

    building = getBuilding(appointment.buildingId)

    if appointment already counted:
        return DUPLICATE

    if building has no coordinates:
        save GPS as provisional location
        save this appointment as first valid check-in
        set location_status = PENDING
        set location_confirm_count = 1
        return ACCEPTED

    distance = calculateDistance(
        building.latitude,
        building.longitude,
        gpsLat,
        gpsLon
    )

    if distance <= configuredThreshold:
        save accepted check-in
        increment location_confirm_count

        if location_confirm_count >= 3:
            set location_status = VERIFIED

        return ACCEPTED

    save check-in as OUT_OF_RANGE
    do not increment count
    return OUT_OF_RANGE
```

Đây là logic nền. Trường hợp building chưa có tọa độ cần kiểm tra các
check-in có tạo thành một cụm hợp lý hay không; không xác nhận chỉ dựa
trên ba điểm bất kỳ.

### Chọn tọa độ đại diện

-   Nếu có tọa độ Photon/OSM: giữ làm mốc tạm khi các check-in nằm trong
    ngưỡng; không cần dịch chuyển tọa độ liên tục.
-   Nếu chưa có tọa độ: có thể dùng cụm GPS check-in để tạo tọa độ tạm;
    sau ba lượt phù hợp thì xác nhận.
-   Nếu các điểm phân tán xa: `NEEDS_REVIEW`.
-   Nếu building đã VERIFIED, check-in lệch xa không được tự động ghi đè
    tọa độ.

## 13. Quy tắc Resolver

Resolver sử dụng dữ liệu tin cậy khi:

- `building_status=VERIFIED`.
- Alias được tạo từ kết quả `NORMALIZED` và đủ căn cứ gán đúng building.
- Ward/province và ngữ cảnh không mâu thuẫn.

Nếu building đã xác nhận danh tính nhưng chưa có tọa độ: - Vẫn có thể
trả `building_id`. - Lat/long trả null. - Appointment Service có thể thử
geocoding và lưu tọa độ tạm.

Candidate PENDING có thể được tra cứu nội bộ để tránh tạo trùng, nhưng
không được coi là dictionary chính thức. Không tự merge candidate với
building hiện có chỉ vì tên gần giống.

## 14. Các quy tắc nghiệp vụ cần khóa

1.  Mỗi tòa/công trình định vị độc lập có một building_id.
2.  CT1 và CT2 có ID, tọa độ riêng.
3.  `ward_code` và `province_code` được dùng để phân biệt tòa trùng tên.
4.  Alias là nhiều cách gọi của cùng một building, không phải building
    mới.
5.  API chuẩn hóa tạo candidate nhưng không tự xác nhận.
6.  Photon/OSM chỉ cung cấp tọa độ PENDING.
7.  Lịch hẹn được phép dùng tọa độ tạm theo chính sách vận hành.
8.  Một appointment chỉ được tính tối đa một xác nhận.
9.  Ba appointment khác nhau có check-in hợp lệ thì location VERIFIED.
10. Check-in ngoài ngưỡng không tăng bộ đếm, không tự ghi đè tọa độ.
11. Admin có thể tạo, sửa và xác nhận thủ công qua CMS.
12. Đổi tên không đổi building_id.
13. Tọa độ cha không được gán tự động cho con.
14. Căn hộ/phòng dùng tọa độ đại diện tòa, không cần geocode riêng.
15. `usage_count` không phải bộ đếm xác nhận vị trí.
16. Lịch hẹn lưu snapshot tọa độ để tránh thay đổi ngoài ý muốn.

## 15. Tình huống kiểm thử

  ------------------------------------------------------------------------
                            \# Tình huống            Kết quả mong đợi
  ---------------------------- --------------------- ---------------------
                             1 Chỉ có tên khu đô thị Có thể trả ID/tọa độ
                                                     khu nếu được quản lý;
                                                     không gán cho tòa con

                             2 Dự án + CT1           Match đúng CT1 trong
                                                     dự án

                             3 Dự án có CT1/CT2      ID và tọa độ riêng

                             4 CT1 ở hai ward        Phân biệt bằng
                                                     ward_code

                             5 Alias mới hợp lệ      Cùng trả một
                                                     building_id


                             7 Building mới không    Có ID, tọa độ null
                               geocode được          

                             8 Photon/OSM có kết quả Lưu tọa độ PENDING và
                                                     nguồn

                             9 Ba lịch check-in hợp  Location VERIFIED
                               lệ                    

                            10 Retry check-in cùng   Không tăng count lần
                               lịch                  hai

                            11 Check-in ngoài ngưỡng OUT_OF_RANGE, không
                                                     tăng count

                            12 Building đã verified  Không tự ghi đè tọa
                               có điểm lệch xa       độ

                            13 Admin tạo và xác nhận Được dùng theo quyền
                                                     Admin

                            14 Admin đổi tên         Giữ building_id, có
                                                     thể giữ tên cũ làm
                                                     alias

                            15 Căn hộ khác nhau cùng Dùng tọa độ đại diện
                               tòa                   tòa

                            16 Đơn nguyên có vị trí  ID và tọa độ riêng
                               độc lập               

                            17 A/B chỉ là phân khu   Không bắt buộc tạo
                               nội bộ                building riêng
  ------------------------------------------------------------------------

## 16. Cấu hình ban đầu đề xuất

  -----------------------------------------------------------------------
  Nội dung                            Giá trị khởi đầu
  ----------------------------------- -----------------------------------
  Số lượt xác nhận tự động            3 appointment khác nhau

  Số lần tính trên một appointment    Tối đa 1

  Ngưỡng khoảng cách                  150m mặc định, cấu hình được trong
                                      khoảng 100--200m

  Photon/OSM                          Lưu PENDING

  Admin                               Có thể xác nhận thủ công theo quyền

  Tọa độ lịch hẹn                     Lưu snapshot

  Địa chỉ căn hộ/phòng                Dùng tọa độ tòa

  Phân biệt tòa trùng tên             province_code + ward_code + project
                                      context

  Resolver sử dụng                    Building VERIFIED và alias đã được
                                      thêm từ kết quả NORMALIZED

  Tọa độ Resolver trả                 Chỉ trả vị trí VERIFIED; nếu chưa
                                      có thì null
  -----------------------------------------------------------------------

## 17. Lộ trình triển khai

### Giai đoạn 1 -- Tối thiểu

-   Tạo `building`, `building_alias`.
-   Bổ sung building_id và tọa độ snapshot vào appointment.
-   Resolver tra cứu building đã xác nhận.
-   Chỉ tạo candidate khi kết quả `NORMALIZED` và đủ căn cứ nhận diện BUILDING.
-   CMS thêm/sửa building và tọa độ.
-   Appointment Service gọi Photon/OSM và lưu tọa độ tạm.

### Giai đoạn 2 -- Check-in xác nhận

-   Tạo `building_checkin`.
-   Gửi GPS khi cán bộ check-in.
-   Tính khoảng cách và chống trùng appointment.
-   Đủ ba lượt hợp lệ thì VERIFIED.
-   CMS xem số lượt và lịch sử xác nhận.

### Giai đoạn 3 -- Quản trị chất lượng

-   Lưu lịch sử tọa độ.
-   Xử lý alias/candidate trùng và merge.
-   Dashboard building chưa có tọa độ hoặc có nhiều check-in lệch.
-   Đồng bộ thay đổi ward/province code.

## 18. Kết luận

Building Library nên là danh mục thực thể tòa nhà gắn với tọa độ đại
diện phục vụ điều phối lịch khám tại nhà, không phải hệ thống định vị
từng căn hộ.

Ba luồng được tách rõ: 1. **Chuẩn hóa:** Tra cứu thư viện; có dữ liệu
verified thì trả building_id và tọa độ; chưa có thì tạo candidate và cấp
ID. 2. **Bổ sung:** Photon/OSM có thể cung cấp tọa độ tạm PENDING; lịch
hẹn được dùng tạm theo chính sách. 3. **Xác nhận:** Ba lịch hẹn khác
nhau có check-in hợp lệ trong ngưỡng thì xác nhận vị trí; Admin CMS cũng
có thể thêm mới, chỉnh sửa và xác nhận thủ công.

Mỗi thực thể định vị độc lập có building_id, ward_code và tọa độ riêng.
Các căn hộ/phòng trong cùng tòa sử dụng tọa độ đại diện của tòa, chấp
nhận sai số phù hợp với nghiệp vụ. Mô hình tối thiểu gồm `building`,
`building_alias`, `building_checkin`, `building_location_history` và các
trường snapshot trên bảng appointment hiện có.
