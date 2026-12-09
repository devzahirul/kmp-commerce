#!/usr/bin/env python3
"""Per-module line coverage for the PR, with the delta against main (issue #42).

Reads every Kover XML report (`<module>/build/reports/kover/report.xml`; the root one is the total
that `koverVerify` gates), and writes:
- a job-summary table: module, line coverage, delta vs. main's last green run, covered/total lines;
- `--out` JSON ({"modules": {path: {"covered", "missed", "pct"}}, "total": {...}}): uploaded as an
  artifact so the next PR has a baseline;
- one `::notice` with the total and its delta (shown on the PR's checks page), or a `::warning`
  when any module dropped by more than --warn-drop points.

It reports and never fails the build: the floors live in Gradle (`koverVerify`, build.gradle.kts),
the single source of truth for pass/fail. A baseline file is treated as untrusted input (it comes
from another run's artifact): only finite numbers in the expected shape are used.

Usage: coverage_report.py [--root DIR] [--out FILE] [--baseline FILE] [--summary FILE] [--warn-drop PTS]
"""
from __future__ import annotations

import argparse
import json
import math
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

REPORT_NAME = re.compile(r"report for (:[\w:.-]*)\s*$")


def line_counter(report: ET.Element) -> tuple[int, int] | None:
    """(missed, covered) from the report-level LINE counter (a direct child of <report>)."""
    for c in report.findall("counter"):
        if c.get("type") == "LINE":
            return int(c.get("missed", "0")), int(c.get("covered", "0"))
    return None


def pct(missed: int, covered: int) -> float | None:
    total = missed + covered
    return round(covered * 100.0 / total, 2) if total else None


def collect(root: Path) -> dict:
    modules: dict[str, dict] = {}
    total = None
    for xml in sorted(root.glob("**/build/reports/kover/report.xml")):
        if "/build-logic/" in f"/{xml.relative_to(root).as_posix()}":
            continue
        try:
            report = ET.parse(xml).getroot()
        except ET.ParseError as e:
            print(f"::warning::Could not parse {xml.relative_to(root)}: {e}")
            continue
        counts = line_counter(report)
        if counts is None:
            continue
        entry = {"missed": counts[0], "covered": counts[1], "pct": pct(*counts)}
        if xml.parent.parent.parent.parent.resolve() == root.resolve():  # <root>/build/reports/kover
            total = entry
            continue
        m = REPORT_NAME.search(report.get("name", ""))
        path = m.group(1) if m else ":" + xml.relative_to(root).parts[0]
        modules[path] = entry
    return {"modules": modules, "total": total}


def load_baseline(path: str | None) -> dict:
    """Strictly validated: anything unexpected is dropped rather than trusted."""
    if not path or not Path(path).is_file():
        return {}
    try:
        raw = json.loads(Path(path).read_text(encoding="utf-8"))
    except (OSError, ValueError) as e:
        print(f"::warning::Ignoring unreadable coverage baseline: {e}")
        return {}

    def num(v):
        return float(v) if isinstance(v, (int, float)) and not isinstance(v, bool) and math.isfinite(v) else None

    out = {}
    mods = raw.get("modules") if isinstance(raw, dict) else None
    if isinstance(mods, dict):
        for k, v in mods.items():
            if isinstance(k, str) and re.fullmatch(r":[\w:.-]+", k) and isinstance(v, dict) and num(v.get("pct")) is not None:
                out[k] = num(v["pct"])
    tot = raw.get("total") if isinstance(raw, dict) else None
    if isinstance(tot, dict) and num(tot.get("pct")) is not None:
        out["__total__"] = num(tot["pct"])
    return out


def fmt_delta(now: float | None, before: float | None) -> str:
    if now is None or before is None:
        return "—"
    d = round(now - before, 2)
    if abs(d) < 0.005:
        return "±0.00"
    return f"{'🔺' if d > 0 else '🔻'} {d:+.2f}"


def render(data: dict, base: dict) -> str:
    lines = ["### Coverage (lines)", ""]
    if not base:
        lines += ["_No baseline from `main` yet: deltas appear once a `main` run has uploaded one._", ""]
    lines += ["| Module | Line coverage | Δ vs main | Covered / total |", "|---|---:|---:|---:|"]
    for path, e in sorted(data["modules"].items()):
        p = "n/a" if e["pct"] is None else f"{e['pct']:.2f}%"
        lines.append(f"| `{path}` | {p} | {fmt_delta(e['pct'], base.get(path))} | "
                     f"{e['covered']} / {e['covered'] + e['missed']} |")
    t = data["total"]
    if t:
        lines.append(f"| **Total (gated by `koverVerify`)** | **{t['pct']:.2f}%** | "
                     f"**{fmt_delta(t['pct'], base.get('__total__'))}** | {t['covered']} / {t['covered'] + t['missed']} |")
    return "\n".join(lines) + "\n"


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--out")
    ap.add_argument("--baseline")
    ap.add_argument("--summary", default=os.environ.get("GITHUB_STEP_SUMMARY"))
    ap.add_argument("--warn-drop", type=float, default=1.0)
    args = ap.parse_args(argv)

    data = collect(Path(args.root))
    if not data["modules"] and not data["total"]:
        print("::warning::No Kover XML reports found (expected **/build/reports/kover/report.xml).")
        return 0
    base = load_baseline(args.baseline)

    markdown = render(data, base)
    if args.summary:
        with open(args.summary, "a", encoding="utf-8") as fh:
            fh.write(markdown)
    else:
        print(markdown)
    if args.out:
        Path(args.out).write_text(json.dumps(data, indent=2, sort_keys=True) + "\n", encoding="utf-8")

    t = data["total"]
    if t and t["pct"] is not None:
        print(f"::notice title=Coverage::Total line coverage {t['pct']:.2f}% "
              f"({fmt_delta(t['pct'], base.get('__total__'))} vs main)")
    drops = [f"{p} {fmt_delta(e['pct'], base[p])}" for p, e in sorted(data["modules"].items())
             if e["pct"] is not None and p in base and base[p] - e["pct"] > args.warn_drop]
    if drops:
        print(f"::warning title=Coverage dropped::{'; '.join(drops)} (more than {args.warn_drop} points)")
    # The same table in the log, so numbers are visible without opening the summary.
    print(markdown)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
