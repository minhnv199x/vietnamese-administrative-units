import unittest
from mine_numbered_streets import boundaries


class PairEvidenceTest(unittest.TestCase):
    def test_local_and_province_thresholds(self):
        street = "dinh cong"
        first = ("00331", "176", street)
        second = ("00352", "176", street)
        roads = {("00331", street): {"a", "b", "c"}, ("00352", street): {"d", "e", "f"}}
        counts = {first: 2, second: 6}
        raw = {first: {"sample"}, second: {"sample"}}
        self.assertEqual(set(boundaries(counts, roads, raw)), {first, second})
        raw[second].add("another")
        self.assertEqual(set(boundaries(counts, roads, raw)), {first, second, ("*", "176", street)})
        roads["00331", street].remove("a")
        self.assertEqual(set(boundaries(counts, roads, raw)), {second})
        self.assertEqual(set(boundaries(counts, roads, {})), set())


if __name__ == '__main__':
    unittest.main()
