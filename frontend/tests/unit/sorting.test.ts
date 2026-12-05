import { describe, expect, it } from 'vitest'
import { compareBy } from '../../src/common/sorting.ts'
import type { Application } from '../../src/common/types.ts'

/* Заявка с полями по умолчанию */
function app(over: Partial<Application>): Application {
  return {
    id: 'id',
    title: 'Тема',
    annotation: '',
    thesisText: '',
    applicantCategory: 'STUDENT',
    status: 'SUBMITTED',
    createdAt: '2026-12-01T10:00:00Z',
    updatedAt: '2026-12-01T10:00:00Z',
    editCount: 0,
    lastEditedAt: null,
    withdrawnAt: null,
    moderationComment: null,
    decidedAt: null,
    decidedByName: null,
    transferDirectionId: null,
    directionId: 7,
    supervisors: [],
    authors: [],
    ...over,
  }
}

function titles(list: Application[]): string[] {
  return list.map((a) => a.title)
}

describe('compareBy', () => {
  it('сортирует по названию по возрастанию и убыванию', () => {
    const list = [app({ title: 'Б' }), app({ title: 'А' }), app({ title: 'В' })]

    expect(titles([...list].sort(compareBy('title', 'asc')))).toEqual(['А', 'Б', 'В'])
    expect(titles([...list].sort(compareBy('title', 'desc')))).toEqual(['В', 'Б', 'А'])
  })

  it('сортирует по числу правок как по числам', () => {
    const list = [app({ title: 'a', editCount: 10 }), app({ title: 'b', editCount: 2 }), app({ title: 'c', editCount: 0 })]

    const asc = [...list].sort(compareBy('editCount', 'asc'))
    expect(asc.map((a) => a.editCount)).toEqual([0, 2, 10])
    expect(asc).toHaveLength(3)
    expect([...list].sort(compareBy('editCount', 'desc')).map((a) => a.editCount)).toEqual([10, 2, 0])
  })

  it('сортирует по дате подачи хронологически', () => {
    const list = [
      app({ title: 'поздняя', createdAt: '2026-12-03T09:00:00Z' }),
      app({ title: 'ранняя', createdAt: '2026-12-01T09:00:00Z' }),
      app({ title: 'средняя', createdAt: '2026-12-02T09:00:00Z' }),
    ]

    expect(titles([...list].sort(compareBy('createdAt', 'asc')))).toEqual(['ранняя', 'средняя', 'поздняя'])
    expect(titles([...list].sort(compareBy('createdAt', 'desc')))).toEqual(['поздняя', 'средняя', 'ранняя'])
  })

  it('даты с долями секунды и без них сравниваются', () => {
    const list = [
      app({ title: 'с долями', createdAt: '2026-12-04T10:00:00.500Z' }),
      app({ title: 'без долей', createdAt: '2026-12-04T10:00:00Z' }),
    ]

    expect(titles([...list].sort(compareBy('createdAt', 'asc')))).toEqual(['без долей', 'с долями'])
  })

  it('сортирует по статусу по русской подписи', () => {
    const list = [
      app({ title: '1', status: 'SUBMITTED' }), // Подана
      app({ title: '2', status: 'APPROVED' }), // Утверждена
      app({ title: '3', status: 'WITHDRAWN' }), // Отозвана
      app({ title: '4', status: 'REJECTED' }), // Отклонена
    ]

    expect(titles([...list].sort(compareBy('status', 'asc')))).toEqual(['4', '3', '1', '2'])
    expect(titles([...list].sort(compareBy('status', 'desc')))).toEqual(['2', '1', '3', '4'])
  })

  it('равные значения', () => {
    const a = app({ title: 'Одинаковая', editCount: 1 })
    const b = app({ title: 'Одинаковая', editCount: 1 })

    expect(compareBy('title', 'asc')(a, b)).toBe(0)
    expect(Math.abs(compareBy('editCount', 'desc')(a, b))).toBe(0)
  })

  it('знак результата меняется вместе с направлением', () => {
    const small = app({ editCount: 1 })
    const big = app({ editCount: 5 })

    expect(compareBy('editCount', 'asc')(small, big)).toBeLessThan(0)
    expect(compareBy('editCount', 'desc')(small, big)).toBeGreaterThan(0)
  })
})
