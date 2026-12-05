import { useState } from 'react'
import { Button, TextField } from '@mui/material'
import { ApiError, register } from '../../api/api.ts'
import { useAuth } from '../../context/AuthContext.tsx'
import { emailError, passwordError, phoneError } from '../../common/validation.ts'
import '../../styles/App.css'
import '../../styles/Form.css'
import './AuthPage.css'

function errorText(e: unknown): string {
    if (e instanceof ApiError && e.status === 400) {
        return 'Проверьте поля: нужен корректный email, пароль не короче 8 символов'
    }
    if (e instanceof ApiError && e.status === 409) {
        return 'Участник с таким email уже зарегистрирован'
    }
    return 'Не удалось зарегистрироваться'
}

export default function RegisterPage() {
    const { signIn } = useAuth()

    const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '' })
    const [error, setError] = useState<string | null>(null)

    // Обновляет одно поле формы
    function change(field: string, value: string) {
        setForm({ ...form, [field]: value })
    }

    const emailMsg = emailError(form.email)
    const phoneMsg = phoneError(form.phone)
    const passwordMsg = passwordError(form.password)

    const canSend = form.fullName.trim() !== '' && form.email.trim() !== ''
        && form.phone.trim() !== '' && form.password.length >= 8
        && emailMsg === null && phoneMsg === null

    async function send() {
        setError(null)
        try {
            await register(form)
            await signIn(form.email, form.password) // сразу входим
        } catch (e) {
            setError(errorText(e))
        }
    }

    return (
        <div className="page auth-page">
            <h1>Регистрация участника</h1>
            <div className="form auth-card">
                <TextField label="ФИО" size="small" value={form.fullName}
                    onChange={(e) => change('fullName', e.target.value)} />
                <TextField label="Email" size="small" value={form.email}
                    onChange={(e) => change('email', e.target.value)} error={emailMsg !== null} helperText={emailMsg} />
                <TextField label="Телефон" size="small" value={form.phone}
                    onChange={(e) => change('phone', e.target.value)} error={phoneMsg !== null} helperText={phoneMsg} />
                <TextField label="Пароль" type="password" size="small" value={form.password}
                    error={passwordMsg !== null} helperText={passwordMsg ?? 'Не короче 8 символов'}
                    onChange={(e) => change('password', e.target.value)} />
                <Button className="form_button" variant="contained" disabled={!canSend} onClick={send}>Зарегистрироваться</Button>
                {error && <p className="error">{error}</p>}
            </div>
        </div>
    )
}
