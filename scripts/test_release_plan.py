"""python3 scripts/test_release_plan.py (läuft auch in der CI)."""
import unittest

from release_plan import channels, parse, previous

TAGS = ["v0.5.11", "v1.0.0-beta.6", "v1.0.0", "v1.1.0-beta.2", "v1.1.0-beta.10"]


def moved(version, tags=TAGS):
    return channels(parse(version), tags + ["v" + version])


class ReleasePlanTest(unittest.TestCase):
    def test_hotfix_laesst_die_neuere_beta_stehen(self):
        self.assertEqual(moved("1.0.1"), ["latest"])

    def test_vorversion_bewegt_nur_beta(self):
        self.assertEqual(moved("1.1.0-beta.11"), ["beta"])

    def test_stabile_version_nach_ihrer_beta_bewegt_beides(self):
        self.assertEqual(moved("1.1.0"), ["latest", "beta"])

    def test_hotfix_ohne_laufende_beta_bewegt_beides(self):
        self.assertEqual(moved("1.1.1", TAGS + ["v1.1.0"]), ["latest", "beta"])

    def test_hotfix_fuer_eine_alte_linie_bewegt_nichts(self):
        self.assertEqual(moved("1.0.2", TAGS + ["v1.1.0"]), [])

    def test_alte_vorversion_bewegt_nichts(self):
        self.assertEqual(moved("1.1.0-beta.9"), [])

    def test_notizen_seit_der_vorigen_version(self):
        self.assertEqual(previous(parse("1.0.1"), TAGS), "v1.0.0")
        self.assertEqual(previous(parse("1.1.0"), TAGS), "v1.0.0")
        self.assertEqual(previous(parse("1.1.0-beta.11"), TAGS + ["v1.0.1"]), "v1.1.0-beta.10")
        self.assertEqual(previous(parse("1.1.0-beta.1"), ["v1.0.0", "v1.0.0-beta.6"]), "v1.0.0")
        self.assertEqual(previous(parse("1.0.0"), []), "")

    def test_fremde_tags_zaehlen_nicht(self):
        for bad in ("1.0.1-hotfix", "1.0", "nightly", "1.0.0-beta.0", "1.0.0-beta.100"):
            self.assertIsNone(parse(bad))
        self.assertEqual(moved("1.0.1", ["nightly", "v9.9.9-rc.1", "v1.0.0"]), ["latest", "beta"])


if __name__ == "__main__":
    unittest.main()
