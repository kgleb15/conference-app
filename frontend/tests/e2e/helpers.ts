import { expect } from '@playwright/test'
import type { APIRequestContext, Page } from '@playwright/test'

// Первый организатор создаётся при старте бэкенда
export const ORGANIZER_EMAIL = process.env.E2E_ORGANIZER_EMAIL ?? 'organizer@example.com'
export const ORGANIZER_PASSWORD = process.env.E2E_ORGANIZER_PASSWORD ?? 'organizer123'
export const PASSWORD = 'password123'
export const DIRECTION_ID = 7 // направление первого организатора

export function uniqueEmail(prefix = 'user'): string {
    return `${prefix}-${Date.now()}-${Math.floor(Math.random() * 1_000_000)}@e2e.test`
}

/* Уникальная метка запуска */
export function uniqueTag(): string {
    return `E2E${Date.now()}${Math.floor(Math.random() * 1000)}`
}

/* Регистрирует участника через форму */
export async function registerViaUi(page: Page, email: string, fullName = 'Тестов Тест Тестович') {
    await page.goto('/register')
    await page.getByLabel('ФИО').fill(fullName)
    await page.getByLabel('Email').fill(email)
    await page.getByLabel('Телефон').fill('89001234567')
    await page.getByLabel('Пароль').fill(PASSWORD)
    await page.getByRole('button', { name: 'Зарегистрироваться' }).click()
    await expect(page).toHaveURL(/\/my$/)
}

/* Входит через форму входа */
export async function loginViaUi(page: Page, email: string, password: string) {
    await page.goto('/login')
    await page.getByLabel('Email').fill(email)
    await page.getByLabel('Пароль').fill(password)
    await page.getByRole('button', { name: 'Войти' }).click()
}

/* Выходит */
export async function logoutViaUi(page: Page) {
    await page.getByRole('button', { name: 'Выйти' }).click()
    await expect(page).toHaveURL(/\/login$/)
    await expect(page.getByRole('button', { name: 'Выйти' })).toHaveCount(0)
}

/* Открывает форму подачи и заполняет обязательные поля */
export async function fillApplicationForm(page: Page, title: string) {
    await page.goto('/submit')
    await page.getByLabel('Название').fill(title)
    await page.getByLabel('Аннотация').fill('Аннотация тестовой работы')
    await page.getByLabel('Текст тезисов').fill('Текст тезисов тестовой работы')
    await page.getByRole('combobox', { name: 'Направление' }).click()
    await page.getByRole('option', { name: new RegExp(`^${DIRECTION_ID}\\.`) }).click()
    await page.getByLabel('Группа', { exact: true }).fill('ПрИн-467')
    await page.getByLabel('ФИО полностью').fill('Дроботов Алексей Владимирович')
    await page.getByLabel('Место работы, должность').fill('ВолгГТУ, каф. АПП')
}

/* Подаёт заявку через форму подачи */
export async function submitViaUi(page: Page, title: string) {
    await fillApplicationForm(page, title)
    await page.getByRole('button', { name: 'Отправить' }).click()
    await expect(page).toHaveURL(/\/my$/)
    await expect(rowOf(page, title)).toBeVisible()
}

/* Строка таблицы с заявкой */
export function rowOf(page: Page, title: string) {
    return page.getByRole('row').filter({ hasText: title })
}

/* Вход через API */
export async function apiLogin(request: APIRequestContext, email: string, password: string): Promise<string> {
    const response = await request.post('/auth/login', { data: { email, password } })
    expect(response.status()).toBe(200)
    const body = await response.json()
    return `Bearer ${body.token}`
}

/* Регистрация участника через API */
export async function apiRegister(request: APIRequestContext, email: string, fullName = 'Тестов Тест Тестович') {
    const response = await request.post('/persons', {
        data: { fullName, email, phone: '89001234567', password: PASSWORD },
    })
    expect(response.status()).toBe(201)
}

/* Подача заявки через API */
export async function apiSubmit(request: APIRequestContext, authorization: string, title: string): Promise<string> {
    const response = await request.post('/applications', {
        headers: { Authorization: authorization },
        data: {
            title,
            annotation: 'Аннотация',
            thesisText: 'Текст тезисов',
            groupName: 'ПрИн-467',
            applicantCategory: 'STUDENT',
            fundingType: 'BUDGET',
            directionId: DIRECTION_ID,
            supervisors: [{ fullName: 'Дроботов Алексей Владимирович', workplace: 'ВолгГТУ' }],
            coAuthor: null,
        },
    })
    expect(response.status()).toBe(201)
    return (await response.json()).id
}
