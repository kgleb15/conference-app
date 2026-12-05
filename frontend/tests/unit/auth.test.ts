import { beforeEach, describe, expect, it } from 'vitest'
import { clearSession, getPerson, getToken, homePath, saveSession } from '../../src/api/auth.ts'
import type { Person } from '../../src/common/types.ts'

const PERSON: Person = {
    id: 'p1',
    fullName: 'Иванов Иван Иванович',
    email: 'ivan@example.com',
    phone: '89001234567',
    role: 'PARTICIPANT',
    directionId: null,
}

describe('сессия в session storage', () => {
    beforeEach(() => {
        sessionStorage.clear()
    })

    it('без входа токена и человека нет', () => {
        expect(getToken()).toBe('')
        expect(getPerson()).toBeNull()
    })

    it('запоминаем токен и человека', () => {
        saveSession('token-123', PERSON)

        expect(getToken()).toBe('token-123')
        expect(getPerson()).toEqual(PERSON)
    })

    it('пароль в хранилище не попадает', () => {
        saveSession('token-123', PERSON)

        const stored = JSON.stringify({ ...sessionStorage })
        expect(stored).not.toContain('password')
        expect(sessionStorage.length).toBe(2)
    })

    it('удаление', () => {
        saveSession('token-123', PERSON)

        clearSession()

        expect(getToken()).toBe('')
        expect(getPerson()).toBeNull()
        expect(sessionStorage.length).toBe(0)
    })
})

describe('homePath', () => {
    it('у каждой роли своя стартовая страница', () => {
        expect(homePath('PARTICIPANT')).toBe('/my')
        expect(homePath('ORGANIZER')).toBe('/moderation')
        expect(homePath('EXPERT')).toBe('/review')
    })
})
