// 两级类目树的内存索引（口径对齐 Web `app/services/category.py` 与 Android `CategoryCatalog`）。
//
// 关键语义（不得自行更改）：
// - 交易/用户规则只引用叶子（parentId != nil）；
// - `leafByName` 按"一级名 + 其下二级名"解析（一级名在预置树中唯一）；
// - `pathOf` 输出"一级·二级"，用于跨端比较（跨端 id 不同，不比 id）。
import Foundation

public final class CategoryCatalog {

    public let nodes: [CategoryNode]
    private let byId: [String: CategoryNode]
    private let topsSorted: [CategoryNode]
    private let childrenByParent: [String: [CategoryNode]]

    public init(nodes: [CategoryNode]) {
        self.nodes = nodes
        self.byId = Dictionary(uniqueKeysWithValues: nodes.map { ($0.id, $0) })
        self.topsSorted = nodes.filter { $0.parentId == nil }.sorted { $0.sortOrder < $1.sortOrder }
        var children: [String: [CategoryNode]] = [:]
        for node in nodes {
            guard let parentId = node.parentId else { continue }
            children[parentId, default: []].append(node)
        }
        self.childrenByParent = children.mapValues { $0.sorted { $0.sortOrder < $1.sortOrder } }
    }

    public var tops: [CategoryNode] { topsSorted }

    public var allLeaves: [CategoryNode] { nodes.filter { $0.parentId != nil } }

    public func node(_ id: String) -> CategoryNode? { byId[id] }

    public func topByName(_ name: String) -> CategoryNode? {
        topsSorted.first { $0.name == name }
    }

    public func leafByName(top: String, leaf: String) -> CategoryNode? {
        guard let topNode = topByName(top) else { return nil }
        return childrenByParent[topNode.id]?.first { $0.name == leaf }
    }

    public func leafByPath(_ path: String) -> CategoryNode? {
        let parts = path.split(separator: "·", omittingEmptySubsequences: false).map(String.init)
        guard parts.count == 2 else { return nil }
        return leafByName(top: parts[0], leaf: parts[1])
    }

    public func pathOf(_ id: String?) -> String? {
        guard let id, let node = byId[id] else { return nil }
        guard let parentId = node.parentId else { return node.name }
        guard let top = byId[parentId] else { return node.name }
        return "\(top.name)·\(node.name)"
    }

    public func leavesOf(topId: String) -> [CategoryNode] { childrenByParent[topId] ?? [] }

    public func topOf(_ categoryId: String) -> CategoryNode? {
        guard let node = byId[categoryId] else { return nil }
        guard let parentId = node.parentId else { return node }
        return byId[parentId]
    }

    public func isLeaf(_ categoryId: String) -> Bool { byId[categoryId]?.parentId != nil }

    /// 用预置种子构建目录（测试/自检用确定性 id；生产由 SQLite 生成 id 后调用 `init(nodes:)`）。
    public static func fromSeed(
        idForTop: (CategorySeed.Top) -> String = { "top:\($0.name)" },
        idForLeaf: (CategorySeed.Top, CategorySeed.Leaf) -> String = { top, leaf in "leaf:\(top.name):\(leaf.name)" }
    ) -> CategoryCatalog {
        var nodes: [CategoryNode] = []
        for (topIndex, top) in CategorySeed.tops.enumerated() {
            let topId = idForTop(top)
            nodes.append(
                CategoryNode(
                    id: topId,
                    name: top.name,
                    parentId: nil,
                    sortOrder: topIndex,
                    kind: top.kind,
                    isSystem: top.isSystem
                )
            )
            for (leafIndex, leaf) in top.leaves.enumerated() {
                nodes.append(
                    CategoryNode(
                        id: idForLeaf(top, leaf),
                        name: leaf.name,
                        parentId: topId,
                        sortOrder: leafIndex,
                        kind: top.kind,
                        isSystem: leaf.isSystem
                    )
                )
            }
        }
        return CategoryCatalog(nodes: nodes)
    }
}
