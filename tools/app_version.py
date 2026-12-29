"""Resolve one revision per development commit, including its first local build."""
from pathlib import Path
import subprocess
import sys


def revision(root, record=None):
    version = 'app/version.txt'
    base = int((root / version).read_text(encoding='ascii').strip())
    if not (root / '.git').exists():
        return base

    def git(*args):
        return subprocess.check_output(
            ['git', '--no-optional-locks', *args], cwd=root
        ).strip()

    # A new or already updated version file pins all builds of this change.
    if git('status', '--porcelain', '--', version):
        return base
    anchor = git('log', '-1', '--first-parent', '--format=%H', '--', version).decode('ascii')
    if not anchor:
        return base
    committed = int(git('rev-list', '--first-parent', '--count', anchor + '..HEAD'))
    pending = bool(git('status', '--porcelain', '--untracked-files=normal'))
    number = base + committed + int(pending)
    # Keep a source-only checkout reproducible without modifying a clean tree.
    if pending and record == number:
        (root / version).write_text(f'{number}\n', encoding='ascii')
    return number


if __name__ == '__main__':
    root = Path(__file__).resolve().parents[1]
    if len(sys.argv) == 3 and sys.argv[1] == '--record':
        revision(root, int(sys.argv[2]))
    else:
        print(revision(root))
