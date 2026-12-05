import { expect, test } from '@playwright/test'
import { loginViaUi, logoutViaUi, PASSWORD, registerViaUi, uniqueEmail } from './helpers.ts'

test.describe('регистрация, вход и выход', () => {
    test('участник регистрируется, выходит и снова входит', async ({ page }) => {
        const email = uniqueEmail('reg')

        await registerViaUi(page, email)
        await expect(page.getByText('Тестов Тест Тестович (участник)')).toBeVisible()
        await expect(page.getByRole('heading', { name: 'Мои заявки' })).toBeVisible()

        await logoutViaUi(page)
        await expect(page.getByRole('link', { name: 'Вход' })).toBeVisible()

        await loginViaUi(page, email, PASSWORD)
        await expect(page).toHaveURL(/\/my$/)
        await expect(page.getByText('Тестов Тест Тестович (участник)')).toBeVisible()
    })

    test('вход сохраняется после обновления страницы', async ({ page }) => {
        await registerViaUi(page, uniqueEmail('reload'))

        await page.reload()

        await expect(page).toHaveURL(/\/my$/)
        await expect(page.getByRole('button', { name: 'Выйти' })).toBeVisible()
    })

    test('неверный пароль', async ({ page }) => {
        const email = uniqueEmail('wrong')
        await registerViaUi(page, email)
        await logoutViaUi(page)

        await loginViaUi(page, email, 'wrong-password')

        await expect(page.getByText('Неверный email или пароль')).toBeVisible()
        await expect(page).toHaveURL(/\/login$/)
    })

    test('форма проверяет email и пароль на клиенте', async ({ page }) => {
        await page.goto('/register')

        await page.getByLabel('Email').fill('not-an-email')
        await page.getByLabel('Телефон').fill('123')
        await page.getByLabel('Пароль').fill('short')

        await expect(page.getByText('Введите email в формате name@example.com')).toBeVisible()
        await expect(page.getByText('Номер в неправильном формате')).toBeVisible()
        await expect(page.getByText('Пароль не короче 8 символов')).toBeVisible()
        await expect(page.getByRole('button', { name: 'Зарегистрироваться' })).toBeDisabled()
    })

    test('повторная регистрация с тем же email', async ({ page }) => {
        const email = uniqueEmail('dup')
        await registerViaUi(page, email)
        await logoutViaUi(page)

        await page.goto('/register')
        await page.getByLabel('ФИО').fill('Другой Человек')
        await page.getByLabel('Email').fill(email)
        await page.getByLabel('Телефон').fill('89001234567')
        await page.getByLabel('Пароль').fill(PASSWORD)
        await page.getByRole('button', { name: 'Зарегистрироваться' }).click()

        await expect(page.getByText('Участник с таким email уже зарегистрирован')).toBeVisible()
    })
})
