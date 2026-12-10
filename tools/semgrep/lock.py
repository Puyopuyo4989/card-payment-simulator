#!/usr/bin/env python3
"""Semgrep と pip の版とハッシュを決めて、requirements の2つのファイルを作りなおす（ADR 0018・ADR 0008）。

使い方（リポジトリのルートで。ネットにつながっていること）:
    python3 -I tools/semgrep/lock.py --before 2026-12-03 --pip 26.3 --semgrep 1.188.0

- --before：この日（UTC の 0 時）より前に公開された版だけを使う。今日から7日以上前の日にする（ADR 0008）。
- 一時的な venv に pip を入れ、pip の --uploaded-prior-to で Semgrep と間接の部品の版を決める。
- 決まった版ごとに PyPI からすべての配布ファイルの sha256 を取り、requirements.txt に書く
  （ほかの CPU や Python の版のファイルも含めておくため、どの環境でも --require-hashes で入る）。
- 公開日が --before 以後の部品があれば、何も書かずに止まる。
"""
import argparse
import datetime
import json
import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent


def pypi_release(name: str, version: str) -> dict:
    with urllib.request.urlopen(f"https://pypi.org/pypi/{name}/{version}/json", timeout=30) as r:
        return json.load(r)


def pinned_line(name: str, version: str, cutoff: str) -> tuple:
    """「name==version --hash=...」の行と、いちばん新しい配布ファイルの公開日を返す。"""
    files = pypi_release(name, version)["urls"]
    if not files:
        sys.exit(f"{name}=={version} の配布ファイルが PyPI にない")
    newest = max(f["upload_time_iso_8601"] for f in files)
    if newest[:10] >= cutoff:
        sys.exit(f"{name}=={version} に {cutoff} 以後に公開されたファイルがある（{newest}）。--before を見直す")
    hashes = sorted({f["digests"]["sha256"] for f in files})
    lines = [f"{name}=={version}"] + [f"    --hash=sha256:{h}" for h in hashes]
    return " \\\n".join(lines), newest


def write(path: Path, header: list, entries: list) -> None:
    text = "\n".join(f"# {h}" for h in header) + "\n" + "\n".join(entries) + "\n"
    path.write_text(text)
    print(f"{path.relative_to(HERE.parent.parent)}: {len(entries)} 件")


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("--before", required=True, help="YYYY-MM-DD。この日より前に公開された版だけを使う")
    p.add_argument("--pip", required=True, help="pip の版（--uploaded-prior-to がある版。26.3 で確かめた）")
    p.add_argument("--semgrep", required=True, help="Semgrep の版")
    args = p.parse_args()
    cutoff = datetime.date.fromisoformat(args.before).isoformat()

    header = [
        "このファイルは tools/semgrep/lock.py で作る。手で書きかえない（ADR 0018）。",
        f"作りなおし方：python3 -I tools/semgrep/lock.py --before {cutoff} --pip {args.pip} --semgrep {args.semgrep}",
        f"{cutoff} より前に公開された版だけを使う（ADR 0008 の7日の決まり）。",
    ]

    pip_line, pip_date = pinned_line("pip", args.pip, cutoff)
    write(HERE / "requirements-pip.txt", header, [pip_line])

    with tempfile.TemporaryDirectory() as tmp:
        venv = Path(tmp) / "venv"
        subprocess.run([sys.executable, "-m", "venv", str(venv)], check=True)
        py = str(venv / "bin" / "python")
        subprocess.run(
            [py, "-m", "pip", "install", "--quiet", "--require-hashes", "-r", str(HERE / "requirements-pip.txt")],
            check=True,
        )
        report = Path(tmp) / "report.json"
        subprocess.run(
            [
                py, "-m", "pip", "install", "--quiet", "--dry-run", "--ignore-installed",
                "--only-binary=:all:",
                f"--uploaded-prior-to={cutoff}T00:00:00Z",
                "--report", str(report),
                f"semgrep=={args.semgrep}",
            ],
            check=True,
        )
        installs = json.loads(report.read_text())["install"]

    entries, newest = [], ("", "")
    for item in sorted(installs, key=lambda i: i["metadata"]["name"].lower()):
        name, version = item["metadata"]["name"], item["metadata"]["version"]
        line, date = pinned_line(name, version, cutoff)
        entries.append(line)
        if date > newest[1]:
            newest = (f"{name}=={version}", date)
    write(HERE / "requirements.txt", header, entries)
    print(f"いちばん新しい部品：{newest[0]}（{newest[1]}）。pip {args.pip}（{pip_date}）")


if __name__ == "__main__":
    main()
