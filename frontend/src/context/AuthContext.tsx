import { createContext, useContext, useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { login, setUnauthorizedHandler } from '../api/api'
import { clearSession, getPerson, saveSession } from '../api/auth'
import type { Person } from '../common/types'

type AuthValue = {
    person: Person | null // кто вошёл или null
    signIn: (email: string, password: string) => Promise<Person>
    signOut: () => void
}

const AuthContext = createContext<AuthValue | null>(null)

/* Хранит того, кто вошёл, и отдаёт его всем компонентам */
export function AuthProvider({ children }: { children: ReactNode }) {
    const [person, setPerson] = useState<Person | null>(getPerson())

    async function signIn(email: string, password: string): Promise<Person> {
        const res = await login(email.trim(), password)
        saveSession(res.token, res.person)
        setPerson(res.person)
        return res.person
    }

    function signOut() {
        clearSession()
        setPerson(null)
    }

    // Если сервер ответил 401 на запрос с токеном - выходим из учетки
    useEffect(() => {
        setUnauthorizedHandler(() => {
            clearSession()
            setPerson(null)
        })
        return () => setUnauthorizedHandler(null)
    }, [])

    return <AuthContext.Provider value={{ person, signIn, signOut }}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthValue {
    const value = useContext(AuthContext)
    if (value === null) {
        throw new Error('useAuth нужно вызывать внутри AuthProvider')
    }
    return value
}
