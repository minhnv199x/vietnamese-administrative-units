# VADS -- Kế hoạch refactor Java Rule Engine

## Response Contract 2 trạng thái và xử lý đầu vào không hợp lệ

**Phiên bản:** 1.2.1\
**Loại tài liệu:** Kế hoạch refactor và đặc tả response contract\
**Kế thừa:** `VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md`,
`VADS_Java_Rule_Engine_Refactor_v1.1.md`\
**Phạm vi:** Java deterministic Rule Engine chuẩn hóa địa chỉ VADS.
Không sử dụng LLM trong runtime.\
**Mục tiêu:** Tạo ra response có thể dùng trực tiếp trong nghiệp vụ khi
địa chỉ đủ tin cậy; nếu chưa đủ tin cậy, trả `UNRESOLVED` cùng phần dữ
liệu bóc tách được và cảnh báo cụ thể để hệ thống gọi quyết định bước
tiếp theo.

------------------------------------------------------------------------

# 1. Quyết định thiết kế

## 1.1. Chỉ có hai trạng thái nghiệp vụ

Từ phiên bản này, `status` chỉ có hai giá trị:

-   `NORMALIZED`
-   `UNRESOLVED`

Không tiếp tục sử dụng `PARTIALLY_NORMALIZED` như một trạng thái cấp
cao. Khái niệm "đã chuẩn hóa được một phần" được chuyển thành một khối
dữ liệu con trong response `UNRESOLVED`, tên đề xuất là
`partialNormalized`.

  -----------------------------------------------------------------------
  Status                  Ý nghĩa                 Mục đích sử dụng
  ----------------------- ----------------------- -----------------------
  `NORMALIZED`            Địa chỉ đã được nhận    Có thể dùng
                          diện, phân loại, sắp    `normalizedDetail` và
                          xếp và kiểm tra đủ tin  `components` thay cho
                          cậy theo VADS. Không    raw input để chạy
                          còn nội dung quan trọng nghiệp vụ phía sau.
                          chưa xác định hoặc nội  
                          dung ngoài phạm vi địa  
                          chỉ làm ảnh hưởng tính  
                          đúng đắn.               

  `UNRESOLVED`            Không đủ điều kiện xác  Hệ thống nghiệp vụ có
                          nhận toàn bộ đầu vào là thể dùng phần
                          địa chỉ chuẩn. Có thể   `partialNormalized` nếu
                          vẫn bóc tách được một   chính sách cho phép,
                          phần đáng tin cậy.      hoặc yêu cầu người dùng
                                                  sửa theo `warnings`.
  -----------------------------------------------------------------------

`UNRESOLVED` không đồng nghĩa với "không bóc tách được gì". Nó có nghĩa
là **không được phép coi toàn bộ đầu vào là một địa chỉ chuẩn đã hoàn
tất**.

## 1.2. Hai khối dữ liệu bên trong UNRESOLVED

Response `UNRESOLVED` phải có đúng hai khối nghiệp vụ:

1.  `partialNormalized`: phần địa chỉ có thể bóc tách và chuẩn hóa một
    cách có căn cứ. Khối này có `normalizedDetail`, `normalizedAddress`
    và `components`. `normalizedAddress` trong khối này vẫn chỉ là kết
    quả một phần, không phải địa chỉ đã được chấp nhận hoàn chỉnh.
2.  `warnings`: danh sách các span/thành phần chưa xác định, nội dung
    ngoài phạm vi địa chỉ, xung đột hoặc lý do khiến toàn bộ đầu vào
    không đạt chuẩn.

Không tạo thêm status thứ ba. Không dùng `PARTIALLY_NORMALIZED` làm giá
trị status lồng bên trong.

## 1.3. Nguyên tắc sử dụng dữ liệu

-   `NORMALIZED`: consumer được phép dùng `normalizedDetail`,
    `normalizedAddress` và `components` thay thế raw input.
-   `UNRESOLVED`: consumer không được mặc định dùng toàn bộ raw input
    hoặc `partialNormalized` như địa chỉ đã được xác nhận hoàn chỉnh.
-   Consumer có thể chọn sử dụng `partialNormalized` theo chính sách
    nghiệp vụ riêng, ví dụ chỉ dùng phần địa chỉ đã bóc tách để gợi ý vị
    trí hoặc tìm kiếm sơ bộ.
-   Nếu warning thuộc nhóm nội dung phi địa chỉ hoặc xung đột quan
    trọng, consumer có thể yêu cầu người dùng nhập lại.
-   `rawAddress` luôn được giữ để audit, đối chiếu và cho phép người
    dùng sửa. Raw input không được trộn vào `normalizedDetail`.

------------------------------------------------------------------------

# 2. Phạm vi và nguyên tắc VADS

## 2.1. Mục tiêu chuẩn hóa

VADS không có nhiệm vụ diễn giải mọi chuỗi được nhập vào trường địa chỉ.
VADS chỉ chuẩn hóa thông tin định danh vị trí theo cấu trúc địa chỉ được
quy định.

Các nguyên tắc đã chốt:

1.  Thứ tự thành phần địa chỉ là cố định theo VADS.
2.  Viết tắt được mở rộng về dạng đầy đủ khi quy tắc có căn cứ.
3.  Địa chỉ hành chính cũ được chuyển đổi theo dữ liệu mapping được ủy
    quyền.
4.  Không tự sinh thành phần, cấp hành chính, số nhà, tên đường hoặc tên
    tòa không có trong input hay nguồn dữ liệu được phép.
5.  Phân biệt `UNIT` với `HOUSE_NUMBER`.
6.  Không suy luận một mã chữ-số thành số nhà chỉ vì có chữ số.
7.  Không tách cấu trúc số có dấu `/` một cách máy móc.
8.  Không loại bỏ thành phần có ý nghĩa chỉ vì nó trùng một keyword hoặc
    marker ở ngữ cảnh khác.
9.  Không xác minh được một tên riêng không có nghĩa là được phép đổi
    hoặc tự sửa tên đó.
10. `NORMALIZED` phải là kết quả có chất lượng đủ tốt để thay thế raw
    input trong nghiệp vụ.

## 2.2. Phân biệt nhận diện và xác minh

Cần phân biệt rõ:

-   `recognized`: Rule Engine nhận diện được loại thành phần và ranh
    giới của nó.
-   `verified`: Thành phần được đối chiếu thành công với master
    data/danh mục được cấu hình.
-   `unverified`: Có thể nhận diện cấu trúc nhưng chưa xác minh được với
    danh mục.

`unverified` không tự động có nghĩa là sai. Tuy nhiên, nếu thiếu xác
minh khiến không thể kết luận component quan trọng hoặc có xung đột thì
phải tạo warning và có thể làm status thành `UNRESOLVED`.

## 2.3. Không bảo toàn ghi chú như thành phần địa chỉ

Các nội dung sau không thuộc cấu trúc địa chỉ chuẩn:

-   Hướng dẫn tiếp cận: `đi vào cổng...`, `qua bảo vệ...`, `rẽ trái...`.
-   Chỉ dẫn vị trí tương đối: `cuối ngõ`, `mặt sau`, `phía sau tòa nhà`,
    `đối diện...`, `bên cạnh...` khi được dùng như chỉ dẫn thay vì thành
    phần địa chỉ chính thức.
-   Ghi chú vận hành: `đóng cửa lúc 17h30`, `mở cửa từ...`,
    `gọi trước khi đến`.
-   Ghi chú cuộc hẹn hoặc giao nhận.
-   Nội dung giải thích không phải địa chỉ được đặt trong ngoặc.
-   Nội dung tự do khác không thuộc taxonomy địa chỉ.

Khi phát hiện các nội dung này: - Tạo warning phù hợp, mặc định
`NON_ADDRESS_CONTENT`. - Không cố chuyển chúng thành `HOUSE_NUMBER`,
`BUILDING`, `STREET`, `ALLEY`, `GATE` hoặc component địa chỉ khác. -
Không đưa chúng vào `normalizedDetail`. - Không cần bóc tách sâu nội
dung ghi chú. - Giữ nguyên toàn bộ `rawAddress` ở trường raw để audit. -
Chuyển status thành `UNRESOLVED`.

**Lưu ý:** Không dùng dấu ngoặc đơn hoặc các từ riêng lẻ như `cuối`,
`sau`, `gần`, `đối diện` làm điều kiện từ chối độc lập. Phải nhận diện
cụm/ngữ cảnh để tránh từ chối nhầm tên địa danh, tên tòa hoặc thành phần
địa chỉ hợp lệ. Dấu ngoặc chỉ là dấu hiệu để kiểm tra segment, không tự
nó là lỗi.

------------------------------------------------------------------------

# 3. Response Contract đề xuất

## 3.1. Các field dùng chung

  --------------------------------------------------------------------------------
  Field                    Kiểu                Bắt buộc Ý nghĩa
  ------------------------ ------------- -------------- --------------------------
  `rawAddress`             string                    Có Nguyên văn input, không
                                                        sửa đổi.

  `status` enum                                  Có Chỉ ED`hoặc`UNRESOLVED\`.
                                             \`NORMALIZ 

  `normalizedDetail`       string/null               Có Phần địa chỉ chi tiết đã
                                                        chuẩn hóa, không bao gồm
                                                        phường/xã và tỉnh/thành
                                                        phố.

  `normalizedAddress`      string/null               Có Địa chỉ đầy đủ được ghép
                                                        từ `normalizedDetail` +
                                                        phường/xã + tỉnh/thành phố
                                                        lấy theo `wardCode`.

  `components`             object/null               Có Các thành phần địa chỉ chi
                                                        tiết và hai thành phần
                                                        hành chính lấy từ
                                                        `wardCode` (ward,
                                                        province).

  `partialNormalized`      object/null               Có Chỉ có dữ liệu khi status
                                                        là `UNRESOLVED` và bóc
                                                        tách được ít nhất một phần
                                                        đáng tin cậy.

  `warnings`               array                     Có Danh sách vấn đề làm cho
                                                        toàn bộ input chưa đạt
                                                        chuẩn. Rỗng với
                                                        `NORMALIZED`.

  `normalizationVersion`   string                Nên có Phiên bản VADS/rule set đã
                                                        xử lý.

  `traceId`                string                Nên có Mã truy vết request.
  --------------------------------------------------------------------------------

Để tránh hai nguồn dữ liệu mâu thuẫn, response chỉ được có **một nơi
chứa dữ liệu chuẩn hóa có thẩm quyền**: - `NORMALIZED`:
`normalizedDetail`, `normalizedAddress` và `components` ở cấp root.
`UNRESOLVED`: `partialNormalized.normalizedDetail`,
`partialNormalized.normalizedAddress` và `partialNormalized.components`.

Với `UNRESOLVED`, `normalizedDetail`, `normalizedAddress` và
`components` ở cấp root phải là `null`. Không copy lặp dữ liệu từ
`partialNormalized` lên root.

## 3.1.1. Quy tắc tạo `normalizedAddress` theo `wardCode`

Đây là quy tắc cố định của response contract:

``` text
normalizedAddress =
    normalizedDetail
    + wardName (tra cứu từ wardCode)
    + provinceName (tra cứu từ quan hệ wardCode -> province)
```

Chỉ ghép đúng hai cấp hành chính: - `ward` (phường/xã), lấy từ bản ghi
hành chính ứng với `wardCode`. - `province` (tỉnh/thành phố), lấy từ
province được liên kết với ward đó trong master data.

**Không ghép district (quận/huyện)** vào `normalizedAddress`, kể cả khi
raw input có nhắc đến quận/huyện. Không lấy tên phường/xã hoặc
tỉnh/thành phố trong raw text làm nguồn tạo `normalizedAddress`. Không
tự suy ra hoặc bổ sung cấp hành chính còn thiếu.

Các nguyên tắc triển khai: 1. `wardCode` là nguồn dữ liệu có thẩm quyền
duy nhất để xác định `ward` và `province` trong response. 2. Backend tra
cứu `wardCode` trong administrative master data; tên province phải lấy
theo quan hệ của ward trong cùng master data, không tra cứu độc lập bằng
cách suy luận từ raw text. 3. `normalizedDetail` chỉ chứa các thành phần
địa chỉ chi tiết đã được Rule Engine chấp nhận; không chứa ward,
district hoặc province. 4. `normalizedAddress` được render từ
`normalizedDetail` và hai giá trị hành chính nói trên. Không chạy parser
lần thứ hai trên chuỗi đã ghép. 5. `components.ward` và
`components.province` phải phản ánh đúng dữ liệu master data từ
`wardCode`. Nên ghi provenance, ví dụ `source: "WARD_CODE_MASTER"`;
`sourceText` có thể là `null` vì hai giá trị này không được trích từ
rawAddress. 6. Nếu rawAddress có ghi phường/xã hoặc tỉnh/thành phố khác
với dữ liệu `wardCode`, không được dùng giá trị trong rawAddress để ghi
đè. Nếu hệ thống bật kiểm tra xung đột, phát warning
`ADMIN_INPUT_CONFLICT` và chuyển `UNRESOLVED`; phần partial vẫn dùng
ward/province từ `wardCode`. 7. `wardCode` không hợp lệ hoặc không tra
được master data là lỗi dữ liệu đầu vào/cấu hình hành chính theo
contract API; không được tự thay bằng tên hành chính đoán từ rawAddress.

Ví dụ minh họa (giả định tra cứu `wardCode` trả về Phường Trần Phú,
Thành phố Hà Nội):

``` json
{
  "normalizedDetail": "Căn hộ S2403, Tòa The One, Khu đô thị Gamuda",
  "normalizedAddress": "Căn hộ S2403, Tòa The One, Khu đô thị Gamuda, Phường Trần Phú, Thành phố Hà Nội"
}
```

`district` không xuất hiện trong chuỗi ghép, dù có thể tồn tại trong dữ
liệu lịch sử hoặc raw input. Việc chuyển đổi địa giới hành chính cũ (nếu
cần để kiểm tra nội dung raw) phải dựa trên mapping được ủy quyền; không
làm thay đổi nguồn tạo `normalizedAddress`.

## 3.2. Cấu trúc components

`components` là object có schema cố định, không phải danh sách các chuỗi
không phân loại.

Schema đề xuất:

``` json
{
  "unit": [],
  "room": [],
  "floor": [],
  "building": [],
  "subArea": [],
  "urbanArea": [],
  "industrialZone": [],
  "houseNumber": [],
  "alley": [],
  "hamlet": [],
  "street": [],
  "neighborhood": [],
  "ward": [],
  "district": [],
  "province": [],
  "country": []
}
```

Quy ước:

-   Mỗi loại component là một array để hỗ trợ địa chỉ có nhiều thành
    phần cùng loại nếu cấu trúc thực tế cho phép.
-   Mỗi item tối thiểu có `value`, `normalizedValue`, `sourceText`,
    `confidence`, `verificationStatus`.
-   Với component bóc tách từ địa chỉ chi tiết, `sourceText` phải là
    đoạn text thực tế trong raw input, không phải chuỗi được Rule Engine
    tự tạo.
-   Riêng `ward` và `province` được lấy từ `wardCode` master data:
    `sourceText = null`, `source = "WARD_CODE_MASTER"`,
    `verificationStatus = "VERIFIED"`. Không lấy hai component này từ
    text để render `normalizedAddress`.
-   `normalizedValue` chỉ được khác `value` khi có rule chuẩn hóa hợp
    lệ, ví dụ mở rộng viết tắt hoặc chuyển tên hành chính theo mapping.
-   Không có component thì trả array rỗng, không tự tạo component.
-   Không đưa organization, giờ hoạt động, hướng dẫn, landmark relation
    hoặc note vào các field địa chỉ chính.
-   `district` không tham gia render `normalizedAddress`; chuỗi đầy đủ
    chỉ nối `normalizedDetail`, `ward` và `province` từ `wardCode`.
-   Nếu hệ thống hiện tại dùng tên field khác, phải lập mapping tương
    thích trước khi đổi contract; không tự ý đổi tên làm hỏng consumer.

Ví dụ item:

``` json
{
  "value": "S2403",
  "normalizedValue": "S2403",
  "sourceText": "S2403",
  "confidence": 0.99,
  "verificationStatus": "RECOGNIZED"
}
```

Không bắt buộc phải đưa confidence dạng số ra public API nếu consumer
không dùng. Tuy nhiên, trace nội bộ phải lưu bằng chứng và rule đã chọn.
Không sử dụng confidence để che giấu việc thiếu quy tắc xác định.

## 3.3. Cấu trúc warnings

Mỗi warning cần cho consumer biết: - Phần input nào có vấn đề. - Vấn đề
thuộc nhóm nào. - Vì sao không xác định/không chấp nhận được. - Có ảnh
hưởng đến status hay không. - Người dùng cần sửa gì, nếu có thể xác
định.

Schema đề xuất:

``` json
{
  "code": "NON_ADDRESS_CONTENT",
  "severity": "ERROR",
  "sourceText": "(GỌI TRƯỚC KHI ĐẾN)",
  "message": "Đầu vào chứa ghi chú không thuộc thông tin địa chỉ.",
  "reason": "Nội dung là hướng dẫn liên hệ, không phải thành phần định danh vị trí.",
  "blocksNormalized": true,
  "suggestedAction": "REMOVE_NON_ADDRESS_CONTENT"
}
```

Danh sách code ban đầu:

  ---------------------------------------------------------------------------
  Code                             Ý nghĩa                      Mặc định chặn
                                                                   NORMALIZED
  -------------------------------- ------------------ -----------------------
  `NON_ADDRESS_CONTENT`            Có hướng dẫn, chỉ                       Có
                                   dẫn, ghi chú hoặc  
                                   nội dung phi địa   
                                   chỉ                

  `COMPONENT_TYPE_UNRESOLVED`      Có span quan trọng                      Có
                                   nhưng không xác    
                                   định được loại     
                                   component          

  `COMPONENT_BOUNDARY_AMBIGUOUS`   Không xác định                          Có
                                   được ranh giới     
                                   thành phần         

  `HOUSE_NUMBER_AMBIGUOUS`         Không đủ căn cứ                         Có
                                   xác định số nhà    

  `UNIT_AMBIGUOUS`                 Không đủ căn cứ                         Có
                                   xác định căn       
                                   hộ/phòng           

  `SLASH_STRUCTURE_UNRESOLVED`     Cấu trúc slash     Có nếu làm thay đổi/mất
                                   không thể diễn           cấu trúc; nếu giữ
                                   giải an toàn         nguyên an toàn thì có
                                                               thể không chặn

  `DUPLICATE_COMPONENT`            Thành phần bị lặp  Có nếu làm sai địa chỉ;
                                   không hợp lệ                không chặn nếu
                                                       duplicate đã được giải
                                                                quyết an toàn

  `ADMIN_INPUT_CONFLICT`           Input hành chính                        Có
                                   mâu thuẫn dữ liệu  
                                   hành chính có cấu  
                                   trúc               

  `ADMIN_MAPPING_UNRESOLVED`       Không tìm được                          Có
                                   mapping hành chính 
                                   cần thiết          

  `FULL_ADDRESS_MISMATCH`          Các thành phần địa                      Có
                                   chỉ mâu thuẫn nhau 

  `REQUIRED_COMPONENT_MISSING`     Thiếu thành phần    Tùy cấu hình nghiệp vụ
                                   bắt buộc theo      
                                   nghiệp vụ cụ thể   

  `DETAIL_ADDRESS_EMPTY`           Không còn thành                         Có
                                   phần địa chỉ chi   
                                   tiết có thể sử     
                                   dụng               
  ---------------------------------------------------------------------------

Không được phát sinh warning chỉ vì tên đường/tòa chưa được xác minh nếu
cấu trúc vẫn rõ ràng. Trường hợp đó có thể ghi
`verificationStatus = UNVERIFIED` mà không chặn status, theo chính sách
dữ liệu đã thống nhất.

## 3.4. Severity và status

Khuyến nghị dùng severity:

-   `INFO`: thông tin tham khảo, không ảnh hưởng khả năng sử dụng.
-   `WARNING`: cần lưu ý; không nhất thiết chặn `NORMALIZED`.
-   `ERROR`: có vấn đề làm cho toàn bộ địa chỉ chưa đủ tin cậy; chặn
    `NORMALIZED`.
-   `FATAL`: input không thể xử lý hoặc vi phạm contract; chặn xử lý.

Quy tắc: - Chỉ cần có một warning `blocksNormalized = true` thì status
cuối cùng là `UNRESOLVED`. - Không có warning chặn, tất cả component
quan trọng đã được phân loại và consistency validation pass thì có thể
là `NORMALIZED`. - Severity không được quyết định rải rác trong
extractor. Status Evaluator là nơi duy nhất quyết định status cuối
cùng. - Lỗi HTTP/input contract cần phân biệt với `status`. Ví dụ
`wardCode = null` là lỗi validate request; không được âm thầm gán
`UNRESOLVED` nếu API không thực hiện normalization. Cần thống nhất HTTP
response riêng.

------------------------------------------------------------------------

# 4. Hai response mẫu

## 4.1. NORMALIZED -- địa chỉ đầy đủ, đủ tin cậy

Input:

`CĂN HỘ SỐ S2403, TÒA CHUNG CƯ THE ONE, KĐT GAMUDA, PHƯỜNG TRẦN PHÚ, HÀ NỘI`

Response minh họa:

``` json
{
  "rawAddress": "CĂN HỘ SỐ S2403, TÒA CHUNG CƯ THE ONE, KĐT GAMUDA, PHƯỜNG TRẦN PHÚ, HÀ NỘI",
  "status": "NORMALIZED",
  "normalizedDetail": "Căn hộ S2403, Tòa The One, Khu đô thị Gamuda",
  "components": {
    "unit": [
      {
        "value": "S2403",
        "normalizedValue": "S2403",
        "sourceText": "S2403",
        "confidence": 0.99,
        "verificationStatus": "RECOGNIZED"
      }
    ],
    "room": [],
    "floor": [],
    "building": [
      {
        "value": "CHUNG CƯ THE ONE",
        "normalizedValue": "The One",
        "sourceText": "TÒA CHUNG CƯ THE ONE",
        "confidence": 0.98,
        "verificationStatus": "RECOGNIZED"
      }
    ],
    "subArea": [],
    "urbanArea": [
      {
        "value": "KĐT GAMUDA",
        "normalizedValue": "Khu đô thị Gamuda",
        "sourceText": "KĐT GAMUDA",
        "confidence": 0.99,
        "verificationStatus": "RECOGNIZED"
      }
    ],
    "industrialZone": [],
    "houseNumber": [],
    "alley": [],
    "hamlet": [],
    "street": [],
    "neighborhood": [],
    "ward": [
      {
        "value": "Phường Trần Phú",
        "normalizedValue": "Phường Trần Phú",
        "sourceText": null,
        "source": "WARD_CODE_MASTER",
        "confidence": 1.0,
        "verificationStatus": "VERIFIED"
      }
    ],
    "district": [],
    "province": [
      {
        "value": "Thành phố Hà Nội",
        "normalizedValue": "Thành phố Hà Nội",
        "sourceText": null,
        "source": "WARD_CODE_MASTER",
        "confidence": 1.0,
        "verificationStatus": "VERIFIED"
      }
    ],
    "country": []
  },
  "partialNormalized": null,
  "warnings": [],
  "normalizationVersion": "VADS-1.2.1",
  "traceId": "example-trace-001",
  "normalizedAddress": "Căn hộ S2403, Tòa The One, Khu đô thị Gamuda, Phường Trần Phú, Thành phố Hà Nội"
}
```

**Ý nghĩa nghiệp vụ:** Consumer có thể sử dụng `normalizedDetail` và
`components` thay raw input. Ví dụ `unit` được dùng để xác định căn hộ,
`building` để tra cứu tòa nhà, `urbanArea` để xác định khu đô thị.

Đây là ví dụ minh họa cấu trúc response. Giá trị hành chính và cách viết
chuẩn cuối cùng phải theo master data/VADS đang triển khai; không dùng
ví dụ này để khẳng định một mapping hành chính cụ thể nếu chưa xác minh.

## 4.2. UNRESOLVED -- địa chỉ bóc tách được một phần nhưng có ghi chú phi địa chỉ

Input:

`PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)`

Response minh họa:

``` json
{
  "rawAddress": "PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)",
  "status": "UNRESOLVED",
  "normalizedDetail": null,
  "components": null,
  "partialNormalized": {
    "normalizedDetail": "Phòng khám 140, Chùa Láng",
    "components": {
      "unit": [],
      "room": [],
      "floor": [],
      "building": [],
      "subArea": [],
      "urbanArea": [],
      "industrialZone": [],
      "houseNumber": [],
      "alley": [],
      "hamlet": [],
      "street": [
        {
          "value": "CHÙA LÁNG",
          "normalizedValue": "Chùa Láng",
          "sourceText": "CHÙA LÁNG",
          "confidence": 0.95,
          "verificationStatus": "RECOGNIZED"
        }
      ],
      "neighborhood": [],
      "ward": [
        {
          "value": "<wardNameFromWardCode>",
          "normalizedValue": "<wardNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "district": [],
      "province": [
        {
          "value": "<provinceNameFromWardCode>",
          "normalizedValue": "<provinceNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "country": []
    },
    "normalizedAddress": "Phòng khám 140, Chùa Láng, <wardNameFromWardCode>, <provinceNameFromWardCode>"
  },
  "warnings": [
    {
      "code": "NON_ADDRESS_CONTENT",
      "severity": "ERROR",
      "sourceText": "(17H30 PK ĐÓNG CỬA)",
      "message": "Đầu vào chứa ghi chú vận hành không thuộc thông tin địa chỉ.",
      "reason": "Có nội dung về thời gian đóng cửa. Nội dung này không được phép tham gia cấu thành địa chỉ.",
      "blocksNormalized": true,
      "suggestedAction": "REMOVE_NON_ADDRESS_CONTENT"
    }
  ],
  "normalizationVersion": "VADS-1.2.1",
  "traceId": "example-trace-002",
  "normalizedAddress": null
}
```

**Lưu ý quan trọng:** `PK 140` trong ví dụ chỉ được đưa vào
`partialNormalized` nếu rule hiện có đủ căn cứ phân loại nó thành tên cơ
sở/phòng khám và mã/số tương ứng. Nếu chưa đủ căn cứ, không được tự ép
nó thành `Phòng khám 140`; khi đó chỉ trả phần chắc chắn nhận diện được,
hoặc để `partialNormalized = null`.

## 4.3. UNRESOLVED -- có số nhà/đường rõ ràng nhưng kèm chỉ dẫn

Input:

`81 ĐỖ CAO MẠI (ĐI VÀO NGÕ BÊN CẠNH)`

Response minh họa:

``` json
{
  "rawAddress": "81 ĐỖ CAO MẠI (ĐI VÀO NGÕ BÊN CẠNH)",
  "status": "UNRESOLVED",
  "normalizedDetail": null,
  "components": null,
  "partialNormalized": {
    "normalizedDetail": "Số nhà 81, Đỗ Cao Mại",
    "components": {
      "unit": [],
      "room": [],
      "floor": [],
      "building": [],
      "subArea": [],
      "urbanArea": [],
      "industrialZone": [],
      "houseNumber": [
        {
          "value": "81",
          "normalizedValue": "81",
          "sourceText": "81",
          "confidence": 0.99,
          "verificationStatus": "RECOGNIZED"
        }
      ],
      "alley": [],
      "hamlet": [],
      "street": [
        {
          "value": "ĐỖ CAO MẠI",
          "normalizedValue": "Đỗ Cao Mại",
          "sourceText": "ĐỖ CAO MẠI",
          "confidence": 0.95,
          "verificationStatus": "RECOGNIZED"
        }
      ],
      "neighborhood": [],
      "ward": [
        {
          "value": "<wardNameFromWardCode>",
          "normalizedValue": "<wardNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "district": [],
      "province": [
        {
          "value": "<provinceNameFromWardCode>",
          "normalizedValue": "<provinceNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "country": []
    },
    "normalizedAddress": "Số nhà 81, Đỗ Cao Mại, <wardNameFromWardCode>, <provinceNameFromWardCode>"
  },
  "warnings": [
    {
      "code": "NON_ADDRESS_CONTENT",
      "severity": "ERROR",
      "sourceText": "(ĐI VÀO NGÕ BÊN CẠNH)",
      "message": "Đầu vào chứa chỉ dẫn tiếp cận, không phải thành phần địa chỉ chuẩn.",
      "reason": "Cụm chỉ dẫn vị trí không được dùng để cấu thành địa chỉ chính.",
      "blocksNormalized": true,
      "suggestedAction": "REMOVE_NON_ADDRESS_CONTENT"
    }
  ],
  "normalizationVersion": "VADS-1.2.1",
  "traceId": "example-trace-003",
  "normalizedAddress": null
}
```

## 4.4. UNRESOLVED -- thành phần quan trọng không xác định được

Input:

`SỐ 24, TÒA ???, KĐT X`

Response minh họa:

``` json
{
  "rawAddress": "SỐ 24, TÒA ???, KĐT X",
  "status": "UNRESOLVED",
  "normalizedDetail": null,
  "components": null,
  "partialNormalized": {
    "normalizedDetail": "Số nhà 24, Khu đô thị X",
    "components": {
      "unit": [],
      "room": [],
      "floor": [],
      "building": [],
      "subArea": [],
      "urbanArea": [
        {
          "value": "KĐT X",
          "normalizedValue": "Khu đô thị X",
          "sourceText": "KĐT X",
          "confidence": 0.95,
          "verificationStatus": "RECOGNIZED"
        }
      ],
      "industrialZone": [],
      "houseNumber": [
        {
          "value": "24",
          "normalizedValue": "24",
          "sourceText": "24",
          "confidence": 0.99,
          "verificationStatus": "RECOGNIZED"
        }
      ],
      "alley": [],
      "hamlet": [],
      "street": [],
      "neighborhood": [],
      "ward": [
        {
          "value": "<wardNameFromWardCode>",
          "normalizedValue": "<wardNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "district": [],
      "province": [
        {
          "value": "<provinceNameFromWardCode>",
          "normalizedValue": "<provinceNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "country": []
    },
    "normalizedAddress": "Số nhà 24, Khu đô thị X, <wardNameFromWardCode>, <provinceNameFromWardCode>"
  },
  "warnings": [
    {
      "code": "COMPONENT_TYPE_UNRESOLVED",
      "severity": "ERROR",
      "sourceText": "TÒA ???",
      "message": "Không xác định được tên tòa nhà.",
      "reason": "Có marker tòa nhà nhưng giá trị theo sau không đủ thông tin để nhận diện.",
      "blocksNormalized": true,
      "suggestedAction": "REQUEST_ADDRESS_CORRECTION"
    }
  ],
  "normalizationVersion": "VADS-1.2.1",
  "traceId": "example-trace-004",
  "normalizedAddress": null
}
```

## 4.5. UNRESOLVED -- địa chỉ chính và thông tin hành chính mâu thuẫn

Input giả định:

`SỐ 24, ĐƯỜNG A, PHƯỜNG X, HÀ NỘI`

Trong khi `wardCode` truyền vào API xác định một phường khác.

Response minh họa:

``` json
{
  "rawAddress": "SỐ 24, ĐƯỜNG A, PHƯỜNG X, HÀ NỘI",
  "status": "UNRESOLVED",
  "normalizedDetail": null,
  "components": null,
  "partialNormalized": {
    "normalizedDetail": "Số nhà 24, Đường A",
    "components": {
      "unit": [],
      "room": [],
      "floor": [],
      "building": [],
      "subArea": [],
      "urbanArea": [],
      "industrialZone": [],
      "houseNumber": [
        {
          "value": "24",
          "normalizedValue": "24",
          "sourceText": "24",
          "confidence": 0.99,
          "verificationStatus": "RECOGNIZED"
        }
      ],
      "alley": [],
      "hamlet": [],
      "street": [
        {
          "value": "ĐƯỜNG A",
          "normalizedValue": "Đường A",
          "sourceText": "ĐƯỜNG A",
          "confidence": 0.95,
          "verificationStatus": "RECOGNIZED"
        }
      ],
      "neighborhood": [],
      "ward": [
        {
          "value": "<wardNameFromWardCode>",
          "normalizedValue": "<wardNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "district": [],
      "province": [
        {
          "value": "<provinceNameFromWardCode>",
          "normalizedValue": "<provinceNameFromWardCode>",
          "sourceText": null,
          "source": "WARD_CODE_MASTER",
          "confidence": 1.0,
          "verificationStatus": "VERIFIED"
        }
      ],
      "country": []
    },
    "normalizedAddress": "Số nhà 24, Đường A, <wardNameFromWardCode>, <provinceNameFromWardCode>"
  },
  "warnings": [
    {
      "code": "ADMIN_INPUT_CONFLICT",
      "severity": "ERROR",
      "sourceText": "PHƯỜNG X",
      "message": "Phường trong địa chỉ không khớp với phường được truyền vào hệ thống.",
      "reason": "Dữ liệu hành chính trong raw input mâu thuẫn với wardCode có cấu trúc.",
      "blocksNormalized": true,
      "suggestedAction": "CONFIRM_ADMINISTRATIVE_AREA"
    }
  ],
  "normalizationVersion": "VADS-1.2.1",
  "traceId": "example-trace-005",
  "normalizedAddress": null
}
```

Ví dụ này minh họa cấu trúc warning; giá trị `wardCode` và master data
thực tế phải được dùng để xác định conflict.

## 4.6. UNRESOLVED -- không bóc tách được phần địa chỉ đáng tin cậy

Input:

`GỌI ANH A KHI ĐẾN, ĐÓNG CỬA 17H30`

Response:

``` json
{
  "rawAddress": "GỌI ANH A KHI ĐẾN, ĐÓNG CỬA 17H30",
  "status": "UNRESOLVED",
  "normalizedDetail": null,
  "components": null,
  "partialNormalized": null,
  "warnings": [
    {
      "code": "NON_ADDRESS_CONTENT",
      "severity": "ERROR",
      "sourceText": "GỌI ANH A KHI ĐẾN, ĐÓNG CỬA 17H30",
      "message": "Nội dung nhập vào không chứa thông tin địa chỉ có thể chuẩn hóa.",
      "reason": "Đầu vào chỉ gồm hướng dẫn liên hệ và ghi chú vận hành.",
      "blocksNormalized": true,
      "suggestedAction": "REQUEST_ADDRESS_CORRECTION"
    }
  ],
  "normalizationVersion": "VADS-1.2.1",
  "traceId": "example-trace-006",
  "normalizedAddress": null
}
```

------------------------------------------------------------------------

# 5. Quy tắc tạo partialNormalized

## 5.1. Mục tiêu

`partialNormalized` cung cấp dữ liệu hữu ích cho consumer, nhưng không
được làm cho dữ liệu chưa đủ tin cậy trông giống như một kết quả hoàn
chỉnh.

## 5.2. Điều kiện đưa component vào partialNormalized

Một component chỉ được đưa vào `partialNormalized.components` khi:

1.  Có raw span xác định được.
2.  Có quy tắc phân loại phù hợp.
3.  Không cần suy diễn thêm dữ liệu không xuất hiện trong input hoặc
    nguồn dữ liệu được ủy quyền.
4.  Không bị xung đột với một candidate mạnh hơn chưa được giải quyết.
5.  Việc chuẩn hóa value không làm thay đổi ý nghĩa hoặc định danh.

Nếu một component có nhiều candidate xung đột, không chọn tùy tiện. Đưa
span đó vào warning `COMPONENT_TYPE_UNRESOLVED` hoặc
`COMPONENT_BOUNDARY_AMBIGUOUS`.

## 5.3. Không đưa dữ liệu không chắc chắn vào partialNormalized

Ví dụ: - `TT021` không tự động là số nhà. - `S2403` trong ngữ cảnh căn
hộ có thể là UNIT, không được tự động là HOUSE_NUMBER. - `17H30` không
phải HOUSE_NUMBER. - `CÔNG TY ...` không tự động là BUILDING/TOWER. -
`CỔNG 28, 29, 30` trong câu hướng dẫn không phải các số nhà. - Token có
slash không được tách thành nhiều số nếu không có quy tắc cấu trúc chắc
chắn.

## 5.4. normalizedDetail trong partialNormalized

`partialNormalized.normalizedDetail` chỉ chứa các component được chấp
nhận vào partialNormalized, theo đúng thứ tự VADS. Không chứa: - Span
warning chưa xác định. - Ghi chú/hướng dẫn/giờ vận hành. - Token bị loại
khỏi địa chỉ chính. - Thành phần được tự suy diễn để làm câu địa chỉ
trông đầy đủ hơn.

Nếu không có component địa chỉ chi tiết đủ tin cậy, trả
`partialNormalized = null`, không tạo chuỗi rỗng hoặc một địa chỉ giả.

------------------------------------------------------------------------

# 6. Status Evaluator -- logic quyết định trạng thái

Status chỉ được quyết định một lần ở cuối pipeline.

Pseudo logic:

``` java
NormalizationResult evaluate(FinalCandidateResult result) {
    List<Warning> warnings = validate(result);

    boolean hasBlockingWarning = warnings.stream()
        .anyMatch(Warning::blocksNormalized);

    boolean hasUnresolvedCriticalSpan = result.getSpans().stream()
        .anyMatch(span -> span.isCritical() && !span.isResolved());

    boolean hasConsistencyError = result.hasConsistencyError();
    boolean hasPreservationFailure = result.hasPreservationFailure();

    if (hasBlockingWarning
        || hasUnresolvedCriticalSpan
        || hasConsistencyError
        || hasPreservationFailure) {
        return buildUnresolved(result, warnings);
    }

    return buildNormalized(result);
}
```

Đây là logic minh họa; Agent phải đối chiếu model hiện có và triển khai
phù hợp, không copy máy móc.

## 6.1. Điều kiện NORMALIZED

Chỉ trả `NORMALIZED` khi đồng thời thỏa mãn:

-   Tất cả span có ý nghĩa của input đã được xử lý theo quy tắc VADS.
-   Không còn span quan trọng chưa xác định.
-   Không phát hiện nội dung phi địa chỉ cần người dùng loại bỏ.
-   Không có component quan trọng bị phân loại mơ hồ.
-   Không có xung đột hành chính hoặc mâu thuẫn cấu trúc chưa giải
    quyết.
-   Không có lỗi làm mất, thêm hoặc thay đổi sai dữ liệu.
-   `normalizedDetail` được render từ các component địa chỉ chi tiết đã
    được resolver chấp nhận, không chứa cấp hành chính.
-   `normalizedAddress` được render bằng cách nối `normalizedDetail` với
    `ward` và `province` lấy theo `wardCode`; không nối district.
-   Components, normalizedDetail và normalizedAddress nhất quán với
    nhau.

Không yêu cầu tất cả tên đường/tòa phải có trong master data nếu VADS
cho phép nhận diện cấu trúc mà chưa xác minh. Phải ghi rõ
`verificationStatus`.

## 6.2. Điều kiện UNRESOLVED

Trả `UNRESOLVED` khi có ít nhất một trong các điều kiện:

-   Có nội dung phi địa chỉ (hướng dẫn, chỉ dẫn, ghi chú vận hành...).
-   Có component quan trọng chưa phân loại được.
-   Ranh giới component mơ hồ có thể làm sai địa chỉ.
-   Có conflict giữa địa chỉ text và dữ liệu hành chính có cấu trúc.
-   Có cấu trúc số/địa chỉ không thể chuẩn hóa an toàn.
-   Có lỗi preservation hoặc consistency.
-   Không có địa chỉ chi tiết sử dụng được theo yêu cầu nghiệp vụ.

UNRESOLVED vẫn được phép có `partialNormalized` nếu có thành phần độc
lập, đáng tin cậy.

------------------------------------------------------------------------

# 7. Kiến trúc xử lý đề xuất

Giữ kiến trúc Java Rule Engine hiện tại và chỉ điều chỉnh trách nhiệm ở
các điểm cần thiết:

``` text
Raw Request
    |
    v
Input Contract Validation
    |
    v
Raw Span / Tokenizer
    |
    v
Candidate Extractors
    |
    v
Candidate Resolver
    |
    v
Address Component Normalizer
    |
    v
Consistency & Preservation Validators
    |
    v
Status Evaluator
    |
    +------------------------------+
    |                              |
    v                              v
NORMALIZED                     UNRESOLVED
    |                              |
    v                              v
normalizedDetail
normalizedAddress             partialNormalized
components                    normalizedDetail
warnings = []                 normalizedAddress
                              components
                              warnings
```

### Trách nhiệm từng bước

1.  **Input Contract Validation:** kiểm tra request, wardCode,
    provinceCode, kiểu dữ liệu và các field bắt buộc. Lỗi request không
    được nhầm với lỗi chuẩn hóa.
2.  **Raw Span / Tokenizer:** tạo token/span nhưng không xóa nội dung
    raw.
3.  **Candidate Extractors:** đề xuất candidate theo taxonomy. Không
    quyết định status.
4.  **Candidate Resolver:** chọn candidate và ranh giới dựa trên
    evidence/context. Không để thứ tự chạy rule quyết định kết quả.
5.  **Address Component Normalizer:** chuẩn hóa value và render theo thứ
    tự VADS.
6.  **Consistency & Preservation Validators:** kiểm tra component, raw
    span, xung đột, duplicate và dữ liệu bị thêm/mất.
7.  **Status Evaluator:** nơi duy nhất quyết định `NORMALIZED` hoặc
    `UNRESOLVED`.
8.  **Response Builder:** tạo đúng một trong hai shape response.

Không cần tạo parser riêng để hiểu sâu mọi ghi chú phi địa chỉ. Với các
cụm noise đã nhận diện được, chỉ cần phát hiện span, phát warning và
không đưa span đó vào địa chỉ chuẩn.

------------------------------------------------------------------------

# 8. Các regression test cần cập nhật

Bộ test cũ ở v1.1 phải được cập nhật theo status contract mới. Không còn
kỳ vọng giữ `ACCESS_INFORMATION`, `OPERATIONAL_NOTE`,
`ALTERNATE_ADDRESS` thành các component trong kết quả chuẩn hóa.

  --------------------------------------------------------------------------------------------------------------------------------
  ID       Input                                                                           Status kỳ vọng Kiểm tra bắt buộc
  -------- ------------------------------------------------------------------------------- -------------- ------------------------
  RF-001   `PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)`                                          `UNRESOLVED`   Không tạo HOUSE_NUMBER
                                                                                                          17H30 hoặc component
                                                                                                          `Phòng khám Đóng Cửa`;
                                                                                                          warning
                                                                                                          NON_ADDRESS_CONTENT;
                                                                                                          partial chỉ chứa phần
                                                                                                          được nhận diện chắc
                                                                                                          chắn.

  RF-002   `81 ĐỖ CAO MẠI (ĐI VÀO NGÕ BÊN CẠNH)`                                           `UNRESOLVED`   Partial có thể chứa số
                                                                                                          nhà/đường rõ ràng;
                                                                                                          warning
                                                                                                          NON_ADDRESS_CONTENT;
                                                                                                          không đưa chỉ dẫn vào
                                                                                                          normalizedDetail.

  RF-003   `SỐ 20 (GỌI TRƯỚC KHI ĐẾN)`                                                     `UNRESOLVED`   Partial có thể chứa số
                                                                                                          nhà 20; warning
                                                                                                          NON_ADDRESS_CONTENT.

  RF-004   `TÒA A, MẶT SAU TÒA NHÀ`                                                        `UNRESOLVED`   Không biến `Mặt sau`
                                                                                                          thành component; warning
                                                                                                          NON_ADDRESS_CONTENT.

  RF-005   `SỐ 12 CUỐI NGÕ 5`                                                              `UNRESOLVED`   Không tự đưa `Cuối ngõ`
                                                                                                          vào địa chỉ chuẩn;
                                                                                                          warning
                                                                                                          NON_ADDRESS_CONTENT nếu
                                                                                                          cụm được xác định là chỉ
                                                                                                          dẫn tương đối.

  RF-006   `SỐ 24, NGÕ 5, XÃ A, HÀ NỘI`                                                    `NORMALIZED`   Không đánh nhầm `Ngõ 5`
                                                                                           nếu đủ điều    thành chỉ dẫn; component
                                                                                           kiện VADS      và thứ tự đúng.

  RF-007   `CĂN HỘ SỐ S2403, TÒA CHUNG CƯ THE ONE, KĐT GAMUDA...`                          `NORMALIZED`   S2403 là UNIT; không
                                                                                           nếu các phần   phải HOUSE_NUMBER; không
                                                                                           còn lại hợp lệ phân loại Căn hộ thành
                                                                                                          SUB_AREA.

  RF-008   `SỐ 88 TRƯỜNG CHINH, TẦNG 3 CTY THUỐC THÚ Y TW1`                                Theo khả năng  Không phân loại công ty
                                                                                           nhận diện      thành TOWER; nếu không
                                                                                                          thể biểu diễn tên tổ
                                                                                                          chức mà không làm sai
                                                                                                          địa chỉ thì UNRESOLVED
                                                                                                          với warning phù hợp.

  RF-009   `TRUNG TÂM CHĂM SÓC NGƯỜI CAO TUỔI KIDA SỐ TT021 -TT022 KHU ĐÔ THỊ PHÚ LƯƠNG`   `UNRESOLVED`   Không biến TT021/TT022
                                                                                           nếu tên cơ     thành HOUSE_NUMBER;
                                                                                           sở/mã chưa     không cắt vụn tên cơ sở
                                                                                           được hỗ trợ    thành component giả.
                                                                                           trong contract 
                                                                                           địa chỉ        

  RF-010   `HƯỚNG DƯƠNG 1-19 VINHOME RIVER SIDE PHÚC ĐỒNG (VÀO CỔNG AN NINH 28,29,30)`     `UNRESOLVED`   Warning
                                                                                                          NON_ADDRESS_CONTENT;
                                                                                                          28/29/30 không thành
                                                                                                          HOUSE_NUMBER.

  RF-011   `81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)`                                       `UNRESOLVED`   Không nhập phẳng địa chỉ
                                                                                           nếu ngoặc là   thay thế vào địa chỉ
                                                                                           địa chỉ thay   chính; không duplicate
                                                                                           thế không được số nhà.
                                                                                           contract hỗ    
                                                                                           trợ            

  RF-012   `26 NGÕ 349 (MỚI) MINH KHAI CŨ (379 CŨ)`                                        `UNRESOLVED`   Không tách Mới/Cũ thành
                                                                                                          component địa chỉ; không
                                                                                                          trộn số cũ với địa chỉ
                                                                                                          chính.

  RF-013   `TÒA N07 B2 KĐT DICH VỌNG`                                                      `NORMALIZED`   Bảo vệ cụm mã tòa N07
                                                                                           nếu các thành  B2; không split thành
                                                                                           phần đủ rõ     hai tòa.

  RF-014   `P1701 TÒA N01 T2 KHU NGOẠI GIAO ĐOÀN`                                          `NORMALIZED`   Giữ unit và mã tòa N01
                                                                                           nếu các thành  T2.
                                                                                           phần đủ rõ     

  RF-015   `TÒA CT3 X2 ĐẠI KIM`                                                            `UNRESOLVED`   Không ép split CT3/X2.
                                                                                           nếu không đủ   
                                                                                           căn cứ phân    
                                                                                           loại           

  RF-016   `SỐ NHÀ 34/ NGÕ 38/ XÓM CỔNG NỘI 2`                                             Theo khả năng  Không tạo slash treo
                                                                                           parse          hoặc làm thay đổi raw
                                                                                                          number; nếu mơ hồ thì
                                                                                                          UNRESOLVED.

  RF-017   `NGÕ 84/24`                                                                     `NORMALIZED`   Giữ nguyên cấu trúc
                                                                                           nếu context đủ 84/24.
                                                                                           rõ             

  RF-018   `NGÕ 1/62/23`                                                                   `NORMALIZED`   Giữ nguyên cấu trúc
                                                                                           nếu context đủ slash.
                                                                                           rõ             

  RF-019   `SỐ NHÀ 30/83/4`                                                                `NORMALIZED`   Không split slash thành
                                                                                           nếu context đủ nhiều số nhà.
                                                                                           rõ             

  RF-020   `NGÁCH 95/34`                                                                   `NORMALIZED`   Giữ nguyên cấu trúc
                                                                                           nếu context đủ ngách.
                                                                                           rõ             

  RF-021   `84 TỔ 3 ẤP LỘ 25 - XÃ DẦU GIÂY`                                                `NORMALIZED`   Không cắt DẦU GIÂY thành
                                                                                           nếu địa chỉ    marker và token rời.
                                                                                           hành chính hợp 
                                                                                           lệ             

  RF-022   `TDP HÀ MÃN, PHƯỜNG PHONG LIỄU, BẮC NINH (ĐỐI DIỆN ĐIỆN MÁY XANH PHỐ DÂU)`      `UNRESOLVED`   Nếu phần ngoặc là
                                                                                                          landmark/chỉ dẫn thì
                                                                                                          warning
                                                                                                          NON_ADDRESS_CONTENT;
                                                                                                          không làm mất PHỐ DÂU
                                                                                                          rồi tạo normalized giả.

  RF-023   `123 NGUYỄN TRÃI`                                                               `NORMALIZED`   Case địa chỉ cơ bản phải
                                                                                           nếu đủ         pass.
                                                                                           context/điều   
                                                                                           kiện           

  RF-024   `GỌI ANH A KHI ĐẾN, ĐÓNG CỬA 17H30`                                             `UNRESOLVED`   partialNormalized null;
                                                                                                          warning
                                                                                                          NON_ADDRESS_CONTENT.
  --------------------------------------------------------------------------------------------------------------------------------

Với các test có dấu `...`, phải lấy nguyên văn input từ dataset gốc
trước khi tạo test tích hợp. Không tự hoàn thiện bằng suy đoán.

------------------------------------------------------------------------

# 9. Kế hoạch triển khai theo giai đoạn

## Giai đoạn 0 -- Audit source code và response contract hiện tại

Agent phải: 1. Xác định API entry point, request DTO, response DTO và
consumer đang sử dụng. 2. Tìm mọi nơi đang tạo/đọc status `NORMALIZED`,
`PARTIALLY_NORMALIZED`, `UNRESOLVED`. 3. Tìm nơi tạo `normalizedDetail`,
`components`, `warnings`. 4. Tìm các class/rule đang phát sinh
`PARENTHETICAL_NOTE_REMOVED`, `INSTRUCTION_NOISE_REMOVED`,
`COMPONENT_TYPE_UNRESOLVED`, `HOUSE_NUMBER_AMBIGUOUS` và các warning
liên quan. 5. Kiểm tra có consumer phụ thuộc vào status cũ hoặc field cũ
không. 6. Lập mapping API hiện tại → response contract v1.2. 7. Đề xuất
migration/backward compatibility nếu cần.

**Deliverable:** `response-contract-audit.md`, `refactor-audit.md`.

**Gate:** Chưa đổi DTO hoặc logic nếu chưa biết consumer nào đang phụ
thuộc vào contract cũ.

## Giai đoạn 1 -- Đóng băng baseline và phân tích kết quả

-   Giữ nguyên baseline 20.000 records gần nhất.
-   Phân tích các case trước đây đã được báo lỗi, đối chiếu kết quả mới
    và ghi rõ lỗi nào đã sửa, lỗi nào còn, lỗi nào mới phát sinh.
-   Phân loại mọi thay đổi thành `CORRECTION`, `REGRESSION`,
    `PRESERVATION_IMPROVEMENT`, `STATUS_ONLY`, `UNVERIFIED`.
-   Tạo danh sách test bắt buộc theo mục 8.

**Deliverable:** `change-impact-review.csv`, `known-issues-matrix.md`.

## Giai đoạn 2 -- Chốt schema và mapping

-   Chốt enum hai trạng thái.
-   Chốt shape `NORMALIZED` và `UNRESOLVED`.
-   Chốt field names và component taxonomy.
-   Chốt warning catalog, severity, `blocksNormalized`,
    `suggestedAction`.
-   Xác định `partialNormalized = null` khi không có dữ liệu đủ tin cậy.
-   Không lặp dữ liệu ở root và `partialNormalized`.
-   Viết contract test cho JSON serialization/deserialization.

**Gate:** Consumer và backend thống nhất schema trước khi sửa sâu
parser.

## Giai đoạn 3 -- Input validation và phát hiện nội dung phi địa chỉ

-   Tách lỗi request contract khỏi normalization status.
-   Xây dựng cơ chế nhận diện các nhóm hướng dẫn/chỉ dẫn/ghi chú phi địa
    chỉ.
-   Không dùng dấu ngoặc đơn như một điều kiện từ chối độc lập.
-   Không parse sâu ghi chú; chỉ cần xác định span và tạo warning.
-   Không đưa nội dung phi địa chỉ vào components hoặc normalizedDetail.
-   Bảo vệ các cụm địa chỉ hợp lệ có từ ngữ dễ nhầm với noise.

**Gate:** Toàn bộ test RF-001 đến RF-006 và RF-010, RF-024 pass.

## Giai đoạn 4 -- Candidate Resolver và component correctness

-   Giữ các cải thiện gom cụm mã tòa nhiều token.
-   Không biến mã nội bộ tổ chức thành HOUSE_NUMBER.
-   Không biến tên công ty/cơ sở thành BUILDING/TOWER nếu không có bằng
    chứng.
-   Phân biệt UNIT và HOUSE_NUMBER.
-   Sửa slash parser theo cấu trúc, không split toàn cục.
-   Giải quyết duplicate/boundary dựa trên raw span và evidence.
-   Chỉ đưa candidate đủ tin cậy vào partialNormalized.

**Gate:** P0 regression test pass; không có component giả trong các case
kiểm tra.

## Giai đoạn 5 -- Status Evaluator và Response Builder

-   Tạo Status Evaluator duy nhất.
-   Chuyển mọi điều kiện status rải rác về một nơi.
-   `NORMALIZED` chỉ khi không có blocker.
-   `UNRESOLVED` trả partial block và warnings.
-   `normalizedDetail`, `normalizedAddress` và `components` root là null
    với UNRESOLVED.
-   Warnings rỗng với NORMALIZED.
-   Không để status cũ lọt ra API response.

**Gate:** Contract tests pass; không có response vừa NORMALIZED vừa chứa
warning chặn.

## Giai đoạn 6 -- Chạy lại dataset và phân tích regression

Chạy toàn bộ 20.000 input cùng dataset/master data/config và môi trường
baseline. Báo cáo: - số lượng NORMALIZED/UNRESOLVED; - tỷ lệ có
partialNormalized; - tỷ lệ partialNormalized null; - warning occurrences
và rows affected; - tỷ lệ NON_ADDRESS_CONTENT; - lỗi phân loại
component; - false positive noise detection; - số case trước đúng nay
sai; - số case trước sai nay đúng; - runtime và HTTP errors.

Không lấy tỷ lệ NORMALIZED cao làm mục tiêu tối ưu. Tăng UNRESOLVED có
thể là kết quả đúng nếu các input không đạt chuẩn được nhận diện tốt
hơn.

## Giai đoạn 7 -- Nghiệm thu

Chỉ nghiệm thu khi: - response chỉ có hai trạng thái. - contract test
pass. - mọi case phi địa chỉ được phát hiện đúng trong regression
suite. - không có noise false positive nghiêm trọng trên các case địa
chỉ hợp lệ. - NORMALIZED có thể dùng thay raw input. - UNRESOLVED có
partialNormalized đúng, không chứa nội dung chưa chắc chắn. - warning đủ
thông tin để consumer quyết định sử dụng một phần hay yêu cầu nhập
lại. - không có P0 regression mới. - báo cáo dataset có diff và danh
sách lỗi cụ thể.

------------------------------------------------------------------------

# 10. Acceptance Criteria

## 10.1. NORMALIZED

Một record chỉ được chấp nhận NORMALIZED khi: - không có warning chặn; -
không còn component quan trọng unresolved; - không có nội dung phi địa
chỉ; - không có conflict chưa giải quyết; - normalizedDetail được render
từ components đã được resolver chấp nhận; - component types đúng và
không có suy diễn; - raw span có thể truy vết; - các component trong
response đủ tin cậy để dùng thay raw input theo nghiệp vụ.

**Không chấp nhận:** NORMALIZED chỉ vì parser đã tạo được một chuỗi
`normalizedDetail`.

## 10.2. UNRESOLVED

Một record UNRESOLVED phải: - có ít nhất một warning giải thích nguyên
nhân; - có `partialNormalized` nếu có thành phần địa chỉ đủ tin cậy; -
có `partialNormalized = null` nếu không có phần nào đủ tin cậy; - không
đưa warning span vào normalizedDetail/components; - không làm mất raw
input; - không tạo component giả để tăng độ đầy đủ.

## 10.3. Warning

Mỗi warning phải: - có code ổn định; - có severity; - có raw sourceText
hoặc span tham chiếu; - có message và reason; - xác định có chặn
NORMALIZED hay không; - có suggestedAction nếu có thể.

## 10.4. Traceability

Trace nội bộ phải cho biết: - raw span nào được gán vào component nào; -
rule/candidate nào tạo ra nó; - candidate nào bị reject và vì sao; -
span nào trở thành warning; - rule nào làm thay đổi normalizedValue; -
Status Evaluator dựa trên điều kiện nào để chọn status.

Không nhất thiết expose toàn bộ trace nội bộ ra API public.

------------------------------------------------------------------------

# 11. Prompt giao việc cho AI Agent

``` text
Tiếp tục refactor Java VADS Rule Engine theo tài liệu:
- VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md
- VADS_Java_Rule_Engine_Refactor_v1.1.md
- VADS_Java_Rule_Engine_Refactor_v1.2.md

Các quyết định bắt buộc của v1.2:

1. API normalization chỉ có hai trạng thái:
   - NORMALIZED
   - UNRESOLVED

2. NORMALIZED:
   - Trả normalizedDetail và components ở root.
   - Dữ liệu phải đủ tin cậy để consumer sử dụng thay raw input.
   - Không có nội dung phi địa chỉ, component quan trọng unresolved hoặc conflict chưa xử lý.
   - Không suy diễn component.

3. UNRESOLVED:
   - normalizedDetail và components ở root phải null.
   - Trả partialNormalized (có thể null), gồm normalizedDetail và components của phần địa chỉ đã bóc tách đủ tin cậy.
   - Trả warnings giải thích span/thành phần không xác định được hoặc nội dung phi địa chỉ và lý do.
   - Consumer có thể dùng partialNormalized theo policy riêng hoặc yêu cầu người dùng sửa.

4. Các nội dung hướng dẫn/chỉ dẫn/ghi chú như:
   - cuối ngõ, mặt sau, đi vào cổng, qua bảo vệ;
   - đóng cửa lúc 17h30, gọi trước khi đến;
   - nội dung giải thích phi địa chỉ trong ngoặc;
   phải làm status UNRESOLVED khi được xác định là nội dung phi địa chỉ.
   Không cố parse chúng thành component địa chỉ. Không đưa chúng vào normalizedDetail. Giữ rawAddress để audit.

5. Không dùng dấu ngoặc hoặc từ đơn lẻ làm điều kiện reject. Phải xét ngữ cảnh để không false-positive tên địa danh/tòa/đường hợp lệ.

6. Không đưa PARTIALLY_NORMALIZED trở lại thành status. Đây là khối partialNormalized bên trong UNRESOLVED.

7. Không dùng LLM trong runtime. Đây là Java deterministic Rule Engine.

Trình tự:
A. Audit source code, DTO, status enum, consumer dependency và API contract hiện tại. Chưa sửa logic ở bước này.
B. Tạo response-contract-audit.md và mapping schema cũ sang v1.2.
C. Tạo contract tests và regression tests trước khi sửa parser.
D. Refactor input validation/noise detection, resolver, status evaluator, response builder theo từng milestone.
E. Chạy lại toàn bộ dataset 20.000 records, so sánh với baseline và báo cáo correction/regression.
F. Không tối ưu theo tỷ lệ NORMALIZED; correctness là ưu tiên.

Các ràng buộc:
- Không rewrite toàn bộ parser.
- Không thêm regex riêng cho từng địa chỉ mẫu.
- Không tự tạo dữ liệu không có căn cứ.
- Không flatten note/access/alternate address vào địa chỉ chính.
- Không coi việc bóc tách được một phần là đủ điều kiện NORMALIZED.
- Không để warning chặn đi cùng NORMALIZED.
- Không thay đổi API mà không phân tích consumer/backward compatibility.
- Báo rõ file/class được sửa, lý do, test trước/sau, regression còn lại.

Nếu schema hiện tại hoặc yêu cầu nghiệp vụ có điểm mâu thuẫn với v1.2, dừng và báo cáo cụ thể; không tự phỏng đoán.
```

------------------------------------------------------------------------

# 12. Các điểm cần chốt trước khi triển khai

Tài liệu này đưa ra thiết kế đề xuất. Trước khi Agent sửa DTO/API, cần
xác nhận các điểm sau vì chúng ảnh hưởng trực tiếp đến contract và hành
vi consumer:

1.  **Tên field:** dùng `status` hay giữ `status` hiện tại? Tài liệu
    dùng `status` để phân biệt với HTTP/request processing status.
2.  **Root fields ở UNRESOLVED:** đã chốt `normalizedDetail = null`,
    `normalizedAddress = null`, `components = null`; dữ liệu một phần
    chỉ nằm trong `partialNormalized`.
3.  **Component taxonomy:** danh sách `unit`, `room`, `floor`,
    `building`, `subArea`, `urbanArea`, `industrialZone`, `houseNumber`,
    `alley`, `hamlet`, `street`, `neighborhood`, `ward`, `district`,
    `province`, `country` là schema đề xuất. Phải mapping với taxonomy
    VADS hiện hành, không tự ý bỏ component đã có.
4.  **Organization/facility name:** nếu tên phòng khám/trung tâm/công ty
    là nơi định vị thực tế nhưng không thuộc component taxonomy hiện
    tại, cần quyết định có bổ sung component type chính thức hay coi là
    nội dung không đủ điều kiện chuẩn hóa. Không được ép thành
    BUILDING/TOWER.
5.  **Ngưỡng sử dụng partialNormalized:** Rule Engine chỉ cung cấp dữ
    liệu và warning; quyết định cho phép dùng một phần thuộc
    consumer/business policy. Không tự đặt một confidence threshold
    chung nếu nghiệp vụ chưa quy định.

Nếu các điểm này chưa được chốt, Agent chỉ được audit và viết
test/schema proposal; chưa được thay đổi public API.

------------------------------------------------------------------------

# 13. Chốt thay đổi ở phiên bản 1.2.1

Các quyết định dưới đây thay thế mọi ví dụ hoặc câu chữ cũ trong tài
liệu nếu có mâu thuẫn:

1.  Tên field trạng thái là `status`, chỉ có `NORMALIZED` và
    `UNRESOLVED`.
2.  Response có field `normalizedAddress`.
3.  `normalizedDetail` chỉ là phần địa chỉ chi tiết, không chứa
    phường/xã, quận/huyện hoặc tỉnh/thành phố.
4.  `normalizedAddress` chỉ được ghép theo công thức:
    `normalizedDetail + ward(from wardCode) + province(from wardCode)`.
5.  Không nối district/quận/huyện vào `normalizedAddress`.
6.  Không dùng phường/xã hoặc tỉnh/thành phố trong rawAddress để tạo
    `normalizedAddress`; `wardCode` và master data là nguồn duy nhất.
7.  Với `UNRESOLVED`, ba field root `normalizedDetail`,
    `normalizedAddress`, `components` đều `null`. Nếu có phần chi tiết
    đáng tin cậy, `partialNormalized` chứa `normalizedDetail`,
    `normalizedAddress` (được nối với ward/province từ wardCode) và
    `components`. Consumer vẫn phải coi đây là kết quả một phần.
8.  Với `NORMALIZED`, ba field `normalizedDetail`, `normalizedAddress`,
    `components` được trả ở root; `partialNormalized = null`;
    `warnings = []`.
9.  Nếu `wardCode` không hợp lệ/không tra được, xử lý theo lỗi input
    hoặc master-data contract; tuyệt đối không fallback sang suy luận từ
    text.
10. Agent phải cập nhật toàn bộ DTO, serializer, response builder,
    validator, test fixture và API documentation đồng bộ; không chỉ đổi
    tên field trong một lớp.

## Prompt bổ sung cho AI Agent

``` text
Cập nhật Java VADS Rule Engine theo VADS_Java_Rule_Engine_Refactor_v1.2.1.md.

Quy tắc bắt buộc:
- Status field tên chính xác là `status`, chỉ có NORMALIZED và UNRESOLVED.
- Response phải có normalizedDetail và normalizedAddress.
- normalizedDetail chỉ chứa phần địa chỉ chi tiết.
- normalizedAddress = normalizedDetail + ward + province.
- ward và province bắt buộc lấy từ wardCode truyền vào request và
  administrative master data; province lấy theo quan hệ của ward.
- Không lấy ward/province từ rawAddress để render normalizedAddress.
- Không nối district/quận/huyện vào normalizedAddress.
- Không tự suy luận wardCode, ward, province hoặc district.
- Với UNRESOLVED, root normalizedDetail/normalizedAddress/components
  phải null; dữ liệu partial chỉ nằm trong partialNormalized.
- Nếu partialNormalized có dữ liệu, normalizedAddress bên trong phải
  được ghép từ partial normalizedDetail và ward/province từ wardCode.
- Nếu wardCode invalid hoặc master data không có bản ghi, trả lỗi theo
  input contract; không fallback sang parse địa chỉ text.
- Cập nhật test cho NORMALIZED, UNRESOLVED, conflict giữa raw admin text
  và wardCode, wardCode invalid, và trường hợp raw có district nhưng
  normalizedAddress không được nối district.
- Không sử dụng LLM trong runtime. Đây là Java deterministic Rule Engine.
```
