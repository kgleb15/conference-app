import { useEffect, useState } from 'react'
import { FormControl, InputLabel, MenuItem, Select, TableSortLabel, TextField } from '@mui/material'
import { ApiError, fetchDirections, fetchIncomingTransfers, fetchOrganizerApplications } from '../../api/api.ts'
import type { EditedFilter, StatusFilter } from '../../api/api.ts'
import type { Application, ApplicationStatus, Direction } from '../../common/types.ts'
import DirectionLabel from '../../components/DirectionLabel/DirectionLabel.tsx'
import ApplicationDialog from '../../components/ApplicationDialog/ApplicationDialog.tsx'
import { formatDate } from '../../common/utils.ts'
import { STATUS_LABELS } from '../../common/statuses.ts'
import '../../styles/App.css'
import './ModerationPage.css'
import '../../styles/Table.css'

function errorText(e: unknown): string {
  if (e instanceof ApiError && e.status === 401) {
    return 'Нужно войти заново'
  }
  if (e instanceof ApiError && e.status === 403) {
    return 'У этого пользователя нет прав организатора'
  }
  return 'Не удалось загрузить заявки'
}

type SortField = 'title' | 'status' | 'createdAt' | 'editCount'
type SortDirection = 'asc' | 'desc'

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
function compareBy(field: SortField, direction: SortDirection) {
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

export default function App() {
  const [status, setStatus] = useState<StatusFilter>('ALL')
  const [edited, setEdited] = useState<EditedFilter>('ALL')
  const [data, setData] = useState<Application[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [selected, setSelected] = useState<Application | null>(null) // открытая заявка
  const [reload, setReload] = useState(0) // увеличиваем, чтобы заново загрузить список
  const [searchText, setSearchText] = useState('') // то, что набрано в поле поиска
  const [search, setSearch] = useState('') // поиск, который применяется
  const [incoming, setIncoming] = useState<Application[]>([]) // заявки, переданные из других направлений
  const [selectedIncoming, setSelectedIncoming] = useState<Application | null>(null)
  const [directions, setDirections] = useState<Direction[]>([])
  const [sort, setSort] = useState<{ field: SortField, direction: SortDirection } | null>(null)

  useEffect(() => {
    fetchDirections().then(setDirections).catch(() => setDirections([]))
  }, [])

  useEffect(() => {
    fetchIncomingTransfers().then(setIncoming).catch(() => setIncoming([]))
  }, [reload])

  // Debounce 500 мс
  useEffect(() => {
    const timer = setTimeout(() => setSearch(searchText), 500)
    return () => clearTimeout(timer)
  }, [searchText])

  const query = search.trim().toLowerCase()
  const filtered = data === null ? null : data.filter((a) =>
    query === '' || a.title.toLowerCase().includes(query)
    || a.authors.some((x) => x.person.fullName.toLowerCase().includes(query)))
  const shown = filtered === null || sort === null
    ? filtered
    : [...filtered].sort(compareBy(sort.field, sort.direction))

  function changeSort(field: SortField) {
    if (sort !== null && sort.field === field) {
      setSort({ field, direction: sort.direction === 'asc' ? 'desc' : 'asc' })
    } else {
      setSort({ field, direction: 'asc' })
    }
  }

  // Заголовок колонки по которой можно сортировать
  function sortHeader(field: SortField, label: string) {
    const active = sort !== null && sort.field === field
    return (
      <th>
        <TableSortLabel active={active} direction={active ? sort.direction : 'asc'}
          onClick={() => changeSort(field)}>
          {label}
        </TableSortLabel>
      </th>
    )
  }

  // При смене фильтров или id запрос выполняется заново
  useEffect(() => {
    fetchOrganizerApplications(status, edited).then((apps) => {
      setData(apps)
      setError(null)
    })
      .catch((e) => {
        setData(null)
        setError(errorText(e))
      })
  }, [status, edited, reload])

  return (
    <div className="page">
      <h1>Заявки на конференцию</h1>
      <DirectionLabel />

      {error && <p className="error">{error}</p>}

      {incoming.length > 0 && (
        <div className="incoming">
          <h2>Входящие заявки из других направлений</h2>
          <table>
            <thead>
              <tr> <th>Заявка</th> <th>Авторы</th> <th>Из направления</th> </tr>
            </thead>
            <tbody>
              {incoming.map((a) => (
                <tr key={a.id} className="row" onClick={() => setSelectedIncoming(a)}>
                  <td>{a.title}</td>
                  <td>{a.authors.map((x) => x.person.fullName).join(', ')}</td>
                  <td>{directions.find((d) => d.id === a.directionId)?.name ?? a.directionId}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="filters">
        <FormControl size="small" className="filter">
          <InputLabel id="status-label">Статус</InputLabel>
          <Select labelId="status-label" label="Статус" value={status}
            onChange={(e) => setStatus(e.target.value as StatusFilter)}>
            <MenuItem value="ALL">Все заявки</MenuItem>
            {(Object.keys(STATUS_LABELS) as ApplicationStatus[]).map((s) => (
              <MenuItem key={s} value={s}>{STATUS_LABELS[s]}</MenuItem>
            ))}
          </Select>
        </FormControl>

        <FormControl size="small" className="filter">
          <InputLabel id="edited-label">Изменения</InputLabel>
          <Select labelId="edited-label" label="Изменения" value={edited}
            onChange={(e) => setEdited(e.target.value as EditedFilter)}>
            <MenuItem value="ALL">Все заявки</MenuItem>
            <MenuItem value="true">Только изменённые</MenuItem>
            <MenuItem value="false">Не менялись</MenuItem>
          </Select>
        </FormControl>

        <TextField size="small" label="Поиск по названию или автору" className="search"
          value={searchText} onChange={(e) => setSearchText(e.target.value)} />
      </div>

      {data === null && error === null && <p>Загрузка...</p>}
      {data && data.length === 0 && <p>Заявок нет</p>}
      {data && data.length > 0 && shown && shown.length === 0 && <p>Ничего не найдено</p>}

      {shown && shown.length > 0 && (
        <table>
          <thead>
            <tr>
              {sortHeader('title', 'Заявка')} <th>Авторы</th> <th>Контакты</th>
              {sortHeader('status', 'Статус')} {sortHeader('createdAt', 'Подана')}
              {sortHeader('editCount', 'Правок')} <th>Отозвана</th> <th>Последнее решение</th>
            </tr>
          </thead>
          <tbody>
            {shown.map((a) => (
              <tr key={a.id} className="row" onClick={() => setSelected(a)}>
                <td>{a.title}</td>
                <td>
                  {a.authors.map((x) => (
                    <div key={x.person.id}>{x.person.fullName}<br />{x.groupName}</div>
                  ))}
                </td>
                <td>
                  {a.authors.map((x) => (
                    <div key={x.person.id}>{x.person.email}<br />{x.person.phone}</div>
                  ))}
                </td>
                <td className={`status status-${a.status}`}>{STATUS_LABELS[a.status]}</td>
                <td>{formatDate(a.createdAt)}</td>
                <td>{a.editCount}</td>
                <td>{formatDate(a.lastEditedAt)}</td>
                <td>{formatDate(a.withdrawnAt)}</td>
                <td>
                  {a.decidedByName ? (<>{a.decidedByName}<br />{formatDate(a.decidedAt)}</>) : '--'}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <ApplicationDialog application={selected} onClose={() => { setSelected(null) }}
        onChanged={() => setReload((r) => r + 1)}
      />

      <ApplicationDialog application={selectedIncoming} incoming onClose={() => setSelectedIncoming(null)}
        onChanged={() => setReload((r) => r + 1)}
      />
    </div>
  )
}
