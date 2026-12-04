import type { Person } from '../common/types'

const TOKEN_KEY = 'token'
const PERSON_KEY = 'person'

/* Запоминает токен и данные вошедшего на время работы вкладки */
export function saveSession(token: string, person: Person): void {
    sessionStorage.setItem(TOKEN_KEY, token)
    sessionStorage.setItem(PERSON_KEY, JSON.stringify(person))
}

/* jwt токен или пустая строка, если не входили */
export function getToken(): string {
    return sessionStorage.getItem(TOKEN_KEY) ?? ''
}

/* Возвращает того, кто вошёл */
export function getPerson(): Person | null {
    const text = sessionStorage.getItem(PERSON_KEY)
    return text ? JSON.parse(text) : null
}

export function clearSession(): void {
    sessionStorage.removeItem(TOKEN_KEY)
    sessionStorage.removeItem(PERSON_KEY)
}

/* Страница, на которую попадает человек после входа */
export function homePath(role: Person['role']): string {
    if (role === 'ORGANIZER') return '/moderation'
    if (role === 'EXPERT') return '/review'
    return '/my'
}
