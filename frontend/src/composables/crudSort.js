// MeCrud 已完成行移动。沿用原位置的升序排序值，仅在值重复或缺失时向后顺延。
export function buildSortChanges({ previousData, data, rowKey, sortKey, pageNo, pageSize }) {
  let lastSort = Number.NEGATIVE_INFINITY
  return data.flatMap((row, index) => {
    const original = previousData[index][sortKey] ?? (pageNo - 1) * pageSize + index + 1
    const sort = Math.max(original, lastSort + 1)
    lastSort = sort
    return row[sortKey] === sort ? [] : [{ id: row[rowKey], sort }]
  })
}
