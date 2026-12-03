#!/usr/bin/env python3
"""Copies the HorizonUI A2UI catalog and its shared fixtures from the web library (the source of truth).

    ../horizon-ui/a2ui/catalog.json     -> ios/Sources/HorizonA2UI/Resources/catalog.json
    ../horizon-ui/a2ui/fixtures/*.json  -> ios/Tests/HorizonA2UITests/Fixtures/

Both renderers read these copies: the Swift package bundles them, the Gradle build of :horizon-a2ui compiles the
catalog into its engine (and its jars) and runs the fixtures in its tests. Fixtures that only the native repo has
(NATIVE_FIXTURES) stay; other fixtures that the web library no longer has are removed.

    python3 tools/sync-a2ui-catalog.py [--web ../horizon-ui] [--check]
"""
import argparse
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
CATALOG = ROOT / "ios/Sources/HorizonA2UI/Resources/catalog.json"
FIXTURES = ROOT / "ios/Tests/HorizonA2UITests/Fixtures"
# Every A2UI Basic Catalog component on one surface (the screenshots the native renderers are compared by).
NATIVE_FIXTURES = {"basic-catalog-all.json"}


def plan(web: pathlib.Path) -> tuple[dict[pathlib.Path, bytes], list[pathlib.Path]]:
    source = web / "a2ui"
    writes = {CATALOG: (source / "catalog.json").read_bytes()}
    names = set()
    for fixture in sorted((source / "fixtures").glob("*.json")):
        writes[FIXTURES / fixture.name] = fixture.read_bytes()
        names.add(fixture.name)
    stale = [f for f in sorted(FIXTURES.glob("*.json")) if f.name not in names | NATIVE_FIXTURES]
    return writes, stale


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--web", type=pathlib.Path, default=ROOT.parent / "horizon-ui",
                        help="the web library checkout")
    parser.add_argument("--check", action="store_true", help="fail if the copies are stale")
    args = parser.parse_args()
    writes, stale = plan(args.web)
    changed = [path for path, data in writes.items() if not path.exists() or path.read_bytes() != data]
    if args.check:
        for path in changed + stale:
            print(f"{path.relative_to(ROOT)} is stale: run python3 tools/sync-a2ui-catalog.py", file=sys.stderr)
        return 1 if changed or stale else 0
    FIXTURES.mkdir(parents=True, exist_ok=True)
    for path in changed:
        path.write_bytes(writes[path])
    for path in stale:
        path.unlink()
    print(f"catalog + {len(writes) - 1} fixtures: {len(changed)} updated, {len(stale)} removed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
