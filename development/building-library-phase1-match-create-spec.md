# Thư viện tòa nhà — Giai đoạn 1: Cách tìm và tạo tòa

**Ngày:** 18/12/2026  
**Trạng thái:** Đã triển khai — acceptance A–I trong `BuildingLibraryPhase1AcceptanceTest`  
**Tham chiếu:** `doc/building_library_architecture_v4.md`

---

## Mục tiêu giai đoạn này

Sau khi chuẩn hóa địa chỉ **thành công** (`NORMALIZED`), hệ thống:

1. **Tìm** xem tòa này đã có trong thư viện chưa → gắn mã tòa (`building_id`).
2. **Chưa có** thì **tạo mới** (trạng thái chờ xác nhận, chưa có tọa độ).
3. **Đã tìm thấy** mà cách gọi khác với tên đã lưu → **thêm cách gọi** (alias), vẫn cùng một mã tòa.

**Chưa làm trong giai đoạn này:**

- Dùng thư viện để giúp máy nhận diện địa chỉ lúc đang parse.
- Màn hình quản trị / xác nhận tay.
- Lấy tọa độ từ Photon / check-in.

---

## Ý chính cần nhớ

### Một tòa thật = một mã

Cùng một tòa ở cùng một phường, dù gõ khác nhau, phải ra **cùng một mã**:

- Gemek 2  
- GEMEK2  
- Gemek TOWER 2  
- Chung cư Gemek 2  
- Tòa Gemek 2  

→ **một** bản ghi tòa, nhiều cách gọi.

**Không được** tách thành nhiều tòa chỉ vì:

- Gõ “Tòa …” hay “Chung cư …”  
- Hoa/thường, có dấu/không dấu, có/không khoảng trắng  

### Hai cách tìm

1. **Khớp đúng cách gọi đã lưu** (chuỗi đã chuẩn hóa của alias).  
2. **Khớp “tên lõi” của tòa** trong cùng phường (bỏ nhãn Tòa/Chung cư; gom khoảng trắng; bỏ chữ nhiễu `tower` / `tháp` trong tên).

Ví dụ tên lõi:

| Tên máy nhận được | Tên lõi dùng để tìm |
|-------------------|---------------------|
| Gemek 2 | gemek2 |
| GEMEK2 | gemek2 |
| Gemek TOWER2 | gemek2 |
| CT1 | ct1 |

**Không** lấy “Tòa” / “Chung cư” vào tên lõi.  
**Không** gộp hai tòa đã có sẵn chỉ vì tên hơi giống (cấm đoán mò).

---

## Khi nào mới xét thư viện?

Chỉ khi:

- Kết quả chuẩn hóa là **thành công**, và  
- Không có cảnh báo chặn chuẩn hóa.

Chỉ xét phần **tòa / tháp**.  
**Bỏ qua** sảnh, cổng (không phải tòa định vị độc lập).

---

## Cách tìm (làm lần lượt)

Trong cùng **mã phường** của request:

### Bước 1 — Đã từng lưu cách gọi này chưa?

So khớp cách gọi (đã chuẩn hóa) với bảng alias.

- Đúng **một** tòa → dùng tòa đó.  
- **Nhiều** tòa khác nhau → **mơ hồ**: không gắn mã, không tạo mới.  
- Không thấy → sang bước 2.

### Bước 2 — Cùng tên lõi trong phường?

- Đúng **một** tòa → dùng tòa đó.  
- Nhiều bản **đã xác nhận** → mơ hồ, dừng.  
- Nhiều bản **chờ xác nhận**, không có bản đã xác nhận → lấy bản **cũ nhất** (tránh tạo trùng).  
- Không thấy → sang bước tạo mới (nếu đủ điều kiện).

### Bước 3 — Theo khu đô thị cha

**Chưa làm** giai đoạn này.

---

## Khi nào được tạo tòa mới?

Chỉ khi:

1. Chuẩn hóa thành công, không bị chặn.  
2. Không bị mơ hồ ở bước tìm.  
3. Chưa tìm thấy tòa.  
4. Tên lõi **đủ dùng**:
   - dài từ 2 ký tự trở lên, và  
   - có ít nhất **một chữ cái**  
   → **không** tạo tòa từ mảnh vụn kiểu chỉ còn số `2`.

Tòa mới:

- Trạng thái tòa: **chờ xác nhận**  
- Tọa độ: **trống**  
- Lưu thêm **một cách gọi** đầu tiên  

Khi đã tìm thấy tòa: nếu cách gọi hiện tại chưa có trong danh sách → **thêm cách gọi**.

---

## Trả về cho API

Trên phần tòa trong kết quả:

- Có mã tòa khi tìm thấy hoặc tạo mới.  
- Có tọa độ **chỉ khi** vị trí đã được xác nhận.  
- **Không** đổi kết quả chuẩn hóa địa chỉ (trạng thái, câu địa chỉ chuẩn, các thành phần VADS).

---

## Bộ kiểm thử bắt buộc (phải đạt hết)

Phường thử: An Khánh (`09877`).

### Nhóm A — Nhiều cách gọi, một tòa

| Mã | Làm gì | Phải ra |
|----|--------|---------|
| A1 | Gọi “Tòa Gemek 2” rồi “Chung cư Gemek 2” | Cùng mã tòa; chỉ 1 bản ghi tòa; từ 2 cách gọi trở lên |
| A2 | “Tòa GEMEK2” rồi “Tòa Gemek 2” | Cùng mã; 1 bản ghi |
| A3 | “Tòa Gemek 2” rồi “Tòa Gemek TOWER2” | Cùng mã; tên lõi `gemek2` |
| A4 | Có sẵn tòa đã xác nhận tên lõi gemek2; gọi biến thể Gemek | Gắn đúng tòa sẵn có; không tạo thêm |

### Nhóm B — Không tách vì Tòa / Chung cư

| Mã | Phải ra |
|----|---------|
| B1 | Không tồn tại 2 bản ghi cùng tên lõi gemek2 chỉ khác kiểu “Tòa” / “Chung cư” |

### Nhóm C — Hai phường cùng tên tòa

| Mã | Phải ra |
|----|---------|
| C1 | CT1 ở phường khác không bị nhầm với CT1 ở An Khánh |

### Nhóm D — Tạo mới và gọi lại

| Mã | Phải ra |
|----|---------|
| D1 | “Tòa CT9…” gọi 2 lần → cùng mã; chỉ 1 bản ghi chờ xác nhận |
| D2 | Địa chỉ chuẩn hóa thất bại / không có tòa → không ghi thư viện |

### Nhóm E — Không tạo rác

| Mã | Phải ra |
|----|---------|
| E1 | Value chỉ còn `2` → **không** tạo tòa |
| E2 | Value `Gemek` (không có số 2) → **không** bắt buộc gộp với Gemek 2; có thể tạo riêng nếu đủ cổng tên lõi |
| E3 | “Tòa CT1” → được tạo / tìm bình thường |

### Nhóm F — Mơ hồ

| Mã | Phải ra |
|----|---------|
| F1 | Hai tòa đã xác nhận cùng tên lõi trong một phường → không gắn mã, không tạo thêm |
| F2 | Hai bản chờ xác nhận cùng tên lõi → lấy bản cũ hơn; không tạo thêm |

### Nhóm G — Bỏ sảnh

| Mã | Phải ra |
|----|---------|
| G1 | Có “Sảnh A” → không tạo tòa kiểu sảnh |

### Nhóm H — Không làm hỏng chuẩn hóa

| Mã | Phải ra |
|----|---------|
| H1 | Trạng thái và câu địa chỉ chuẩn **không đổi**; thư viện chỉ thêm mã tòa / tọa độ (nếu có) |

### Nhóm I — Tọa độ

| Mã | Phải ra |
|----|---------|
| I1 | Tòa đã xác nhận + vị trí đã xác nhận → có lat/lng |
| I2 | Tòa đã xác nhận nhưng chưa có vị trí → có mã tòa, không có lat/lng |
| I3 | Tòa mới chờ xác nhận → không có lat/lng |

---

## Dữ liệu test cũ trên DB

Các bản ghi Gemek bị tách nhầm trước đây (nhiều id, tên lõi `gemek2` / `gemektower2` / `2`…) cần **xóa hoặc gộp tay** trước khi thử lại — không dùng để chấm rule mới.

---

## Cần bạn duyệt trước khi sửa code

Trả lời giúp các ý sau (đồng ý / sửa):

1. Một tòa thật không tách vì “Tòa” hay “Chung cư”.  
2. Trong tên lõi chỉ bỏ thêm chữ nhiễu `tower` / `tháp` (muốn thêm từ khác thì ghi rõ).  
3. Không tạo tòa nếu tên lõi quá yếu (ví dụ chỉ còn số `2`).  
4. Chưa tìm theo khu đô thị cha trong giai đoạn này.  
5. Bộ kiểm thử A–I ở trên là điều kiện “xong phần tìm/tạo”.

Sau khi bạn chốt → mới viết test A–I và sửa code cho khớp.
