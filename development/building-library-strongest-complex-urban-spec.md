# Thư viện tòa nhà — Chọn bản ghi mạnh nhất cho KĐT và chung cư

**Ngày:** 22/12/2026  
**Trạng thái:** Đã triển khai  
**Phạm vi đã chốt:** chỉ KĐT (`URBAN_AREA` / `PROJECT`) và chung cư (`BUILDING` nhãn Chung cư / `COMPLEX`)  
**Không đổi:** VADS parse, status `NORMALIZED`, câu địa chỉ chuẩn

---

## Vấn đề

Trong một phường, cùng một khu đô thị hoặc cùng một chung cư có thể bị thư viện tách thành nhiều bản ghi vì tên đầu vào khác nhau (`Mỗ Lao` / `Mỗ Lao Hà Đông`, hoặc cùng cụm `TSQ` bị gắn hai cha khác nhau).

Địa chỉ chỉ ghi tòa + chung cư, không ghi KĐT, là hợp lệ. Hiện tại khi `Chung cư TSQ` khớp hai bản khác cha, thư viện coi là mơ hồ và không trả `buildingId`.

Tòa mã ngắn (`CT1`, `T2B`, `A`) thì khác: cùng một phường có thể có nhiều tòa thật trùng mã, mỗi tòa thuộc một chung cư/KĐT khác. Không được chọn đại một bản khi request không có cha.

## Mục tiêu

1. Request không kèm KĐT vẫn lấy được `buildingId` của chung cư / KĐT khi thư viện đã có các bản trùng tên trong cùng phường.
2. Nếu cùng request có chung cư đã resolve, tòa mã ngắn được tìm trong đúng cha đó.
3. Tòa mã ngắn đứng một mình, đang có nhiều cha, vẫn để trống ID.
4. Không tạo thêm bản ghi mới khi đã có các bản trùng để chọn.

## Ngoài phạm vi

- Không gộp / xóa bản ghi trùng trong DB.
- Không đổi `match_key` để tự gộp `molao` với `molaohadong`.
- Không fuzzy-match tên.
- Không chọn bản mạnh nhất cho `BUILDING`/`TOWER` mã ngắn, `BLOCK`, `UNIT_BLOCK`.

Hệ quả còn lại: câu vẫn ghi `KĐT Mỗ Lao Hà Đông` tiếp tục khớp project `molaohadong` nếu bản đó đã tồn tại. Spec này cứu các địa chỉ **không ghi KĐT**, hoặc ghi đúng tên lõi đã có nhiều bản **cùng** `match_key`.

## Khi nào áp dụng

Chỉ sau VADS `NORMALIZED`, không có warning chặn, component value sạch.

Áp dụng chọn mạnh nhất khi **đồng thời**:

- Node đang xét là rank KĐT (`RANK_URBAN`) hoặc chung cư (`RANK_COMPLEX`).
- Request **không** resolve được cha cho node đó (`parentId == null`).
- Cùng `ward_code`, bước alias hoặc `match_key` ra **từ 2 bản ghi trở lên**.

Không áp dụng khi:

- Node là tòa / tháp / khối / đơn nguyên.
- Request đã có cha: giữ lọc theo cha như Phase 2.

## Cách chọn bản mạnh nhất

Trong tập ứng viên đã lọc:

1. `building_status = VERIFIED` thắng `PENDING`.
2. Cùng nhóm trạng thái: `usage_count` cao hơn thắng.
3. Vẫn hòa: `id` nhỏ hơn thắng (bản tạo trước, ổn định khi gọi lại).

Luôn chọn được đúng một bản. Không trả mơ hồ, không tạo mới.

`INACTIVE` / `MERGED` vẫn không vào tập tìm, giữ như hiện tại.

## Lọc cha giữ nguyên phần an toàn

Request **có cha P**:

- Chỉ nhận building `parent_building_id = P` hoặc đang `null`.
- Không chọn bản đang thuộc cha khác P.

Request **không có cha**:

- Nếu còn bản mồ côi (`parent` null): chỉ xét các bản mồ côi. Một bản thì dùng; nhiều bản thì chọn mạnh nhất trong nhóm mồ côi.
- Nếu không còn mồ côi:
  - KĐT / chung cư: chọn mạnh nhất trong mọi bản cùng khóa.
  - Tòa / khối / đơn nguyên: giữ rule cũ — đúng một bản thì dùng; nhiều bản khác cha thì không gắn ID.

## Luồng ví dụ

Input: `Căn hộ 1805, Tòa T2B, Chung cư TSQ`, ward `09556`, không có KĐT.

1. Resolve `Chung cư TSQ` (`RANK_COMPLEX`, không cha).
2. Khớp `2116` (usage cao, cha Mỗ Lao) và `36486` (cha Mỗ Lao Hà Đông).
3. Chọn `2116`.
4. Resolve `Tòa T2B` với cha `2116`.
5. Lọc T2B thuộc `2116` → `5489`.
6. `selectedBuilding` = T2B `5489`.

Input: `Tòa CT1` cùng phường, 58 bản CT1 khác cha, không có chung cư/KĐT:

- Không gắn `buildingId`.
- Không tạo CT1 mới.

Input: `Tòa CT1, Khu đô thị Green`:

- Có cha Green → gắn CT1 của Green, như Phase 2.

## Thành phần sửa

- `BuildingLibraryService.match` / `filterByParent` / `chooseHit`
- Truyền rank vào bước match để biết node là KĐT/chung cư hay tòa
- Test Phase 1 F1: hai VERIFIED cùng khóa hiện đang không gắn ID. Với **chung cư/KĐT**, F1 đổi thành chọn bản mạnh nhất. Với **tòa**, F1 giữ không gắn nếu hai bản khác cha và request không có cha. F1 hiện seed `Tòa CT1` nên vẫn thuộc nhóm tòa, giữ nguyên kỳ vọng cũ nếu hai bản CT1 không có cha.

`chooseHit` hiện tại (một VERIFIED thắng; nhiều VERIFIED thì bỏ; nhiều PENDING thì lấy id cũ hơn) vẫn dùng cho tòa. KĐT/chung cư dùng comparator mạnh nhất ở trên, kể cả khi có nhiều VERIFIED.

## Kiểm thử bắt buộc

| Mã | Việc làm | Phải ra |
|----|----------|---------|
| S1 | Seed 2 chung cư `TSQ` khác cha, usage khác nhau. Gọi `Chung cư TSQ` | Gắn bản usage cao hơn; không tạo thêm |
| S2 | Như S1, gọi `Tòa T2B, Chung cư TSQ`, mỗi TSQ có một T2B con | TSQ mạnh nhất; T2B là con của TSQ đó; selected = T2B |
| S3 | Seed 2 KĐT cùng `match_key`, gọi tên KĐT đó không kèm cấp khác | Gắn KĐT mạnh nhất |
| S4 | Seed 2 `Tòa CT1` khác cha. Gọi `Tòa CT1` | Không gắn ID; không tạo thêm |
| S5 | Như S4, gọi `Tòa CT1, KĐT Green` | Gắn CT1 của Green |
| S6 | Hai chung cư TSQ, một VERIFIED usage thấp, một PENDING usage cao | Chọn VERIFIED |
| S7 | Hai bản cùng usage, cùng PENDING | Chọn id nhỏ hơn |
| S8 | Gọi lại S1 | Cùng `buildingId` |
| S9 | P5 CT1 Green / CT1 Blue | Vẫn hai tòa khác parent |
| S10 | NORMALIZED | Câu chuẩn và status không đổi |

## Dữ liệu sống để đối chiếu sau khi làm

Phường `09556`:

- `Chung cư TSQ` → `2116`
- `Căn hộ 1805, Tòa T2B, Chung cư TSQ` → selected T2B `5489`, parent `2116`
- `Tòa CT1` → không ID nếu vẫn còn nhiều CT1 khác cha

## Không làm trong bước này

- Merge `4309` vào `2014`, `36486` vào `2116`
- Cắt hậu tố `Hà Đông` khỏi tên KĐT
- Đổi API response ngoài việc bắt đầu trả `buildingId` ở các case S1–S3
