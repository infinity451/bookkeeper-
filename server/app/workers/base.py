"""导入 Worker 接口骨架（Phase 5 边界：只定义接口，不实现执行器）。

约束（D3 / 任务书 §10）：
- 不实现真实邮件/文件导入、下载、解析、解密流水线；
- 任何真实执行器都必须在后续版本经 Owner 批准后另行任务书实现。
"""

from __future__ import annotations

from abc import ABC, abstractmethod


class ImportWorker(ABC):
    name: str = "abstract"

    @abstractmethod
    def run_once(self, task_id: str) -> None:
        """执行一次导入任务（骨架阶段不实现）。"""


class EmailImportWorker(ImportWorker):
    name = "email"

    def run_once(self, task_id: str) -> None:
        raise NotImplementedError(
            "真实邮件导入流水线未实现（Backend Foundation v1.2 仅保留接口骨架）"
        )


class FileImportWorker(ImportWorker):
    name = "file"

    def run_once(self, task_id: str) -> None:
        raise NotImplementedError(
            "真实文件导入流水线未实现（Backend Foundation v1.2 仅保留接口骨架）"
        )
