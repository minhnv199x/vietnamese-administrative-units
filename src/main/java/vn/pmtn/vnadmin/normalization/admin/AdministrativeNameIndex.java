package vn.pmtn.vnadmin.normalization.admin;

import java.util.List;
import java.util.Set;

/** Name lookup over current and legacy administrative catalogs. */
public interface AdministrativeNameIndex {

    /** Units whose name produces {@code lookupKey} (see {@link AdminNameKeys}). */
    List<AdminNameEntry> find(String lookupKey);

    /** Legacy province codes whose territory now belongs (fully or partly) to the given current province. */
    Set<String> legacyProvinceCodesOf(String currentProvinceCode);
}
