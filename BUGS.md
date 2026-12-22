# Bugs



## B-001 | open | small
What happens: the browser test ran 14 minutes on a "file not found" page and looked like a frozen game.
How to make it happen: let `scripts/package.sh` fail.
Found in build: link 5
Real cause: the asset packer needed a desktop class that isn't in this repo, and the workflow hid its error behind `tail`.
Fix, and commit: own packer `make_epk.py`, the step fails on errors, the test refuses a missing file and ends itself if the page freezes.
Tested again in build:
