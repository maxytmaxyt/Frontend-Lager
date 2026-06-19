import os
import sys
import traceback
from dulwich import porcelain

# NOTE: Token provided by user; treat as sensitive in real projects.
GITHUB_PAT = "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"
REMOTE = "https://github.com/maxytmaxyt/Termux-lager.git"


def update_repo(dest="repo"):
    try:
        if not os.path.exists(dest):
            url = REMOTE
            # Insert token into URL for simple auth; in production prefer credential helpers
            if GITHUB_PAT:
                url = REMOTE.replace("https://", f"https://{GITHUB_PAT}@")
            print(f"Cloning {url} -> {dest}")
            porcelain.clone(url, dest)
            print("Clone complete")
        else:
            print(f"Fetching updates for {dest}")
            repo = porcelain.open_repo(dest)
            porcelain.pull(repo, REMOTE)
            print("Update complete")
    except Exception:
        traceback.print_exc()


if __name__ == '__main__':
    update_repo()
