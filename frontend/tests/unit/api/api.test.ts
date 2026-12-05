import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteApplication, submitApplication } from '../../../src/api/api'
import { saveSession } from '../../../src/api/auth'
import { EMPTY_FORM } from '../../../src/common/applicationFields'
import { PERSON } from '../factories'

describe('REST-запросы по заявкам', () => {
    beforeEach(() => {
        sessionStorage.clear()
    })

    afterEach(() => {
        vi.unstubAllGlobals()
    })

    it('подача заявки: POST /applications с токеном и телом в JSON', async () => {
        const fetchMock = vi.fn().mockResolvedValue({ ok: true, status: 201, json: async () => ({ id: '1' }) })
        vi.stubGlobal('fetch', fetchMock)
        saveSession('TOKEN', PERSON)

        await submitApplication({ ...EMPTY_FORM, title: 'Тема', directionId: 7 })

        const [url, init] = fetchMock.mock.calls[0]
        expect(url).toBe('/applications')
        expect(init.method).toBe('POST')
        expect(init.headers['Authorization']).toBe('Bearer TOKEN')
        expect(JSON.parse(init.body).title).toBe('Тема')
        expect(JSON.parse(init.body).directionId).toBe(7)
    })

    it('удаление: DELETE без тела', async () => {
        const json = vi.fn()
        const fetchMock = vi.fn().mockResolvedValue({ ok: true, status: 204, json })
        vi.stubGlobal('fetch', fetchMock)
        saveSession('TOKEN', PERSON)

        await expect(deleteApplication('abc')).resolves.toBeUndefined()

        const [url, init] = fetchMock.mock.calls[0]
        expect(url).toBe('/organizer/applications/abc')
        expect(init.method).toBe('DELETE')
        expect(init.body).toBeUndefined()
        expect(json).not.toHaveBeenCalled()
    })

    it('ошибка сервера превращается в ApiError с кодом ответа', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: false, status: 409, json: async () => ({}) }))

        await expect(deleteApplication('abc')).rejects.toMatchObject({ status: 409, message: 'HTTP 409' })
    })
})
