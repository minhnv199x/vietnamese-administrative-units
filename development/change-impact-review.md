# Change impact review (agent proposals)

**Baseline:** eval-data6-v1.0.13  
**Candidate:** eval-data6-refactor-phase1  
**Note:** Labels below are **agent proposals**, not ground truth. P0 rows need human review (plan v1.1 §Giai đoạn 1).

## Totals (changed rows only)

| Group | Count |
|-------|------:|
| CORRECTION (proposed) | 222 |
| REGRESSION (proposed) | 76 |
| PRESERVATION_IMPROVEMENT | 917 |
| STATUS_ONLY | 1 |
| UNVERIFIED | 195 |
| **Total changed** | **1411** |

## P0 proposed regressions (76)

Examples:
- row 5: paren alternate flattened / duplicate house
  - in: `26 NGÕ 349 (MỚI)  MINH KHAI CŨ (379 CŨ)`
  - old: `Số nhà 26, Ngõ 349, Minh Khai Cũ`
  - new: `Số nhà 26, Số nhà 379, Ngõ 349, Mới, Cũ, MINH KHAI CŨ`
- row 37: paren alternate flattened / duplicate house
  - in: `81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)`
  - old: `Số nhà 81, Đỗ Cao Mại`
  - new: `Số nhà 81, Số nhà 81, Ngõ 323/83, Đỗ Cao Mại, Xuân Đỉnh`
- row 362: operational time flattened as address
  - in: `PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)`
  - old: `PK 140, CHÙA LÁNG`
  - new: `PK 140, CHÙA LÁNG, Số nhà 17H30, Phòng khám Đóng Cửa`
- row 686: paren alternate flattened / duplicate house
  - in: `SỐ NHÀ 304 CC CT2 XUÂN ĐỈNH, HN (MẶT ĐƯỜNG ĐỖ NHUẬN)`
  - old: `Căn hộ 304, Chung cư CT2, XUÂN ĐỈNH`
  - new: `Số nhà 304, Chung cư CT2, XUÂN ĐỈNH, MẶT, Đường Đỗ Nhuận`
- row 837: paren alternate flattened / duplicate house
  - in: `P1020- HH03A (6 TOÀ MỚI) KĐT THANH HÀ`
  - old: `Căn hộ 1020-, Tòa HH03A, Khu đô thị Thanh Hà`
  - new: `Căn hộ 1020-, Số nhà 6, Tòa HH03A, Tòa Mới, Khu đô thị Thanh Hà`
- row 1919: paren alternate flattened / duplicate house
  - in: `SN 16 HẺM 158/38/29 NGUYỄN SƠN -( SỐ 112  NGÕ HOÀNG MINH ĐẠO)`
  - old: `Số nhà 16, Hẻm 158/38/29, Nguyễn Sơn -`
  - new: `Số nhà 16, Số nhà 112, Hẻm 158/38/29, Ngõ Hoàng Minh Đạo, Nguyễn Sơn -`
- row 3556: paren alternate flattened / duplicate house
  - in: `SỐ 23 , NGÕ 5 CẦU ĐƠ , HÀ CẦU ( 169 QUANG TRUNG ĐI THẲNG VÀO )`
  - old: `Số nhà 23, Ngõ 5, Cầu Đơ`
  - new: `Số nhà 23, Số nhà 169, Ngõ 5, Cầu Đơ, Quang Trung Đi Thẳng Vào`
- row 3612: operational time flattened as address
  - in: `PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)`
  - old: `PK 140, CHÙA LÁNG`
  - new: `PK 140, CHÙA LÁNG, Số nhà 17H30, Phòng khám Đóng Cửa`
- row 3615: paren alternate flattened / duplicate house
  - in: `31 THẠCH THẢO TẠI VINHOMES GREEN BAY MỄ TRÌ (SỐ 7 ĐẠI LỘ THĂNG LONG, NAM TỪ LIÊM, HÀ NỘI)`
  - old: `Số nhà 31, Thạch Thảo Tại Vinhomes Green Bay Mễ Trì`
  - new: `Số nhà 31, Số nhà 7, Thạch Thảo Tại Vinhomes Green Bay Mễ Trì, Đại lộ Thăng Long`
- row 4110: paren alternate flattened / duplicate house
  - in: `SỐ 45 NGÕ 108 NGHI TÀM (93 AN DƯƠNG)`
  - old: `Số nhà 45, Ngõ 108, Nghi Tàm`
  - new: `Số nhà 45, Số nhà 93, Ngõ 108, Nghi Tàm, An Dương`
- row 4355: paren alternate flattened / duplicate house
  - in: `SỐ 22 NGÁCH 9 NGÕ ĐỀN TƯƠNG THUẬN (SỐ 32 KHÂM THIÊN ĐI VÀO)`
  - old: `Số nhà 22, Ngách 9, Ngõ Đền Tương Thuận`
  - new: `Số nhà 22, Số nhà 32, Ngách 9, Ngõ Đền Tương Thuận, Khâm Thiên Đi Vào`
- row 4451: paren alternate flattened / duplicate house
  - in: `TẦNG 3 (51 ĐẠI LỘ LÊ LỢI ) CẦU PHÚ SƠN PHƯỜNG TÂN SƠN`
  - old: `Tầng 3, Tòa Cầu Phú Sơn`
  - new: `Tầng 3, Số nhà 51, Đại lộ Lê Lợi, CẦU PHÚ SƠN`
- row 4554: paren alternate flattened / duplicate house
  - in: `SN 16, NGÕ 3, HỮU THANH OAI, ĐẠI THANH, HÀ NỘI ( CŨ SN 16, NGÕ 3HỮU TRUNG, HỮU HÒA, THANH TRÌ)`
  - old: `Số nhà 16, Ngõ 3, Hữu Thanh Oai`
  - new: `Số nhà 16, Số nhà 16, Ngõ 3, Ngõ 3HỮU, Hữu Thanh Oai, Trung, CŨ`
- row 4747: paren alternate flattened / duplicate house
  - in: `TRỊNH XÁ 1 , YÊN NINH , YÊN ĐỊNH ,THANH HÓA( 134 NGÕ ĐỒNG CỬA , TRỊNH XÁ 1 , YÊN NINH , THANH HÓA )`
  - old: `TRỊNH XÁ 1`
  - new: `TRỊNH XÁ 1, Số nhà 134, Ngõ Đồng Cửa, Trịnh Xá 1`
- row 4880: paren alternate flattened / duplicate house
  - in: `SỐ 2 , NGÕ 155 NGUYỄN THẾ RỤC ( SỐ 7 , NGÕ 252 NGỌC THỤY )`
  - old: `Số nhà 2, Ngõ 155, Nguyễn Thế Rục`
  - new: `Số nhà 2, Số nhà 7, Ngõ 155, Ngõ 252, Nguyễn Thế Rục, Ngọc Thụy`

## P0 proposed corrections (222)

Examples:
- row 8: compound tower no longer split
  - in: `CĂN HỘ 1804, TÒA NHÀ N07 B1.1 CHUNG CƯ THANH BÌNH, ĐƯỜNG NGUYỄN VĂN HUYÊN`
- row 56: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `THÔN NHA XUYÊN XÃ BẮC THÁI NINH, TỈNH HƯNG YÊN`
- row 79: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `P 406  KHU H 7.2 VĨNH PHÚC`
- row 85: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `33 NGUYỄN CÔNG TRỨ CC HOÀNG ANH GIA LAI`
- row 227: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `SỐ 47 NGÕ 32B SƠN TÂY, ĐIỆN BIÊN, BA ĐÌNH`
- row 508: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `SỐ 225 PHƯƠNG CANH, TỪ LIÊM`
- row 603: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `SỐ 9 NGACH 8/23 QUAN HOA`
- row 660: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `THÔN PHI CHỢ, XÃ HỮU BẰNG, HUYỆN THẠCH THẤT, HÀ NỘI`
- row 666: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `SN 58 NGÕ 6 THÔN  TƯỜNG PHÚC, ĐẠI THANH`
- row 698: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `TẦNG 5 NHÀ B BV ĐA KHOA ĐỨC GIANG, 54 P. TRƯỜNG LÂM, Ô CÁCH, VIỆT HƯNG, HÀ NỘI`
- row 789: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `P2309 TOÀ FLC COMPLEX, 36 ĐƯỜNG PHẠM HÙNG, TỪ LIÊM, HÀ NỘI`
- row 826: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `A6 TT SÔNG ĐÀ NGÕ 112  CẦU BƯƠU,PHƯỜNG KIẾN HƯNG`
- row 898: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `SỐ NHÀ 31 KHU TẬP THỂ HỘI NÔNG DÂN NGÕ 1 ĐÔNG QUAN QUAN HOA`
- row 989: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `THÔN GIA PHÚ, BÌNH DƯƠNG`
- row 1234: status-gate ADMIN_INPUT_CONFLICT (INV-09)
  - in: `SN 11, NGÁCH 7 NGÕ 70, ĐƯỜNG PHẠM HỒNG THÁI, HỒNG VÂN, PHƯỜNG BA ĐÌNH, THÀNH PHỐ HÀ NỘI`

## Full table

See `change-impact-review.csv`.
