package vn.pmtn.vnadmin.api;

import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.pmtn.vnadmin.api.dto.CompactResolveResponse;
import vn.pmtn.vnadmin.api.dto.CompactUnitInfo;
import vn.pmtn.vnadmin.api.dto.ConvertRequest;
import vn.pmtn.vnadmin.api.dto.ConvertResponse;
import vn.pmtn.vnadmin.api.dto.ParseRequest;
import vn.pmtn.vnadmin.api.dto.ProvinceConvertRequest;
import vn.pmtn.vnadmin.api.dto.ResolveRequest;
import vn.pmtn.vnadmin.api.dto.ResolveResponse;
import vn.pmtn.vnadmin.batch.BatchConvertService;
import vn.pmtn.vnadmin.mapping.service.AddressResolveService;
import vn.pmtn.vnadmin.mapping.service.ConvertService;
import vn.pmtn.vnadmin.mapping.service.ProvinceConvertService;
import vn.pmtn.vnadmin.parser.AddressParseService;
import vn.pmtn.vnadmin.parser.AdminUnit;
import vn.pmtn.vnadmin.parser.ParseMode;

@RestController
@RequestMapping("/api/v1")
public class ConvertParseController {

    private final AddressParseService addressParseService;
    private final ConvertService convertService;
    private final ProvinceConvertService provinceConvertService;
    private final AddressResolveService addressResolveService;
    private final BatchConvertService batchConvertService;

    public ConvertParseController(AddressParseService addressParseService,
                                  ConvertService convertService,
                                  ProvinceConvertService provinceConvertService,
                                  AddressResolveService addressResolveService,
                                  BatchConvertService batchConvertService) {
        this.addressParseService = addressParseService;
        this.convertService = convertService;
        this.provinceConvertService = provinceConvertService;
        this.addressResolveService = addressResolveService;
        this.batchConvertService = batchConvertService;
    }

    @PostMapping("/parse")
    public AdminUnit parse(@RequestBody ParseRequest request) {
        return addressParseService.parse(
                request.getAddress(),
                ParseMode.from(request.getMode()),
                request.isKeepStreet(),
                request.getLevel());
    }

    @PostMapping("/convert")
    public ConvertResponse convert(@RequestBody ConvertRequest request) {
        return convertService.convert(request);
    }

    /** Legacy province/city → new province only (exact name match; derived from ward_mapping). */
    @PostMapping("/convert/province")
    public CompactUnitInfo convertProvince(@RequestBody ProvinceConvertRequest request) {
        return provinceConvertService.convert(request);
    }

    /** Free-text that may be new or legacy: prefer FROM_2025, else convert to new. */
    @PostMapping("/resolve")
    public ResolveResponse resolve(@RequestBody ResolveRequest request) {
        return addressResolveService.resolve(request);
    }

    /** Same as /resolve with a compact client-facing payload. */
    @PostMapping("/resolve/compact")
    public CompactResolveResponse resolveCompact(@RequestBody ResolveRequest request) {
        return addressResolveService.resolveCompact(request);
    }

    @PostMapping("/convert/batch")
    public List<ConvertResponse> convertBatch(@RequestPart("file") MultipartFile file) throws Exception {
        return batchConvertService.convertCsv(file);
    }
}
