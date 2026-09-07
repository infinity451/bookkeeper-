"""项目启动入口。

用法：python run.py
作用：在 localhost:8000 启动 Web 服务（uvicorn 指向 app.main:app）。
"""

import uvicorn

if __name__ == "__main__":
    # 本地开发启动；reload 便于开发期热加载（正式运行可去掉）。
    uvicorn.run("app.main:app", host="127.0.0.1", port=8000, reload=True)
