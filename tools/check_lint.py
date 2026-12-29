"""Require a completed, warning-free Android lint report for each release APK."""
from pathlib import Path
from sys import argv
from xml.etree import ElementTree


def verify(report):
    root = ElementTree.parse(report).getroot()
    if root.tag != "issues" or not root.get("by", "").startswith("lint "):
        raise ValueError("Expected an Android lint XML report")
    findings = [
        issue.get("id", "unknown")
        for issue in root.findall("issue")
        if issue.get("severity") not in {"Information", "Ignore"}
    ]
    if findings:
        raise ValueError(f"{len(findings)} lint findings: {', '.join(sorted(set(findings)))}")


if __name__ == "__main__":
    if not argv[1:]:
        raise SystemExit("Specify at least one release lint XML report")
    for path in map(Path, argv[1:]):
        verify(path)
        print("PASS", path, "no lint errors or warnings")
