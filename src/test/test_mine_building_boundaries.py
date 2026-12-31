import csv
import tempfile
import unittest
from pathlib import Path

from mine_building_boundaries import mine


class EvidenceTest(unittest.TestCase):
    def test_ward_scope_deduplication_and_review_only(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp)
            evidence = directory / 'db.tsv'
            source = directory / 'raw.csv'
            output = directory / 'review.csv'
            name, number, street = 'Garden 2', '136', 'Hồ Tùng Mậu'
            combined = f'{name} {number} {street}'
            with evidence.open('w', encoding='utf8', newline='') as stream:
                writer = csv.writer(stream, delimiter='\t')
                for ward in ('00123', '00124'):
                    for fields in [(combined, combined, '', ''), (name, name, '', ''),
                                   (name, '', number, street)]:
                        writer.writerow([ward, *(s.encode().hex() for s in fields), 1])
            with source.open('w', encoding='utf8', newline='') as stream:
                writer = csv.writer(stream)
                writer.writerow(['wardcode', 'rawdetailaddress'])
                for ward in ('00123', '00124'):
                    for n in (1, 1, 2):
                        writer.writerow([ward, f'{n} đường {street}'])
                    for _ in range(2):
                        writer.writerow([ward, f'{name}, {number} {street}'])
                writer.writerow(['00123', f'3 đường {street}'])
            mine(evidence, source, output)
            with output.open(encoding='utf-8-sig', newline='') as stream:
                self.assertEqual(list(csv.reader(stream))[1:], [
                    ['00123', 'garden 2', '136', 'hồ tùng mậu', '1', '1', '3', '1']])


if __name__ == '__main__':
    unittest.main()
