package com.bookkeeper.app

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.data.db.DatabaseHealth
import com.bookkeeper.app.data.db.LedgerDatabaseHelper

/**
 * Stage 6.0 骨架入口。
 *
 * 职责：启动 App、打开本地 SQLite 基础库、把启动自检结果显示出来。
 * 不负责：账务业务逻辑（6.1 起在核心层实现）、AI 网关（6.2，且需 Q1 拍板）。
 * 设计意图：用一个可观察的启动自检证明"工程骨架 + 本地数据库基础"真实可用，
 * 而不是只证明 APK 能编译。
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        LedgerDatabaseHelper(applicationContext).use { helper ->
            val health = DatabaseHealth.read(helper)
            findViewById<TextView>(R.id.db_status).text = getString(
                R.string.db_status_format,
                health.schemaVersion,
                if (health.foreignKeysEnabled) "ON" else "OFF",
                health.metaRowCount,
            )
        }
    }
}
