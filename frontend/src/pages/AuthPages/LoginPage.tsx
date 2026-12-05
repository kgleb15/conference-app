import { useState } from 'react'
import { Button, TextField } from '@mui/material'
import { ApiError } from '../../api/api.ts'
import { useAuth } from '../../context/AuthContext.tsx'
import { emailError } from '../../common/validation.ts'
import '../../styles/App.css'
import '../../styles/Form.css'
import './AuthPage.css'

export default function LoginPage() {
    const { signIn } = useAuth()

    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [error, setError] = useState<string | null>(null)

    const emailMsg = emailError(email)

    async function send() {
        setError(null)
        try {
            await signIn(email, password)
        } catch (e) {
            setError(e instanceof ApiError && e.status === 401 ? 'Неверный email или пароль' : 'Не удалось войти')
        }
    }

    return (
        <div className="page auth-page">
            <h1>Вход</h1>
            <div className="form auth-card">
                <TextField label="Email" size="small" value={email}
                    onChange={(e) => setEmail(e.target.value)} error={emailMsg !== null} helperText={emailMsg}/>
                <TextField label="Пароль" type="password" size="small" value={password}
                    onChange={(e) => setPassword(e.target.value)} />
                <Button className="form_button" variant="contained" disabled={email.trim() === '' || emailMsg !== null || password === ''}
                    onClick={send}>Войти</Button>
                {error && <p className="error">{error}</p>}
            </div>
        </div>
    )
}
