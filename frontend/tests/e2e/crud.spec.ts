import { expect, test } from '@playwright/test'
import {
    apiRegister, fillApplicationForm, loginViaUi, logoutViaUi, ORGANIZER_EMAIL, ORGANIZER_PASSWORD, PASSWORD,
    registerViaUi, rowOf, submitViaUi, uniqueEmail, uniqueTag,
} from './helpers.ts'

test.describe('добавление заявок', () => {
    test('заявка с соавтором видна обоим, но менять её может только автор', async ({ page, request }) => {
        const tag = uniqueTag()
        const coEmail = uniqueEmail('coauthor')
        await apiRegister(request, coEmail, 'Соавторов Соавтор Соавторович')
        await registerViaUi(page, uniqueEmail('main'), 'Главный Автор Авторович')

        await fillApplicationForm(page, `${tag} вдвоём`)
        await page.getByRole('button', { name: 'Добавить соавтора' }).click()
        await page.getByLabel('Email соавтора').fill(coEmail)
        await page.getByLabel('Группа соавтора').fill('ПрИн-468')
        await page.getByRole('button', { name: 'Отправить' }).click()

        await expect(page).toHaveURL(/\/my$/)
        await expect(rowOf(page, tag)).toContainText('Главный Автор Авторович')
        await expect(rowOf(page, tag)).toContainText('Соавторов Соавтор Соавторович')
        await logoutViaUi(page)

        // соавтор видит заявку у себя, но изменить не может
        await loginViaUi(page, coEmail, PASSWORD)
        await expect(rowOf(page, tag)).toBeVisible()
        await expect(rowOf(page, tag).getByRole('button', { name: 'Изменить' })).toHaveCount(0)
        await expect(rowOf(page, tag).getByRole('button', { name: 'Отозвать' })).toBeVisible()
    })

    test('кнопка отправки неактивна, пока форма не заполнена', async ({ page }) => {
        await registerViaUi(page, uniqueEmail('empty-form'))
        await page.goto('/submit')
        const send = page.getByRole('button', { name: 'Отправить' })

        await expect(send).toBeDisabled()
        await page.getByLabel('Название').fill('Только название')
        await expect(send).toBeDisabled()

        await fillApplicationForm(page, 'Все заполнено')
        await expect(send).toBeEnabled()
    })

    test('третья заявка в то же направление отклоняется с сообщением о лимите', async ({ page }) => {
        const tag = uniqueTag()
        await registerViaUi(page, uniqueEmail('limit'))
        await submitViaUi(page, `${tag} первая`)
        await submitViaUi(page, `${tag} вторая`)

        await fillApplicationForm(page, `${tag} третья`)
        await page.getByRole('button', { name: 'Отправить' }).click()

        await expect(page.getByText('Достигнут лимит заявок', { exact: false })).toBeVisible()
        await expect(page).toHaveURL(/\/submit$/)
    })
})

test.describe('редактирование, отзыв и удаление', () => {
    test('окно редактирования заполнено текущими данными, «Закрыть» ничего не сохраняет', async ({ page }) => {
        const tag = uniqueTag()
        const title = `${tag} как было`
        await registerViaUi(page, uniqueEmail('edit-cancel'))
        await submitViaUi(page, title)

        await rowOf(page, tag).getByRole('button', { name: 'Изменить' }).click()
        const edit = page.getByRole('dialog', { name: 'Редактирование заявки' })
        await expect(edit.getByLabel('Название')).toHaveValue(title)
        await expect(edit.getByLabel('Аннотация')).toHaveValue('Аннотация тестовой работы')
        await expect(edit.getByRole('combobox', { name: 'Направление' })).toHaveAttribute('aria-disabled', 'true')

        await edit.getByLabel('Название').fill(`${tag} стало иначе`)
        await edit.getByRole('button', { name: 'Закрыть' }).click()

        await expect(edit).toBeHidden()
        await expect(rowOf(page, 'как было')).toBeVisible()
        await expect(page.getByText('стало иначе')).toHaveCount(0)
        await expect(rowOf(page, tag).getByRole('cell').nth(5)).toHaveText('0') // колонка «Правок»
    })

    test('Отмена в окне отзыва оставляет заявку поданной', async ({ page }) => {
        const tag = uniqueTag()
        await registerViaUi(page, uniqueEmail('withdraw-cancel'))
        await submitViaUi(page, `${tag} остаётся`)

        await rowOf(page, tag).getByRole('button', { name: 'Отозвать' }).click()
        const confirm = page.getByRole('dialog', { name: 'Отзыв заявки' })
        await confirm.getByRole('button', { name: 'Отмена' }).click()

        await expect(confirm).toBeHidden()
        await expect(rowOf(page, tag)).toContainText('Подана')
        await expect(rowOf(page, tag).getByRole('button', { name: 'Изменить' })).toBeVisible()
    })

    test('отмена удаления оставляет заявку, а удалённая не возвращается после обновления страницы', async ({ page }) => {
        const tag = uniqueTag()
        const title = `${tag} на удаление`
        const email = uniqueEmail('delete-reload')
        await registerViaUi(page, email)
        await submitViaUi(page, title)
        await rowOf(page, tag).getByRole('button', { name: 'Отозвать' }).click()
        await page.getByRole('dialog', { name: 'Отзыв заявки' }).getByRole('button', { name: 'Отозвать' }).click()
        await expect(rowOf(page, tag)).toContainText('Отозвана')
        await logoutViaUi(page)

        await loginViaUi(page, ORGANIZER_EMAIL, ORGANIZER_PASSWORD)
        const search = page.getByLabel('Поиск по названию или автору')
        await search.fill(tag)
        await rowOf(page, tag).click()

        // отмена: заявка на месте
        const details = page.getByRole('dialog', { name: title })
        await details.getByRole('button', { name: 'Удалить' }).click()
        await page.getByRole('dialog', { name: 'Удалить заявку?' }).getByRole('button', { name: 'Отмена' }).click()
        await details.getByRole('button', { name: 'Закрыть' }).click()
        await expect(rowOf(page, tag)).toBeVisible()

        // подтверждение: заявка пропадает
        await rowOf(page, tag).click()
        await details.getByRole('button', { name: 'Удалить' }).click()
        await page.getByRole('dialog', { name: 'Удалить заявку?' }).getByRole('button', { name: 'Удалить' }).click()
        await expect(rowOf(page, tag)).toHaveCount(0)

        await page.reload()
        await page.getByLabel('Поиск по названию или автору').fill(tag)
        await expect(page.getByText('Ничего не найдено')).toBeVisible()
        await expect(rowOf(page, tag)).toHaveCount(0)
    })
})
