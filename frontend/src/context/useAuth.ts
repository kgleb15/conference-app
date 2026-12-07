import { useContext } from 'react'
import { AuthContext } from './AuthContext'
import type { AuthValue } from './AuthContext'

export function useAuth(): AuthValue {
    const value = useContext(AuthContext)
    if (value === null) throw new Error('useAuth нужно вызывать внутри AuthProvider')
    return value
}
