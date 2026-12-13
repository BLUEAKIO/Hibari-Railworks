import unittest

from release_version import parse_version


class ReleaseVersionTest(unittest.TestCase):
    def test_release_and_prerelease(self):
        for version in ["1.0.0", "1.1.0-pre1", "1.2.3-rc.2", "1.2.3+build.5"]:
            for v in ["", "v"]:
                self.assertEqual(version, parse_version("1.20.1-" + v + version, "1.20.1"))

    def test_rejects_shell_and_output_injection(self):
        for version in ["$(id)", "1.0.0$(id)", "1.0.0`id`", '1.0.0";id',
                        "1.0.0\nother=value", "1.0.0/../../x", "1.0.0*",
                        "1.0.0 --init-script=x", "1.0.0-", "1.0.0+", "", "1.0"]:
            with self.subTest(version=version), self.assertRaises(ValueError):
                parse_version("1.20.1-v" + version, "1.20.1")

    def test_wrong_minecraft_version(self):
        with self.assertRaises(ValueError):
            parse_version("1.20.2-v1.0.0", "1.20.1")


if __name__ == "__main__":
    unittest.main()
