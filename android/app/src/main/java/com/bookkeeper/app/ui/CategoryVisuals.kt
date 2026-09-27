package com.bookkeeper.app.ui

import com.bookkeeper.app.R

/**
 * 列表行「类目色块 + 图标色」映射（**纯视觉**，Penpot 0.1.2 基线的 Home 最近流水 / 流水 Ledger 行）。
 *
 * - 取值来自 0.1.2 设计基线：餐饮 `tileGreen/#1F7A54`（深色侧用主色）、交通出行 `tileBlue/#4A9BE8`、
 *   购物消费 `tileRed/#E0556E`、娱乐休闲 `tilePurple/#A96BE8`、收入 `tileAmber/#F5A623`；
 * - 未覆盖类目回落为中性底（`surface_variant`）+ 主色图标；
 * - 不改动任何业务语义与金额口径（只影响行首图标的底色 / 图标色）。
 */
object CategoryVisuals {

    /** [tileRes] = 圆形色块底色；[iconRes] = 图标着色。 */
    data class RowColors(val tileRes: Int, val iconRes: Int)

    fun forRow(topName: String?, income: Boolean): RowColors = when {
        income -> RowColors(R.color.tile_amber, R.color.row_icon_income)
        topName == "餐饮" -> RowColors(R.color.tile_green, R.color.primary)
        topName == "交通出行" -> RowColors(R.color.tile_blue, R.color.row_icon_transport)
        topName == "购物消费" -> RowColors(R.color.tile_red, R.color.row_icon_shopping)
        topName == "娱乐休闲" -> RowColors(R.color.tile_purple, R.color.row_icon_fun)
        else -> RowColors(R.color.surface_variant, R.color.primary)
    }
}
