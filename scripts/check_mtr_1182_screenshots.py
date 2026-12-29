from pathlib import Path
import sys

from check_mtr_3_screenshots import check


if __name__ == '__main__':
    check(Path(sys.argv[1]))
