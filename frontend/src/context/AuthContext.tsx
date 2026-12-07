import { createContext } from 'react'
import type { Person } from '../common/types'

export type AuthValue = {
    person: Person | null
    signIn: (email: string, password: string) => Promise<Person>
    signOut: () => void
}
export const AuthContext = createContext<AuthValue | null>(null)
