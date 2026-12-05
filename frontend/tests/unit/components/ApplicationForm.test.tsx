import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import ApplicationForm from '../../../src/components/ApplicationForm'
import { EMPTY_FORM } from '../../../src/common/applicationFields'
import type { ApplicationFields } from '../../../src/common/types'

// Список направлений приходит с сервера, подменяем его
vi.mock('../../../src/api/api', async (importOriginal) => {
    const original = await importOriginal<typeof import('../../../src/api/api')>()
    return {
        ...original,
        fetchDirections: vi.fn().mockResolvedValue([{ id: 7, name: 'Программно-информационное обеспечение' }]),
    }
})

/* Форма, в которой заполнено всё обязательное */
const FILLED: ApplicationFields = {
    ...EMPTY_FORM,
    title: 'Тема',
    annotation: 'Аннотация',
    thesisText: 'Тезисы',
    groupName: 'ПрИн-467',
    directionId: 7,
    supervisors: [{ fullName: 'Дроботов Алексей Владимирович', workplace: 'ВолгГТУ' }],
}

describe('ApplicationForm', () => {
    it('кнопка отправки неактивна, пока обязательные поля не заполнены', () => {
        render(<ApplicationForm initial={EMPTY_FORM} submitLabel="Отправить" onSend={vi.fn()} />)

        expect(screen.getByRole('button', { name: 'Отправить' })).toBeDisabled()
    })

    it('после заполнения полей отправляет данные', async () => {
        const onSend = vi.fn().mockResolvedValue(undefined)
        render(<ApplicationForm initial={{ ...EMPTY_FORM, directionId: 7 }} submitLabel="Отправить" onSend={onSend} />)

        await userEvent.type(screen.getByLabelText('Название'), '  Тема  ')
        await userEvent.type(screen.getByLabelText('Аннотация'), 'Аннотация')
        await userEvent.type(screen.getByLabelText('Текст тезисов'), 'Тезисы')
        await userEvent.type(screen.getByLabelText('Группа'), 'ПрИн-467')
        await userEvent.type(screen.getByLabelText('ФИО полностью'), 'Иванов Иван')
        await userEvent.type(screen.getByLabelText('Место работы, должность'), 'ВолгГТУ')
        await userEvent.click(screen.getByRole('button', { name: 'Отправить' }))

        expect(onSend).toHaveBeenCalledTimes(1)
        expect(onSend.mock.calls[0][0]).toMatchObject({
            title: 'Тема',
            groupName: 'ПрИн-467',
            directionId: 7,
            supervisors: [{ fullName: 'Иванов Иван', workplace: 'ВолгГТУ' }],
            coAuthor: null,
        })
    })

    it('в режиме редактирования поля заполнены, направление и email соавтора менять нельзя', () => {
        const initial = { ...FILLED, coAuthor: { email: 'co@example.com', groupName: 'ПрИн-468', fundingType: 'BUDGET' as const } }
        render(<ApplicationForm initial={initial} isEdit submitLabel="Сохранить" onSend={vi.fn()} />)

        expect(screen.getByLabelText('Название')).toHaveValue('Тема')
        expect(screen.getByLabelText('Группа соавтора')).toHaveValue('ПрИн-468')
        expect(screen.getByRole('combobox', { name: 'Направление' })).toHaveAttribute('aria-disabled', 'true')
        expect(screen.getByLabelText(/Email соавтора/)).toBeDisabled()
        expect(screen.queryByRole('button', { name: 'Убрать соавтора' })).not.toBeInTheDocument()
        expect(screen.getByRole('button', { name: 'Сохранить' })).toBeEnabled()
    })

    it('некорректный email соавтора показывает подсказку и блокирует отправку', () => {
        const initial = { ...FILLED, coAuthor: { email: 'abc', groupName: 'ПрИн-468', fundingType: 'BUDGET' as const } }
        render(<ApplicationForm initial={initial} submitLabel="Отправить" onSend={vi.fn()} />)

        expect(screen.getByText('Введите email в формате name@example.com')).toBeInTheDocument()
        expect(screen.getByRole('button', { name: 'Отправить' })).toBeDisabled()
    })
})
