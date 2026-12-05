import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteApplication } from '../../../src/api/api'
import ApplicationDialog from '../../../src/components/ApplicationDialog/ApplicationDialog'
import { makeApplication } from '../factories'

vi.mock('../../../src/api/api', async (importOriginal) => {
    const original = await importOriginal<typeof import('../../../src/api/api')>()
    return {
        ...original,
        fetchDirections: vi.fn().mockResolvedValue([]),
        deleteApplication: vi.fn().mockResolvedValue(undefined),
    }
})

describe('удаление заявки в окне организатора', () => {
    beforeEach(() => {
        vi.mocked(deleteApplication).mockClear()
    })

    it('кнопка «Удалить» есть только у отозванной заявки', async () => {
        const props = { onClose: vi.fn(), onChanged: vi.fn() }
        const { rerender } = render(<ApplicationDialog application={makeApplication({ status: 'SUBMITTED' })} {...props} />)

        expect(await screen.findByText('Статус:', { exact: false })).toBeInTheDocument()
        expect(screen.queryByRole('button', { name: 'Удалить' })).not.toBeInTheDocument()

        rerender(<ApplicationDialog application={makeApplication({ status: 'WITHDRAWN' })} {...props} />)

        expect(await screen.findByRole('button', { name: 'Удалить' })).toBeInTheDocument()
    })

    it('Отмена закрывает окно подтверждения и ничего не удаляет', async () => {
        const onChanged = vi.fn()
        render(<ApplicationDialog application={makeApplication({ status: 'WITHDRAWN' })} onClose={vi.fn()} onChanged={onChanged} />)

        await userEvent.click(await screen.findByRole('button', { name: 'Удалить' }))
        const confirm = await screen.findByRole('dialog', { name: 'Удалить заявку?' })
        await userEvent.click(within(confirm).getByRole('button', { name: 'Отмена' }))

        await waitFor(() => expect(screen.queryByText('Удалить заявку?')).not.toBeInTheDocument())
        expect(deleteApplication).not.toHaveBeenCalled()
        expect(onChanged).not.toHaveBeenCalled()
    })

    it('подтверждение удаляет заявку, обновляет список и закрывает окно', async () => {
        const onChanged = vi.fn()
        const onClose = vi.fn()
        render(<ApplicationDialog application={makeApplication({ id: 'app-42', status: 'WITHDRAWN' })}
            onClose={onClose} onChanged={onChanged} />)

        await userEvent.click(await screen.findByRole('button', { name: 'Удалить' }))
        const confirm = await screen.findByRole('dialog', { name: 'Удалить заявку?' })
        await userEvent.click(within(confirm).getByRole('button', { name: 'Удалить' }))

        await waitFor(() => expect(onClose).toHaveBeenCalledTimes(1))
        expect(deleteApplication).toHaveBeenCalledWith('app-42')
        expect(onChanged).toHaveBeenCalledTimes(1)
    })
})
