import { expect, test } from '@playwright/test'
import {
    loginViaUi, logoutViaUi, ORGANIZER_EMAIL, ORGANIZER_PASSWORD, PASSWORD, registerViaUi, rowOf,
    submitViaUi, uniqueEmail, uniqueTag,
} from './helpers.ts'

test.describe('заявки участника', () => {
    test('участник подаёт, редактирует и отзывает заявку', async ({ page }) => {
        const tag = uniqueTag()
        await registerViaUi(page, uniqueEmail('owner'))

        // подача
        await submitViaUi(page, `${tag} исходное название`)
        await expect(rowOf(page, tag)).toContainText('Подана')

        // редактирование
        await rowOf(page, tag).getByRole('button', { name: 'Изменить' }).click()
        const edit = page.getByRole('dialog', { name: 'Редактирование заявки' })
        await edit.getByLabel('Название').fill(`${tag} новое название`)
        await edit.getByRole('button', { name: 'Сохранить' }).click()
        await expect(edit).toBeHidden()
        await expect(rowOf(page, `${tag} новое название`)).toBeVisible()
        await expect(rowOf(page, tag).getByRole('cell').nth(5)).toHaveText('1')

        // отзыв с подтверждением
        await rowOf(page, tag).getByRole('button', { name: 'Отозвать' }).click()
        const confirm = page.getByRole('dialog', { name: 'Отзыв заявки' })
        await confirm.getByRole('button', { name: 'Отозвать' }).click()
        await expect(rowOf(page, tag)).toContainText('Отозвана')
        await expect(rowOf(page, tag).getByRole('button', { name: 'Изменить' })).toHaveCount(0)
    })

    test('у нового участника нет заявок', async ({ page }) => {
        await registerViaUi(page, uniqueEmail('empty'))

        await expect(page.getByText('У вас пока нет заявок')).toBeVisible()
    })

    test('участник не видит заявки другого участника', async ({ page }) => {
        const tag = uniqueTag()
        await registerViaUi(page, uniqueEmail('first'))
        await submitViaUi(page, `${tag} чужая`)
        await logoutViaUi(page)

        await registerViaUi(page, uniqueEmail('second'))

        await expect(page.getByText('У вас пока нет заявок')).toBeVisible()
        await expect(rowOf(page, tag)).toHaveCount(0)
    })
})

test.describe('работа организатора', () => {
    test('организатор ищет и сортирует заявки', async ({ page }) => {
        const tag = uniqueTag()
        await registerViaUi(page, uniqueEmail('sorter'))
        await submitViaUi(page, `${tag} Бета`)
        await submitViaUi(page, `${tag} Альфа`)
        await logoutViaUi(page)

        await loginViaUi(page, ORGANIZER_EMAIL, ORGANIZER_PASSWORD)
        await expect(page).toHaveURL(/\/moderation$/)

        // поиск
        const search = page.getByLabel('Поиск по названию или автору')
        await search.fill(tag.toLowerCase())
        const rows = page.getByRole('row').filter({ hasText: tag })
        await expect(rows).toHaveCount(2)

        // сортировка по названию
        await page.getByRole('button', { name: 'Заявка' }).click()
        await expect(rows.first()).toContainText('Альфа')
        await page.getByRole('button', { name: 'Заявка' }).click()
        await expect(rows.first()).toContainText('Бета')

        // ничего не найдено
        await search.fill(`${tag}-такого-нет`)
        await expect(page.getByText('Ничего не найдено')).toBeVisible()
    })

    test('организатор утверждает заявку', async ({ page }) => {
        const tag = uniqueTag()
        await registerViaUi(page, uniqueEmail('approved'))
        await submitViaUi(page, `${tag} на утверждение`)
        await logoutViaUi(page)

        await loginViaUi(page, ORGANIZER_EMAIL, ORGANIZER_PASSWORD)
        await page.getByLabel('Поиск по названию или автору').fill(tag)
        await rowOf(page, tag).click()
        await page.getByRole('button', { name: 'Утвердить' }).click()

        await expect(rowOf(page, tag)).toContainText('Утверждена')
    })

    test('организатор удаляет только отозванную заявку', async ({ page }) => {
        const tag = uniqueTag()
        const title = `${tag} удаляемая`
        const email = uniqueEmail('deleted')
        await registerViaUi(page, email)
        await submitViaUi(page, title)
        await logoutViaUi(page)

        // пока заявка не отозвана, кнопки удаления нэту
        await loginViaUi(page, ORGANIZER_EMAIL, ORGANIZER_PASSWORD)
        await page.getByLabel('Поиск по названию или автору').fill(tag)
        await rowOf(page, tag).click()
        const details = page.getByRole('dialog', { name: title })
        await expect(details.getByRole('button', { name: 'Удалить' })).toHaveCount(0)
        await details.getByRole('button', { name: 'Закрыть' }).click()
        await logoutViaUi(page)

        // участник отзывает заявку
        await loginViaUi(page, email, PASSWORD)
        await rowOf(page, title).getByRole('button', { name: 'Отозвать' }).click()
        await page.getByRole('dialog', { name: 'Отзыв заявки' }).getByRole('button', { name: 'Отозвать' }).click()
        await expect(rowOf(page, title)).toContainText('Отозвана')
        await logoutViaUi(page)

        await loginViaUi(page, ORGANIZER_EMAIL, ORGANIZER_PASSWORD)
        await page.getByLabel('Поиск по названию или автору').fill(tag)
        await rowOf(page, title).click()
        await page.getByRole('dialog', { name: title }).getByRole('button', { name: 'Удалить' }).click()
        await page.getByRole('dialog', { name: 'Удалить заявку?' }).getByRole('button', { name: 'Удалить' }).click()
        await expect(rowOf(page, title)).toHaveCount(0)
    })
})
