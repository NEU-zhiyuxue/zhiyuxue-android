package com.zhiyuxue.app.ui.util

import com.zhiyuxue.app.data.remote.TreeDocDto

/**
 * Depth-first tree order matching website `treeOrder` in util.js:
 * group by parentId (null/0 = root), preserve API sibling order, then walk.
 */
fun orderedDocTree(docs: List<TreeDocDto>): List<Pair<TreeDocDto, Int>> {
    if (docs.isEmpty()) return emptyList()
    val byParent = LinkedHashMap<Long, MutableList<TreeDocDto>>()
    for (d in docs) {
        val key = d.parentId ?: 0L
        byParent.getOrPut(key) { mutableListOf() }.add(d)
    }
    // Keep API order, but stabilize with sortOrder then updatedAt (same as SQL) when present
    for ((_, kids) in byParent) {
        kids.sortWith(
            compareBy<TreeDocDto> { it.sortOrder ?: Int.MAX_VALUE }
                .thenByDescending { it.updatedAt.orEmpty() }
                .thenBy { it.id ?: Long.MAX_VALUE }
        )
    }
    val out = ArrayList<Pair<TreeDocDto, Int>>()
    val seen = LinkedHashSet<Long>()

    fun walk(parentKey: Long, depth: Int) {
        val kids = byParent[parentKey] ?: return
        for (d in kids) {
            val id = d.id
            if (id != null) {
                if (!seen.add(id)) continue
            }
            out += d to depth
            if (id != null) walk(id, depth + 1)
        }
    }

    walk(0L, 0)
    for (d in docs) {
        val id = d.id ?: continue
        if (id !in seen) {
            seen.add(id)
            out += d to 0
        }
    }
    return out
}

fun visibilityLabel(raw: String?): String = when (raw?.lowercase()) {
    "public" -> "公开"
    "private" -> "私密"
    null, "" -> "—"
    else -> raw
}
