"""Fingerprint the installed profile and correlate FML IDs with local evidence."""

import argparse
import hashlib
import json
import re
from pathlib import Path
from zipfile import BadZipFile, ZipFile


FML_ROW = re.compile(r"^\s*\|\s*([A-Z]+)\s*\|\s*([^|]+)\|([^|]+)\|([^|]+)\|", re.M)


def fml_rows(crash_report):
    rows = {}
    for state, mod_id, version, filename in FML_ROW.findall(
            crash_report.read_text(encoding="utf-8", errors="replace")):
        rows.setdefault(filename.strip(), []).append({
            "id": mod_id.strip(), "version": version.strip(), "state": state,
        })
    if not rows:
        raise ValueError(f"No FML mod table in {crash_report}")
    return rows


def fingerprint(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def metadata(path):
    with ZipFile(path) as jar:
        names = set(jar.namelist())
        if "mcmod.info" not in names:
            return []
        info = json.loads(jar.read("mcmod.info").decode("utf-8-sig"))
        if isinstance(info, dict):
            info = info.get("modList", [info])
        return [
            {"id": entry["modid"], "version": entry.get("version")}
            for entry in info if isinstance(entry, dict) and "modid" in entry
        ]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mods", type=Path)
    parser.add_argument("crash_report", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--runtime", type=Path, action="append", default=[])
    args = parser.parse_args()
    observed = fml_rows(args.crash_report)
    jars = []
    paths = sorted((path for path in args.mods.rglob("*")
                    if path.is_file() and path.name.lower().endswith((".jar", ".jar.disabled"))),
                   key=lambda path: path.relative_to(args.mods).as_posix().casefold())
    for path in [*paths, *args.runtime]:
        runtime = path in args.runtime
        filename = path.name.removesuffix(".disabled")
        row = {
            "file": path.name if runtime else path.relative_to(args.mods).as_posix(),
            "bytes": path.stat().st_size,
            "sha256": fingerprint(path),
            "status": "runtime" if runtime else (
                "disabled" if path.name.endswith(".disabled") else "installed"),
            "observed_fml": [] if path.name.endswith(".disabled") else observed.get(filename, []),
        }
        try:
            row["declared_mods"] = metadata(path)
        except (BadZipFile, UnicodeError, ValueError, TypeError) as error:
            row["metadata_error"] = str(error)
        jars.append(row)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps({
        "fml_observation": args.crash_report.name,
        "observation_limit": "FML rows match by filename. They do not attest the current hash or hook behavior.",
        "jars": jars,
    }, indent=2) + "\n", encoding="utf-8")
    print(f"Recorded {len(jars)} JAR fingerprints in {args.output}")


if __name__ == "__main__":
    main()
