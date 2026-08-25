package vn.pmtn.vnadmin.parser;

import org.springframework.stereotype.Service;

@Service
public class AddressParseService {

    private final From2025AddressParser from2025AddressParser;
    private final LegacyAddressParser legacyAddressParser;

    public AddressParseService(From2025AddressParser from2025AddressParser,
                               LegacyAddressParser legacyAddressParser) {
        this.from2025AddressParser = from2025AddressParser;
        this.legacyAddressParser = legacyAddressParser;
    }

    public AdminUnit parse(String address, ParseMode mode, boolean keepStreet, int level) {
        ParseMode effective = mode == null ? ParseMode.latest() : mode;
        int resolvedLevel = level;
        if (resolvedLevel <= 0) {
            resolvedLevel = effective == ParseMode.LEGACY ? 3 : 2;
        }
        if (effective == ParseMode.LEGACY) {
            return legacyAddressParser.parse(address, keepStreet, resolvedLevel);
        }
        return from2025AddressParser.parse(address, keepStreet, resolvedLevel);
    }
}
