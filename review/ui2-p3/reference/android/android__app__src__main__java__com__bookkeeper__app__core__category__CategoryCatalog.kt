package com.bookkeeper.app.core.category

import com.bookkeeper.app.core.model.CategoryNode
import java.util.UUID

/**
 * 两级类目树的内存索引（口径对齐 Web `app/services/category.py` 与 `classify._resolve_path`）。
 *
 * 关键语义：
 * - 交易/用户规则只引用叶子（parentId != null）；
 * - `leafByName` 按“一级名 + 其下二级名”解析（一级名在预置树中唯一）；
 * - `pathOf` 输出“一级·二级”，用于跨端比较（跨端 id 不同，不比 id）。
 */
class CategoryCatalog(private val nodes: List<CategoryNode>) {

    private val byId: Map<String, CategoryNode> = nodes.associateBy { it.id }
    private val topsSorted: List<CategoryNode> = nodes.filter { it.parentId == null }.sortedBy { it.sortOrder }
    private val childrenByParent: Map<String, List<CategoryNode>> =
        nodes.filter { it.parentId != null }.groupBy { it.parentId!! }
            .mapValues { (_, value) -> value.sortedBy { it.sortOrder } }

    val tops: List<CategoryNode> get() = topsSorted
    val allLeaves: List<CategoryNode> get() = nodes.filter { it.parentId != null }

    fun node(id: String): CategoryNode? = byId[id]

    fun topByName(name: String): CategoryNode? = topsSorted.firstOrNull { it.name == name }

    fun leafByName(topName: String, leafName: String): CategoryNode? {
        val top = topByName(topName) ?: return null
        return childrenByParent[top.id]?.firstOrNull { it.name == leafName }
    }

    fun leafByPath(path: String): CategoryNode? {
        val parts = path.split("·")
        if (parts.size != 2) return null
        return leafByName(parts[0], parts[1])
    }

    fun pathOf(categoryId: String?): String? {
        if (categoryId == null) return null
        val node = byId[categoryId] ?: return null
        if (node.parentId == null) return node.name
        val top = byId[node.parentId] ?: return node.name
        return "${top.name}·${node.name}"
    }

    fun leavesOf(topId: String): List<CategoryNode> = childrenByParent[topId] ?: emptyList()

    fun topOf(categoryId: String): CategoryNode? {
        val node = byId[categoryId] ?: return null
        return if (node.parentId == null) node else byId[node.parentId]
    }

    fun isLeaf(categoryId: String): Boolean = byId[categoryId]?.parentId != null

    companion object {
        /** 测试用确定性 id（跨端只比路径，不比 id）。 */
        fun fromSeedDeterministic(): CategoryCatalog = fromSeed(
            idForTop = { top -> "top:${top.name}" },
            idForLeaf = { top, leaf -> "leaf:${top.name}:${leaf.name}" },
        )

        fun fromSeed(
            idForTop: (SeedTop) -> String = { UUID.randomUUID().toString().replace("-", "") },
            idForLeaf: (SeedTop, SeedLeaf) -> String = { _, _ ->
                UUID.randomUUID().toString().replace("-", "")
            },
        ): CategoryCatalog {
            val nodes = mutableListOf<CategoryNode>()
            CategorySeed.TOPS.forEachIndexed { topIndex, top ->
                val topId = idForTop(top)
                nodes.add(
                    CategoryNode(
                        id = topId,
                        name = top.name,
                        parentId = null,
                        sortOrder = topIndex,
                        kind = top.kind,
                        isSystem = top.isSystem,
                    )
                )
                top.leaves.forEachIndexed { leafIndex, leaf ->
                    nodes.add(
                        CategoryNode(
                            id = idForLeaf(top, leaf),
                            name = leaf.name,
                            parentId = topId,
                            sortOrder = leafIndex,
                            kind = top.kind,
                            isSystem = leaf.isSystem,
                        )
                    )
                }
            }
            return CategoryCatalog(nodes)
        }
    }
}
