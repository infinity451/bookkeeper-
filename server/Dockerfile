# Bookkeeper · 后端最小骨架镜像
#
# 本阶段只承载 GET /health；镜像内不含任何真实 Secret、不含业务逻辑与数据库。
# 构建：docker build -t bookkeeper-backend-skeleton:local .

FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PIP_DISABLE_PIP_VERSION_CHECK=1

WORKDIR /app

# 先装依赖（独立层，利用构建缓存）
COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt

# 复制应用代码
COPY app ./app

# 容器权限最小化：以非 root 用户运行
RUN useradd --uid 10001 --create-home --shell /usr/sbin/nologin appuser
USER appuser

EXPOSE 8000

# Docker 层健康检查：与 GET /health 同一事实来源（镜像内不依赖 curl）
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD ["python", "-c", "import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://127.0.0.1:8000/health', timeout=3).status == 200 else 1)"]

CMD ["python", "-m", "uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
