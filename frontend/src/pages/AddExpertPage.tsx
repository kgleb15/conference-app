import { useState } from 'react'
import { Button, TextField } from '@mui/material'
import { ApiError, registerExpert } from '../api/api'
import { useAuth } from '../context/AuthContext'
import { emailError, passwordError } from '../common/validation'
import '../styles/App.css'
import '../styles/Form.css'

const EMPTY_FORM = { fullName: '', email: '', password: '' }

function errorText(e: unknown): string {
    if (e instanceof ApiError && e.status === 400) {
        return 'Некорректные поля'
    }
    if (e instanceof ApiError && e.status === 409) {
        return 'Пользователь с таким email уже есть'
    }
    if (e instanceof ApiError && e.status === 403) {
        return 'Создавать экспертов может только организатор'
    }
    return 'Не удалось создать эксперта'
}

export default function AddExpertPage() {
    const [form, setForm] = useState(EMPTY_FORM)
    const [error, setError] = useState<string | null>(null)
    const [created, setCreated] = useState<string | null>(null) // email созданного эксперта

    const directionId = useAuth().person?.directionId ?? null // эксперт добавляется в направление организатора

    // Обновляет одно поле формы
    function change(field: string, value: string) {
        setForm({ ...form, [field]: value })
    }

    const emailMsg = emailError(form.email)
    const passwordMsg = passwordError(form.password)

    const canSend = form.fullName.trim() !== '' && form.email.trim() !== ''
        && form.password.length >= 8 && emailMsg === null && directionId !== null

    async function send() {
        setError(null)
        setCreated(null)
        try {
            if (directionId === null) { return }
            await registerExpert({ ...form, directionId })
            setCreated(form.email)
            setForm(EMPTY_FORM)
        } catch (e) {
            setError(errorText(e))
        }
    }

    return (
        <div className="page form-page">
            <h1>Добавление эксперта</h1>
            <div className="form">
                <TextField label="ФИО" size="small" value={form.fullName}
                    onChange={(e) => change('fullName', e.target.value)} />
                <TextField label="Email" size="small" value={form.email}
                    onChange={(e) => change('email', e.target.value)} error={emailMsg !== null} helperText={emailMsg} />
                <TextField label="Пароль" size="small" value={form.password}
                    error={passwordMsg !== null} helperText={passwordMsg ?? 'Не короче 8 символов'}
                    onChange={(e) => change('password', e.target.value)} />
                <p className="hint">Эксперт будет добавлен в ваше направление</p>
                <Button variant="contained" disabled={!canSend} onClick={send}>Создать эксперта</Button>

                {created && <p>Эксперт {created} создан</p>}
                {error && <p className="error">{error}</p>}
            </div>
        </div>
    )
}
