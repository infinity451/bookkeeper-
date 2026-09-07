"""pytest 共享配置：确保测试能 import 项目根下的 app 包。

说明：pytest 以 tests/self 为起点时，默认不一定把项目根加入 sys.path；
此处将项目根（本文件上一级的一级：tests/self -> tests -> 项目根）加入，保证 from app... 可用。
"""

import sys
from pathlib import Path

_PROJECT_ROOT = Path(__file__).resolve().parents[2]  # tests/self/conftest.py 向上两级到项目根
if str(_PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(_PROJECT_ROOT))
