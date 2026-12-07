import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { login, setUnauthorizedHandler } from '../../src/api/api.ts'
import type { Person } from '../../src/common/types.ts'
import { AuthProvider } from '../../src/context/AuthProvider.tsx'
import { useAuth } from '../../src/context/useAuth.ts'

vi.mock('../../src/api/api', () => ({
    login: vi.fn(),
    setUnauthorizedHandler: vi.fn(),
}))

const PERSON: Person = {
    id: 'p1',
    fullName: 'Иванов Иван Иванович',
    email: 'ivan@example.com',
    phone: '89001234567',
    role: 'PARTICIPANT',
    directionId: null,
}

/* Показывает того, кто вошёл, и кнопки входа и выхода */
function Probe() {
    const { person, signIn, signOut } = useAuth()
    return (
        <div>
            <span data-testid="name">{person ? person.fullName : 'никого нет'}</span>
            <span data-testid="role">{person ? person.role : '-'}</span>
            <button onClick={() => signIn('  ivan@example.com ', 'password123').catch(() => { })}>Войти</button>
            <button onClick={signOut}>Выйти</button>
        </div>
    )
}

function renderProbe() {
    return render(<AuthProvider><Probe /></AuthProvider>)
}

describe('AuthContext', () => {
    beforeEach(() => {
        sessionStorage.clear()
        vi.clearAllMocks()
    })

    it('без сохранённого входа никто не вошёл', () => {
        renderProbe()

        expect(screen.getByTestId('name')).toHaveTextContent('никого нет')
        expect(screen.getByTestId('role')).toHaveTextContent('-')
    })

    it('подхватывает вход, сохранённый в sessionStorage', () => {
        sessionStorage.setItem('person', JSON.stringify(PERSON))

        renderProbe()

        expect(screen.getByTestId('name')).toHaveTextContent('Иванов Иван Иванович')
        expect(screen.getByTestId('role')).toHaveTextContent('PARTICIPANT')
    })

    it('успешный вход сохраняет токен и человека', async () => {
        vi.mocked(login).mockResolvedValue({ token: 'TOKEN', person: PERSON })
        renderProbe()

        await userEvent.click(screen.getByText('Войти'))

        expect(screen.getByTestId('name')).toHaveTextContent('Иванов Иван Иванович')
        expect(sessionStorage.getItem('token')).toBe('TOKEN')
        expect(JSON.parse(sessionStorage.getItem('person')!)).toEqual(PERSON)
        expect(login).toHaveBeenCalledTimes(1)
    })

    it('email при входе обрезается от пробелов', async () => {
        vi.mocked(login).mockResolvedValue({ token: 'TOKEN', person: PERSON })
        renderProbe()

        await userEvent.click(screen.getByText('Войти'))

        expect(login).toHaveBeenCalledWith('ivan@example.com', 'password123')
    })

    it('неудачный вход ничего не сохраняет', async () => {
        vi.mocked(login).mockRejectedValue(new Error('HTTP 401'))
        renderProbe()

        await userEvent.click(screen.getByText('Войти'))

        expect(screen.getByTestId('name')).toHaveTextContent('никого нет')
        expect(sessionStorage.getItem('token')).toBeNull()
        expect(sessionStorage.getItem('person')).toBeNull()
    })

    it('выход очищает состояние и хранилище', async () => {
        vi.mocked(login).mockResolvedValue({ token: 'TOKEN', person: PERSON })
        renderProbe()
        await userEvent.click(screen.getByText('Войти'))

        await userEvent.click(screen.getByText('Выйти'))

        expect(screen.getByTestId('name')).toHaveTextContent('никого нет')
        expect(sessionStorage.getItem('token')).toBeNull()
        expect(sessionStorage.getItem('person')).toBeNull()
    })

    it('регистрирует обработчик 401 и выходит, когда сервер не принял токен', async () => {
        vi.mocked(login).mockResolvedValue({ token: 'TOKEN', person: PERSON })
        renderProbe()
        await userEvent.click(screen.getByText('Войти'))
        const handler = vi.mocked(setUnauthorizedHandler).mock.calls[0][0]
        expect(handler).toBeTypeOf('function')

        act(() => handler!())

        expect(screen.getByTestId('name')).toHaveTextContent('никого нет')
        expect(sessionStorage.getItem('token')).toBeNull()
    })

    it('useAuth вне AuthProvider выбрасывает ошибку', () => {
        const spy = vi.spyOn(console, 'error').mockImplementation(() => { })
        expect(() => render(<Probe />)).toThrow('useAuth нужно вызывать внутри AuthProvider')
        spy.mockRestore()
    })
})
