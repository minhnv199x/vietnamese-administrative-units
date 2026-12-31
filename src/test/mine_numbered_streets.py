"""Build offline address evidence from headerless building_evidence.sql output and data-9.csv."""
import csv
import json
import re
import unicodedata
from collections import Counter, defaultdict


def fold(text):
    text = unicodedata.normalize("NFD", text.lower()).replace("đ", "d")
    return ' '.join(re.findall(r'[a-z0-9]+', ''.join(c for c in text if not unicodedata.combining(c))))


def mine(evidence, raw, snapshots):
    wards = set()
    roads = defaultdict(set)
    explicit = defaultdict(set)
    with open(raw, encoding='utf-8-sig', newline='') as source, open(snapshots, encoding='utf8') as corpus:
        for row, line in zip(csv.DictReader(source), corpus, strict=True):
            ward = row['wardcode'].strip().zfill(5)
            if not (json.loads(line)['full'] or '').endswith('Thành phố Hà Nội'):
                continue
            wards.add(ward)
            text = ' '.join(row['rawdetailaddress'].lower().split())
            for m in re.finditer(r'\b(?:([1-9]\d{1,3}[a-z]?) )?(?:đường|phố) ([^\d,;./()\-]+)', text):
                street = fold(m[2])
                if 2 <= len(street.split()) <= 5:
                    roads[ward, street].add(text)
                    if m[1]:
                        explicit[ward, m[1], street].add(text)
    pairs = Counter()
    with open(evidence, encoding='utf-8-sig', newline='') as data:
        for ward, name, alias, number, street, count in csv.reader(data, delimiter='\t'):
            if ward not in wards:
                continue
            name, number, street = [fold(bytes.fromhex(x).decode()) for x in (name, number, street)]
            if street and re.fullmatch('[1-9][0-9]{1,3}[a-z]?', number):
                pairs[ward, number, street] += int(count)
    return pairs, roads, explicit

def boundaries(pairs, roads, explicit):
    totals = Counter()
    samples = defaultdict(set)
    for (ward, number, street), count in pairs.items():
        if len(roads.get((ward, street), ())) < 3:
            continue
        raw = explicit.get((ward, number, street), set())
        totals[number, street] += count
        samples[number, street].update(raw)
        if count >= 2 and raw:
            yield ward, number, street
    for (number, street), count in totals.items():
        if count >= 8 and len(samples[number, street]) >= 2:
            yield '*', number, street


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ('evidence', 'raw', 'snapshots', 'output'):
        parser.add_argument(arg)
    args = parser.parse_args()
    rows = sorted(boundaries(*mine(args.evidence, args.raw, args.snapshots)))
    with open(args.output, 'x', encoding='utf8', newline='\n') as out:
        print('# Hanoi only. ward (* for province fallback)|number|street', file=out)
        for row in rows:
            print('|'.join(row), file=out)
