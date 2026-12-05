import type { Application } from './types'
import { STATUS_LABELS } from './statuses'

export type SortField = 'title' | 'status' | 'createdAt' | 'editCount'
export type SortDirection = 'asc' | 'desc'

/* Значение заявки, по которому сортируем (null - нэ сортируем) */
function sortValue(a: Application, field: SortField): string | number | null {
    if (field === 'status') {
        return STATUS_LABELS[a.status]
    }
    if (field === 'createdAt') {
        return Date.parse(a.createdAt)
    }
    return a[field]
}

/* Сравнение двух заявок по полю */
export function compareBy(field: SortField, direction: SortDirection) {
    return (a: Application, b: Application) => {
        const x = sortValue(a, field)
        const y = sortValue(b, field)
        if (x === null && y === null) { return 0 }
        if (x === null) { return 1 }
        if (y === null) { return -1 }
        const result = typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y))
        return direction === 'asc' ? result : -result
    }
}
