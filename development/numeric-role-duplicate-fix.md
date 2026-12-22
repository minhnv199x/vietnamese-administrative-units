# Numeric role vs false DUPLICATE_COMPONENT

## Root cause

Not Duplicate Resolver comparing UNIT vs HOUSE_NUMBER (different types are never paired).

Bare apartment numbers (`1206 TOÀ HH3B … SỐ 32`) were typed as `HOUSE_NUMBER` by pattern, then
`reclassifyHouseNumberBeforeTowerCode` **aborted whenever any STREET existed**, so both `1206` and
`32` stayed `HOUSE_NUMBER` → same-role conflict → blocking `DUPLICATE_COMPONENT`.

## Fix

In `VadsComponentRecognizer.reclassifyHouseNumberBeforeTowerCode`:

- Keep apartment-shape + tower-neighbor evidence (not digit length alone).
- If a street chain is present, still promote when a **later** `HOUSE_NUMBER` can hold the street address.
- Also allow apartment immediately **after** a tower code when a later street house exists.

Duplicate Resolver unchanged in behavior for true same-role conflicts (`SỐ 1206, SỐ 32` still blocks).

## Tests

`NumericRoleDuplicateTest` — explicit UNIT+HOUSE, ROOM+HOUSE, FLOOR+UNIT, bare+tower promote,
true duplicate merge/ambiguity, cross-type unit+house never warns.
