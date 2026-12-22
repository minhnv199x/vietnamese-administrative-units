# Thư viện tòa nhà — Giai đoạn 2: Quan hệ cha–con

**Ngày:** 18/12/2026  
**Trạng thái:** Triển khai  
**Tham chiếu:** `doc/building_library_architecture_v4.md` §2.1–2.3, §10  
**Phase 1:** `building-library-phase1-match-create-spec.md` (identity, alias, match_key vẫn giữ)

Không làm check-in / Photon / CMS.

---

## Mục tiêu

Một địa chỉ có thể nhắc nhiều cấp công trình. Thư viện phải:

1. Tạo / tìm **từng cấp** thành bản ghi `building` riêng (không gộp CT2A với HBI).
2. Gắn `parent_building_id` khi cùng một request có cấp cha và cấp con.
3. Phân biệt tòa trùng mã khi **cùng phường nhưng khác cha** (CT1 của KĐT Green ≠ CT1 của KĐT khác).
4. Không đổi kết quả chuẩn hóa VADS (status, câu địa chỉ, component text).
5. Trả **một** `selectedBuilding` cho lịch hẹn: ưu tiên tòa, rồi cụm, rồi KĐT; lat/long chỉ khi location VERIFIED. Không copy tọa độ cha sang con.

---

## Cấp bậc (cha = số nhỏ hơn)

| Rank | Nguồn VADS | `building_type` | Vai trò |
|-----:|------------|-----------------|---------|
| 10 | `URBAN_AREA` | `PROJECT` | Khu đô thị / dự án |
| 20 | `BUILDING` nhãn Chung cư | `COMPLEX` | Cụm chung cư |
| 30 | `BUILDING` Tòa / `TOWER` | `BUILDING` | Tòa / tháp |
| 40 | `BLOCK` | `BLOCK` | Khối / block |
| 50 | `STAIRCASE` (Đơn nguyên / Cầu thang) | `UNIT_BLOCK` | Đơn nguyên |

Bỏ qua: sảnh, cổng (`building_access`), căn hộ, tầng, phòng.  
`SUBDIVISION` chưa tạo building (phân khu nội bộ).

Cha của một node = node đã resolve trong **cùng request**, rank **lớn nhất mà vẫn nhỏ hơn** rank của nó.

Ví dụ:

```
Khu đô thị Nam An Khánh     parent = null
Chung cư HBI                parent = KĐT (nếu có)
Tòa CT2A                    parent = HBI (nếu có) else KĐT
Khối A                      parent = Tòa
Đơn nguyên 3                parent = Tòa
```

---

## Match (cùng `ward_code`)

Thứ tự: alias → `match_key` (Phase 1), **lọc theo cha**:

- Request **có cha P**: chỉ nhận building `parent_building_id` = P hoặc đang null (sẽ gắn P).
- Request **không có cha**:
  - Ưu tiên bản `parent` null (mồ côi Phase 1).
  - Nếu không còn mồ côi mà đúng **một** bản đã có cha → dùng bản đó.
  - Nhiều bản cùng key khác cha → **mơ hồ**, không gắn, không tạo thêm.

Không ghi đè `parent_building_id` đã khác P. Nếu con đã thuộc cha khác → không gắn id cho component đó.

Gắn cha: chỉ khi `parent_building_id` đang null.

---

## Cổng tạo

- Rank 10–20 (KĐT / cụm): giữ Phase 1 (`match_key` dài ≥ 2 và có chữ).
- Rank 30 (tòa): có ít nhất một chữ (`B`, `CT2A`).
- Rank 40–50 (`A`, `3`): **chỉ tạo nếu request có cha**. Cho phép key 1 ký tự / chỉ số. Không tạo `Khối A` mồ côi.

---

## Acceptance

Phường: An Khánh `09877` (trừ case khác phường).

| Mã | Input (ý) | Phải ra |
|----|-----------|---------|
| P1 | Tòa CT2A + Chung cư HBI | 2 building; CT2A.parent = HBI |
| P2 | CT2A + HBI + KĐT | CT2A→HBI, HBI→KĐT |
| P3 | Đơn nguyên 3 + Tòa CT3 + KĐT | chuỗi 3 cấp |
| P4 | Khối A + Tòa tháp B | Khối A.parent = tháp B |
| P5 | Tòa CT1 + KĐT Green, rồi Tòa CT1 + KĐT Other | 2 CT1 khác id, khác parent |
| P6 | Gọi lại P1 | cùng id, parent không đổi |
| P7 | Chỉ Chung cư HBI | 1 building, parent null |
| P8 | Sảnh | không tạo sảnh |
| P9 | NORMALIZED | câu chuẩn không đổi |
| P10 | Gemek 2 + KĐT | 1 gemek2; parent = KĐT |

Phase 1 A–I vẫn đúng về **cùng một tòa thật = một id**; số bản ghi có thể tăng vì thêm cấp KĐT/cụm.
