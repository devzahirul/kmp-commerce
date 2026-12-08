#!/usr/bin/env python3
"""Turns Gradle JUnit XML results into a PR-readable report (issue #41).

- Job summary: one row per test task (desktopTest, testAndroidHostTest, iosSimulatorArm64Test, ...)
  with tests / passed / failed / skipped / flaky, then each failure with its message.
- Annotations: `::error` on the failing line of the test source (resolved from the stack trace), and
  `::warning` for flaky tests (passed only on retry; the build still fails by policy).
- `--require-results`: exits 1 when no result files exist. A job that "passes" with zero tests is a
  silent false-green, which this repo has already hit once (detekt on KMP, ADR-0010).

Expects Gradle's `reports.junitXml.mergeReruns = true` (set in build.gradle.kts). Then a retried test
is ONE <testcase>: a pass after retry carries <flakyFailure> children; a test that failed every attempt
carries <failure> plus <rerunFailure>. Standard library only, so it runs on any runner without pip.

Usage: junit_report.py [--require-results] [--root DIR] [--summary FILE]
"""
from __future__ import annotations

import argparse
import os
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path

MAX_ANNOTATIONS = 10  # GitHub shows at most 10 error annotations per step; the summary lists all.
MAX_MESSAGE = 400

# JVM frame:  at io.x.CartTest.adds item(CartTest.kt:42)
#             at io.x.CartTest$caps quantity at stock$1.invokeSuspend(CartTest.kt:42)
# Backticked Kotlin test names may contain spaces, so the frame is captured whole up to "(".
JVM_FRAME = re.compile(r"\bat ([^\s(][^(\n]*)\((\w+\.kt):(\d+)\)")
# Native frame: ... kfun:io.x.CartTest#addsItem(){} + 12 (/Users/runner/work/r/r/feature/x/CartTest.kt:42:9)
NATIVE_FRAME = re.compile(r"kfun:([\w.$]+)#[^(]*\(.*?\(([^()\s]+\.kt):(\d+)(?::\d+)?\)")


@dataclass
class Case:
    task: str
    classname: str
    name: str
    status: str  # passed | failed | skipped | flaky
    message: str = ""
    trace: str = ""


@dataclass
class TaskStats:
    tests: int = 0
    passed: int = 0
    failed: int = 0
    skipped: int = 0
    flaky: int = 0
    cases: list[Case] = field(default_factory=list)


def task_name(xml_path: Path) -> str:
    """build/test-results/<task>/TEST-x.xml -> <module>:<task>, e.g. feature/cart:desktopTest."""
    parts = xml_path.parts
    if "test-results" in parts:
        i = parts.index("test-results")
        module = "/".join(parts[: i - 1]) or "."
        return f"{module}:{parts[i + 1]}"
    return str(xml_path.parent)


def parse_file(xml_path: Path) -> list[Case]:
    task = task_name(xml_path)
    cases = []
    root = ET.parse(xml_path).getroot()
    suites = [root] if root.tag == "testsuite" else root.iter("testsuite")
    for suite in suites:
        for tc in suite.iter("testcase"):
            failure = tc.find("failure")
            if failure is None:
                failure = tc.find("error")
            flaky = tc.findall("flakyFailure") + tc.findall("flakyError")
            if failure is not None:
                status, detail = "failed", failure
            elif tc.find("skipped") is not None:
                status, detail = "skipped", None
            elif flaky:
                status, detail = "flaky", flaky[0]
            else:
                status, detail = "passed", None
            cases.append(Case(
                task=task,
                classname=tc.get("classname", ""),
                name=tc.get("name", ""),
                status=status,
                message=(detail.get("message") or "").strip() if detail is not None else "",
                trace=(detail.text or "") if detail is not None else "",
            ))
    return cases


class SourceIndex:
    """Maps a fully qualified class + file name from a stack frame to a repo-relative source path."""

    def __init__(self, root: Path):
        self.root = root.resolve()
        self.by_name: dict[str, list[str]] = {}
        for p in self.root.rglob("*.kt"):
            rel = p.relative_to(self.root).as_posix()
            if "/build/" in f"/{rel}" or "/src/" not in f"/{rel}":
                continue
            self.by_name.setdefault(p.name, []).append(rel)

    def resolve(self, frame_class: str, file_name: str) -> str | None:
        package = frame_class.rsplit(".", 1)[0] if "." in frame_class else ""
        suffix = (package.replace(".", "/") + "/" + file_name) if package else file_name
        candidates = [c for c in self.by_name.get(file_name, []) if c.endswith(suffix)]
        return sorted(candidates)[0] if candidates else None

    def relativize(self, path: str) -> str | None:
        p = Path(path)
        if p.is_absolute():
            workspace = Path(os.environ.get("GITHUB_WORKSPACE", self.root))
            for base in (self.root, workspace):
                try:
                    return p.relative_to(base).as_posix()
                except ValueError:
                    continue
            return None
        return path


def frame_class(qualified: str) -> str:
    """`io.x.A$lambda$1.invoke` -> `io.x.A`; `io.x.A.method name` -> `io.x.A`."""
    if "$" in qualified:
        return qualified.split("$", 1)[0]
    return qualified.rsplit(".", 1)[0]


def locate(case: Case, index: SourceIndex) -> tuple[str, int] | None:
    """The first stack frame inside this test's class (else any repo frame), as (path, line)."""
    fallback = None
    for m in NATIVE_FRAME.finditer(case.trace):
        rel = index.relativize(m.group(2))
        if rel:
            hit = (rel, int(m.group(3)))
            if m.group(1).split("$", 1)[0] == case.classname:
                return hit
            fallback = fallback or hit
    for m in JVM_FRAME.finditer(case.trace):
        cls = frame_class(m.group(1))
        path = index.resolve(cls, m.group(2))
        if path:
            hit = (path, int(m.group(3)))
            if cls == case.classname:
                return hit
            fallback = fallback or hit
    return fallback


def escape_data(s: str) -> str:
    return s.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def escape_prop(s: str) -> str:
    return escape_data(s).replace(":", "%3A").replace(",", "%2C")


def short(msg: str) -> str:
    msg = " ".join(msg.split())
    return msg if len(msg) <= MAX_MESSAGE else msg[: MAX_MESSAGE - 1] + "…"


def collect(root: Path) -> dict[str, TaskStats]:
    stats: dict[str, TaskStats] = {}
    for xml_path in sorted(root.glob("**/build/test-results/**/*.xml")):
        for case in parse_file_rel(root, xml_path.relative_to(root)):
            s = stats.setdefault(case.task, TaskStats())
            s.tests += 1
            setattr(s, case.status, getattr(s, case.status) + 1)
            s.cases.append(case)
    return stats


def parse_file_rel(root: Path, rel: Path) -> list[Case]:
    try:
        cases = parse_file(root / rel)
    except ET.ParseError as e:
        # A truncated file (e.g. a killed test JVM) must not hide every other result.
        print(f"::warning::Could not parse {rel}: {e}")
        return []
    task = task_name(rel)
    for c in cases:
        c.task = task
    return cases


def render(stats: dict[str, TaskStats], index: SourceIndex) -> tuple[str, list[str]]:
    lines = ["### Test results", "", "| Task | Tests | ✅ Passed | ❌ Failed | ⏭️ Skipped | ⚠️ Flaky |",
             "|---|---:|---:|---:|---:|---:|"]
    total = TaskStats()
    for task, s in sorted(stats.items()):
        lines.append(f"| `{task}` | {s.tests} | {s.passed} | {s.failed} | {s.skipped} | {s.flaky} |")
        for f in ("tests", "passed", "failed", "skipped", "flaky"):
            setattr(total, f, getattr(total, f) + getattr(s, f))
    lines.append(f"| **Total** | **{total.tests}** | **{total.passed}** | **{total.failed}** | "
                 f"**{total.skipped}** | **{total.flaky}** |")

    commands: list[str] = []
    seen: set[tuple] = set()
    problems = [c for s in stats.values() for c in s.cases if c.status in ("failed", "flaky")]
    if problems:
        lines += ["", "#### Failures and flaky tests", ""]
    for c in sorted(problems, key=lambda c: (c.status, c.classname, c.name, c.task)):
        where = locate(c, index)
        label = "FLAKY (passed on retry; fails the build by policy)" if c.status == "flaky" else "FAILED"
        loc = f" — `{where[0]}:{where[1]}`" if where else ""
        lines.append(f"- **{label}** `{c.classname}` › {c.name} in `{c.task}`{loc}  ")
        lines.append(f"  {short(c.message) or '(no message)'}")
        # The same commonTest failure appears once per platform task; annotate it once.
        key = (c.status, c.classname, c.name, where)
        if key in seen or len(commands) >= MAX_ANNOTATIONS:
            continue
        seen.add(key)
        level = "warning" if c.status == "flaky" else "error"
        props = [f"title={escape_prop(('Flaky: ' if c.status == 'flaky' else 'Failed: ') + c.name)}"]
        if where:
            props = [f"file={escape_prop(where[0])}", f"line={where[1]}"] + props
        commands.append(f"::{level} {','.join(props)}::{escape_data(short(c.message) or c.classname)}")
    return "\n".join(lines) + "\n", commands


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--summary", default=os.environ.get("GITHUB_STEP_SUMMARY"))
    ap.add_argument("--require-results", action="store_true")
    args = ap.parse_args(argv)

    root = Path(args.root).resolve()
    stats = collect(root)
    if not stats:
        msg = "No JUnit test results found under **/build/test-results: the tests did not run."
        print(f"::{'error' if args.require_results else 'warning'}::{msg}")
        return 1 if args.require_results else 0

    markdown, commands = render(stats, SourceIndex(root))
    for cmd in commands:
        print(cmd)
    if args.summary:
        with open(args.summary, "a", encoding="utf-8") as fh:
            fh.write(markdown)
    else:
        print(markdown)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
