"""Tests for junit_report.py. Run: python3 -m unittest discover -s .github/scripts -p 'test_*.py'"""
import os
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import junit_report  # noqa: E402

PKG = "io/github/devzahirul/commerce/feature/cart"
FQN = "io.github.devzahirul.commerce.feature.cart.CartViewModelTest"


def suite(cases: str, name: str = FQN) -> str:
    return (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        f'<testsuite name="{name}" tests="0" skipped="0" failures="0" errors="0" '
        'timestamp="2026-12-08T00:00:00" hostname="h" time="0.1">\n'
        f"  <properties/>\n  {cases}\n"
        "  <system-out><![CDATA[]]></system-out>\n  <system-err><![CDATA[]]></system-err>\n"
        "</testsuite>\n"
    )


PASS = f'<testcase name="adds item" classname="{FQN}" time="0.01"/>'
SKIP = f'<testcase name="ignored" classname="{FQN}" time="0"><skipped/></testcase>'
FAIL_JVM = f"""<testcase name="caps quantity at stock" classname="{FQN}" time="0.02">
    <failure message="java.lang.AssertionError: Expected &lt;3&gt;, actual &lt;4&gt;." type="java.lang.AssertionError">java.lang.AssertionError: Expected &lt;3&gt;, actual &lt;4&gt;.
\tat kotlin.test.DefaultAsserter.fail(DefaultAsserter.kt:16)
\tat {FQN}$caps quantity at stock$1.invokeSuspend(CartViewModelTest.kt:42)
\tat kotlinx.coroutines.test.TestBuildersKt.runTest(TestBuilders.kt:1)
</failure>
  </testcase>"""
FLAKY = f"""<testcase name="debounces search" classname="{FQN}" time="0.05">
    <flakyFailure message="Timed out" type="java.lang.AssertionError">java.lang.AssertionError: Timed out
\tat {FQN}.debounces search(CartViewModelTest.kt:57)
</flakyFailure>
  </testcase>"""
FAIL_NATIVE = f"""<testcase name="capsQuantity" classname="{FQN}" time="0.0">
    <failure message="AssertionError: Expected 3" type="kotlin.AssertionError">kotlin.AssertionError: Expected 3
    at 0   test.kexe  0x1 kfun:kotlin.Throwable#&lt;init&gt;(kotlin.String?){{}} + 96 (/opt/buildAgent/work/kotlin/Throwable.kt:28:37)
    at 5   test.kexe  0x2 kfun:{FQN}#capsQuantity(){{}} + 300 (ROOT/feature/cart/src/commonTest/kotlin/{PKG}/CartViewModelTest.kt:42:9)
</failure>
  </testcase>"""


class JUnitReportTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        src = self.root / "feature/cart/src/commonTest/kotlin" / PKG
        src.mkdir(parents=True)
        (src / "CartViewModelTest.kt").write_text("// test\n")
        self.summary = self.root / "summary.md"

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, task: str, body: str, module: str = "feature/cart"):
        d = self.root / module / "build/test-results" / task
        d.mkdir(parents=True, exist_ok=True)
        (d / f"TEST-{FQN}.xml").write_text(body.replace("ROOT", str(self.root)))

    def run_report(self, *args):
        from io import StringIO
        from contextlib import redirect_stdout
        out = StringIO()
        with redirect_stdout(out):
            code = junit_report.main(["--root", str(self.root), "--summary", str(self.summary), *args])
        summary = self.summary.read_text() if self.summary.exists() else ""
        return code, out.getvalue(), summary

    def test_counts_per_task(self):
        self.write("desktopTest", suite(PASS + SKIP + FAIL_JVM + FLAKY))
        self.write("testAndroidHostTest", suite(PASS))
        code, out, summary = self.run_report()
        self.assertEqual(code, 0)
        self.assertIn("| `feature/cart:desktopTest` | 4 | 1 | 1 | 1 | 1 |", summary)
        self.assertIn("| `feature/cart:testAndroidHostTest` | 1 | 1 | 0 | 0 | 0 |", summary)
        self.assertIn("| **Total** | **5** | **2** | **1** | **1** | **1** |", summary)

    def test_jvm_failure_annotates_test_source_line(self):
        self.write("desktopTest", suite(FAIL_JVM))
        _, out, _ = self.run_report()
        self.assertIn(f"::error file=feature/cart/src/commonTest/kotlin/{PKG}/CartViewModelTest.kt,line=42,"
                      "title=Failed%3A caps quantity at stock::java.lang.AssertionError", out)

    def test_native_failure_uses_absolute_frame(self):
        self.write("iosSimulatorArm64Test", suite(FAIL_NATIVE))
        _, out, _ = self.run_report()
        self.assertIn(f"file=feature/cart/src/commonTest/kotlin/{PKG}/CartViewModelTest.kt,line=42", out)

    def test_flaky_is_a_warning_and_explained(self):
        self.write("desktopTest", suite(FLAKY))
        _, out, summary = self.run_report()
        self.assertIn("::warning file=", out)
        self.assertIn("line=57", out)
        self.assertIn("FLAKY (passed on retry; fails the build by policy)", summary)

    def test_same_failure_on_two_platforms_annotated_once(self):
        self.write("desktopTest", suite(FAIL_JVM))
        self.write("testAndroidHostTest", suite(FAIL_JVM))
        _, out, summary = self.run_report()
        self.assertEqual(out.count("::error "), 1)
        self.assertEqual(summary.count("**FAILED**"), 2)

    def test_annotation_cap(self):
        many = "".join(FAIL_JVM.replace("caps quantity at stock", f"case {i}") for i in range(15))
        self.write("desktopTest", suite(many))
        _, out, summary = self.run_report()
        self.assertEqual(out.count("::error "), junit_report.MAX_ANNOTATIONS)
        self.assertEqual(summary.count("**FAILED**"), 15)

    def test_unresolvable_frame_still_annotates_without_file(self):
        self.write("desktopTest", suite(FAIL_JVM.replace("CartViewModelTest.kt:42", "Elsewhere.kt:1")))
        _, out, _ = self.run_report()
        self.assertIn("::error title=Failed%3A caps quantity at stock::", out)

    def test_no_results_is_an_error_when_required(self):
        code, out, _ = self.run_report("--require-results")
        self.assertEqual(code, 1)
        self.assertIn("::error::No JUnit test results found", out)

    def test_no_results_is_a_warning_otherwise(self):
        code, out, _ = self.run_report()
        self.assertEqual(code, 0)
        self.assertIn("::warning::", out)

    def test_malformed_file_is_skipped_with_warning(self):
        self.write("desktopTest", suite(PASS))
        self.write("testAndroidHostTest", "<testsuite><testcase")
        code, out, summary = self.run_report("--require-results")
        self.assertEqual(code, 0)
        self.assertIn("::warning::Could not parse", out)
        self.assertIn("| **Total** | **1** |", summary)

    def test_message_newlines_and_percent_escaped(self):
        self.write("desktopTest", suite(FAIL_JVM.replace('message="java.lang.AssertionError: Expected',
                                                         'message="100% wrong&#10;second line: Expected')))
        _, out, _ = self.run_report()
        line = next(l for l in out.splitlines() if l.startswith("::error"))
        self.assertIn("100%25 wrong second line", line)


if __name__ == "__main__":
    unittest.main()
