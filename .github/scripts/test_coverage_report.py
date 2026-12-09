"""Tests for coverage_report.py. Run: python3 -m unittest discover -s .github/scripts -p 'test_*.py'"""
import json
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from io import StringIO
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import coverage_report  # noqa: E402


def kover_xml(name: str, missed: int, covered: int) -> str:
    # Shape of a real Kover 0.9 report: per-class counters first, report-level counters last.
    return (
        '<?xml version="1.0" ?>\n'
        f'<report name="Kover Gradle Plugin XML report for {name}">\n'
        '<package name="p"><class name="p/A"><counter type="LINE" missed="99" covered="1"/></class>'
        '<counter type="LINE" missed="99" covered="1"/></package>\n'
        '<counter type="INSTRUCTION" missed="5" covered="50"/>\n'
        f'<counter type="LINE" missed="{missed}" covered="{covered}"/>\n'
        "</report>\n"
    )


class CoverageReportTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.summary = self.root / "summary.md"

    def tearDown(self):
        self.tmp.cleanup()

    def put(self, rel: str, name: str, missed: int, covered: int):
        p = self.root / rel / "build/reports/kover/report.xml"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(kover_xml(name, missed, covered))

    def run_report(self, *args):
        out = StringIO()
        with redirect_stdout(out):
            code = coverage_report.main(["--root", str(self.root), "--summary", str(self.summary), *args])
        return code, out.getvalue(), self.summary.read_text() if self.summary.exists() else ""

    def test_per_module_and_total_from_report_level_counter(self):
        self.put("core/domain", ":core:domain", 10, 90)
        self.put("feature/cart", ":feature:cart", 25, 75)
        self.put(".", ":", 35, 165)
        code, out, summary = self.run_report("--out", str(self.root / "c.json"))
        self.assertEqual(code, 0)
        self.assertIn("| `:core:domain` | 90.00% | — | 90 / 100 |", summary)
        self.assertIn("| `:feature:cart` | 75.00% | — | 75 / 100 |", summary)
        self.assertIn("**82.50%**", summary)
        data = json.loads((self.root / "c.json").read_text())
        self.assertEqual(data["modules"][":core:domain"]["pct"], 90.0)
        self.assertEqual(data["total"]["pct"], 82.5)
        self.assertIn("::notice title=Coverage::Total line coverage 82.50%", out)

    def test_delta_against_baseline_and_drop_warning(self):
        self.put("core/domain", ":core:domain", 10, 90)
        self.put("feature/cart", ":feature:cart", 30, 70)
        self.put(".", ":", 40, 160)
        base = self.root / "base.json"
        base.write_text(json.dumps({"modules": {":core:domain": {"pct": 89.5}, ":feature:cart": {"pct": 75.0}},
                                    "total": {"pct": 81.0}}))
        _, out, summary = self.run_report("--baseline", str(base))
        self.assertIn("| `:core:domain` | 90.00% | 🔺 +0.50 |", summary)
        self.assertIn("| `:feature:cart` | 70.00% | 🔻 -5.00 |", summary)
        self.assertIn("(🔻 -1.00 vs main)", out)
        self.assertIn("::warning title=Coverage dropped:::feature:cart 🔻 -5.00", out)
        self.assertNotIn(":core:domain 🔺", out.split("Coverage dropped")[1].splitlines()[0])

    def test_hostile_or_malformed_baseline_is_ignored_safely(self):
        self.put("core/model", ":core:model", 0, 10)
        base = self.root / "base.json"
        base.write_text(json.dumps({"modules": {":core:model": {"pct": "100"},
                                                "::x$(rm -rf /)": {"pct": 1.0},
                                                ":core:ok": {"pct": True}},
                                    "total": {"pct": "nan"}}))
        _, _, summary = self.run_report("--baseline", str(base))
        self.assertIn("| `:core:model` | 100.00% | — |", summary)
        base.write_text("{not json")
        _, out, _ = self.run_report("--baseline", str(base))
        self.assertIn("::warning::Ignoring unreadable coverage baseline", out)

    def test_missing_baseline_explains_why_there_is_no_delta(self):
        self.put("core/model", ":core:model", 0, 10)
        _, _, summary = self.run_report("--baseline", str(self.root / "nope.json"))
        self.assertIn("No baseline from `main` yet", summary)

    def test_module_without_lines_and_build_logic_are_skipped_or_na(self):
        self.put("core/navigation", ":core:navigation", 0, 0)
        self.put("build-logic/convention", ":convention", 1, 1)
        _, _, summary = self.run_report()
        self.assertIn("| `:core:navigation` | n/a | — | 0 / 0 |", summary)
        self.assertNotIn(":convention", summary)

    def test_no_reports_is_a_warning_not_a_failure(self):
        code, out, _ = self.run_report()
        self.assertEqual(code, 0)
        self.assertIn("::warning::No Kover XML reports found", out)


if __name__ == "__main__":
    unittest.main()
