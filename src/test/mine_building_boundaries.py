"""Mine review candidates only. No DB writes or changes to production resources."""
import argparse
import csv
import re
from collections import Counter, defaultdict


def key(text):
    return ' '.join(text.lower().split())


def mine(evidence, source, output):
    names = defaultdict(set)
    pairs = Counter()
    with open(evidence, encoding='utf-8-sig', newline='') as stream:
        for ward, name, alias, number, street, count in csv.reader(stream, delimiter='\t'):
            name, alias, number, street = [
                key(bytes.fromhex(x).decode()) for x in (name, alias, number, street)]
            if street:
                pairs[ward, name, number, street] += int(count)
            else:
                names[ward].update((name, alias))

    # Count distinct raw details, not repeat deliveries. A street alone is never sufficient.
    roads = defaultdict(set)
    separate = defaultdict(set)
    with open(source, encoding='utf-8-sig', newline='') as stream:
        for row in csv.DictReader(stream):
            ward = row['wardcode'].strip().zfill(5)
            detail = key(row['rawdetailaddress'])
            for match in re.finditer(r'\b(?:đường|phố) ([^\d,;.()/\-]+)', detail):
                roads[ward, match[1].strip()].add(detail)
            for match in re.finditer(
                    r'(?:, *| - | số | đường | phố )(?:(?:số )?(\d+[a-z]?) )?'
                    r'(?:đường |phố )?([^\d,;.()/\-]+)(?=,|;|$)', detail):
                before = detail[:match.start()].strip()
                for size in range(1, min(6, len(before.split())) + 1):
                    name = ' '.join(before.split()[-size:])
                    number, street = match[1] or '', match[2].strip()
                    combined = ' '.join(filter(None, (name, number, street)))
                    if combined in names[ward]:
                        separate[ward, name, number, street].add(detail)

    candidates = []
    for ward, values in names.items():
        for combined in values:
            words = combined.split()
            for i in range(1, min(7, len(words)-1)):
                name = ' '.join(words[:i])
                if len(name) < 3 or not name[0].isalpha():
                    continue
                number = words[i] if re.fullmatch(r'[1-9]\d{1,3}[a-z]?', words[i]) else ''
                street = ' '.join(words[i + bool(number):])
                if not 2 <= len(street.split()) <= 5 or not street.replace(' ', '').isalpha():
                    continue
                k = ward, name, number, street
                raw = len(separate.get(k, ()))
                db = pairs[k]
                road = len(roads.get((ward, street), ()))
                if ward.isdigit() and len(ward) == 5 and road >= 3 and (raw or db):
                    candidates.append((*k, raw, db, road, int(name in values)))

    with open(output, 'w', encoding='utf-8-sig', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['ward', 'name', 'number', 'street', 'distinct_raw',
                         'addresses', 'street_examples', 'standalone'])
        for row in sorted(candidates, key=lambda r: (-(r[4]+r[5]), r)):
            writer.writerow(row)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('evidence', help='headerless TSV from building_evidence.sql')
    parser.add_argument('source', help='CSV with wardcode and rawdetailaddress')
    parser.add_argument('output', help='review CSV')
    mine(**vars(parser.parse_args()))
