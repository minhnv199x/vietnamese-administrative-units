"""Compare ordered snapshots from NormalizationCorpus, run from project root."""
import csv
import json
import re
from collections import Counter
from itertools import zip_longest
from pathlib import Path

ROOT = Path("target")
TOWERS = ("BUILDING=", "TOWER=")
PROTECTED = re.compile(r"\b(?:landmark\s*72|gemek\s*2|licogi\s*(?:13|19)|ctc\s*789|park\s*12)\b", re.I)
CUES = re.compile(r"\b(?:cạnh|gần|đối diện|đằng sau|đến gọi điện|mặt đường)\b", re.I)


def protected(parts):
    return Counter(m.group().casefold() for p in parts if p.startswith(TOWERS) for m in PROTECTED.finditer(p))


def compare():
    counts = Counter()
    statuses = Counter()
    transitions = Counter()
    with (ROOT / "before.jsonl").open(encoding="utf8") as before, \
            (ROOT / "after.jsonl").open(encoding="utf8") as after, \
            (ROOT / "building-diff.csv").open("w", encoding="utf-8-sig", newline="") as out:
        writer = csv.writer(out)
        writer.writerow(["record", "change", "old_status", "new_status", "old_parts", "new_parts",
                         "new_warnings", "new_unresolved", "old_detail", "new_detail"])
        for i, (a, b) in enumerate(zip_longest(before, after), 1):
            if not a or not b:
                raise ValueError(f"Missing record {i}")
            x = json.loads(a)
            y = x if a == b else json.loads(b)
            statuses["before", x["status"]] += 1
            statuses["after", y["status"]] += 1
            old, new = x["parts"], y["parts"]
            if protected(old):
                counts["protected"] += 1
                if protected(old) - protected(new):
                    counts["protected_lost"] += 1
            for label, parts in (("before", old), ("after", new)):
                if any(CUES.search(p) for p in parts if p.startswith(TOWERS)):
                    counts["cue_" + label] += 1
            if a == b:
                counts["unchanged"] += 1
                continue
            added = Counter(new) - Counter(old)
            lost = Counter(old) - Counter(new)
            if any(not p.startswith((*TOWERS, "STREET=")) for p in lost):
                counts["other_components_lost"] += 1
            if any(p.startswith("STREET=") for p in lost):
                kind = "street_reference"
                for street in (p for p in lost if p.startswith("STREET=")):
                    trimmed = re.sub(r" (?:cạnh|gần|đối diện|đằng sau)$", "", street, flags=re.I)
                    if trimmed not in added:
                        counts["unexpected_street_change"] += 1
            elif any(p.startswith("STREET=") for p in added):
                kind = "split"
                if not any(p.startswith("HOUSE_NUMBER=") for p in added):
                    counts["missing_house"] += 1
            elif added:
                kind = "note"
            else:
                kind = "reference"
            transitions[kind, x["status"], y["status"]] += 1
            # JSON strings keep spreadsheet programs from executing user-provided formulas.
            writer.writerow([i, kind, x["status"], y["status"], *(
                json.dumps(v, ensure_ascii=False) for v in
                (old, new, y["warnings"], y["unresolved"], x["detail"], y["detail"]))])
    with (ROOT / "building-diff.csv").open(encoding="utf-8-sig", newline="") as diff, \
            (ROOT / "building-review.csv").open("w", encoding="utf-8-sig", newline="") as review:
        changes = csv.reader(diff)
        output = csv.writer(review)
        output.writerow(next(changes))
        output.writerows(row for row in changes if row[2] != row[3] or row[1] == "street_reference")
    print(statuses, transitions, counts, sep="\n")


if __name__ == "__main__":
    compare()