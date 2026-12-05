import { expect, test } from '@playwright/test'
import {
    apiLogin, apiRegister, apiSubmit, ORGANIZER_EMAIL, ORGANIZER_PASSWORD, PASSWORD, registerViaUi,
    uniqueEmail, uniqueTag,
} from './helpers.ts'

test.describe('защита страниц', () => {
    test('без входа страницы участника и организатора недоступны', async ({ page }) => {
        for (const path of ['/my', '/submit', '/moderation', '/review', '/add-expert']) {
            await page.goto(path)
            await expect(page, path).toHaveURL(/\/login$/)
        }
    })

    test('участник не попадает на страницы организатора', async ({ page }) => {
        await registerViaUi(page, uniqueEmail('guard'))

        await page.goto('/moderation')

        await expect(page).toHaveURL(/\/my$/)
        await expect(page.getByRole('heading', { name: 'Мои заявки' })).toBeVisible()
    })

    test('вошедший не открывает страницы входа и регистрации', async ({ page }) => {
        await registerViaUi(page, uniqueEmail('guest'))

        await page.goto('/login')

        await expect(page).toHaveURL(/\/my$/)
    })
})

test.describe('защита данных на сервере', () => {
    test('запросы без токена и с испорченным токеном получают 401', async ({ request }) => {
        expect((await request.get('/applications')).status()).toBe(401)
        expect((await request.get('/organizer/applications')).status()).toBe(401)
        expect((await request.get('/applications', { headers: { Authorization: 'Bearer broken.token.value' } })).status()).toBe(401)
    })

    test('неверный пароль при входе даёт 401', async ({ request }) => {
        const response = await request.post('/auth/login', { data: { email: ORGANIZER_EMAIL, password: 'wrong-password' } })

        expect(response.status()).toBe(401)
    })

    test('участник не может пользоваться методами организатора', async ({ request }) => {
        const email = uniqueEmail('api')
        await apiRegister(request, email)
        const authorization = await apiLogin(request, email, PASSWORD)
        const id = await apiSubmit(request, authorization, `${uniqueTag()} api`)

        expect((await request.get('/organizer/applications', { headers: { Authorization: authorization } })).status()).toBe(403)
        expect((await request.patch(`/organizer/applications/${id}/approve`, { headers: { Authorization: authorization } })).status()).toBe(403)
        expect((await request.delete(`/organizer/applications/${id}`, { headers: { Authorization: authorization } })).status()).toBe(403)
        expect((await request.get('/expert/applications', { headers: { Authorization: authorization } })).status()).toBe(403)
    })

    test('чужую заявку нельзя ни прочитать, ни изменить', async ({ request }) => {
        const owner = uniqueEmail('owner')
        const stranger = uniqueEmail('stranger')
        await apiRegister(request, owner)
        await apiRegister(request, stranger)
        const ownerAuth = await apiLogin(request, owner, PASSWORD)
        const strangerAuth = await apiLogin(request, stranger, PASSWORD)
        const id = await apiSubmit(request, ownerAuth, `${uniqueTag()} private`)

        // свою заявку владелец видит
        expect((await request.get(`/applications/${id}`, { headers: { Authorization: ownerAuth } })).status()).toBe(200)
        // для чужого человека
        expect((await request.get(`/applications/${id}`, { headers: { Authorization: strangerAuth } })).status()).toBe(404)
        expect((await request.patch(`/applications/${id}/withdraw`, { headers: { Authorization: strangerAuth } })).status()).toBe(404)
        const list = await request.get('/applications', { headers: { Authorization: strangerAuth } })
        expect(await list.json()).toEqual([])
    })

    test('организатор не удаляет заявку, которая не отозвана', async ({ request }) => {
        const email = uniqueEmail('active')
        await apiRegister(request, email)
        const id = await apiSubmit(request, await apiLogin(request, email, PASSWORD), `${uniqueTag()} active`)
        const organizer = await apiLogin(request, ORGANIZER_EMAIL, ORGANIZER_PASSWORD)

        const response = await request.delete(`/organizer/applications/${id}`, { headers: { Authorization: organizer } })

        expect(response.status()).toBe(409)
    })
})
