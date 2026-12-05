import { describe, expect, it } from 'vitest'
import { emailError, passwordError, phoneError } from '../../src/common/validation.ts'

describe('emailError', () => {
    it('принимает корректные адреса', () => {
        for (const email of ['a@b.ru', 'ivan.petrov@vstu.ru', 'user+tag@mail.example.com', 'organizer@example.com']) {
            expect(emailError(email), email).toBeNull()
        }
    })

    it('пустое поле и пробелы не считаются ошибкой', () => {
        expect(emailError('')).toBeNull()
        expect(emailError('   ')).toBeNull()
    })

    it('обрезает пробелы по краям', () => {
        expect(emailError('  a@b.ru  ')).toBeNull()
    })

    it('отклоняет некорректные адреса', () => {
        for (const email of ['abc', 'a@b', '@b.ru', 'a@.ru', 'a b@c.ru', 'a@b.', 'a@@b.ru']) {
            expect(emailError(email), email).toBe('Введите email в формате name@example.com')
        }
    })
})

describe('phoneError', () => {
    it('принимает телефоны в разных форматах', () => {
        for (const phone of [
            '89001234567',
            '+79001234567',
            '+7 (900) 123-45-67',
            '8 900 123 45 67',
            '8(900)1234567',
            '+7-900-123-45-67',
            '8 900 123-45-67',
        ]) {
            expect(phoneError(phone), phone).toBeNull()
        }
    })

    it('пустое поле и пробелы не считаются ошибкой', () => {
        expect(phoneError('')).toBeNull()
        expect(phoneError('  ')).toBeNull()
    })

    it('обрезает пробелы по краям', () => {
        expect(phoneError('  +7 (900) 123-45-67  ')).toBeNull()
    })

    it('требует код страны +7 или 8 в начале', () => {
        for (const phone of ['9001234567', '79001234567', '19001234567', '+9001234567']) {
            expect(phoneError(phone), phone).toBe('Номер в неправильном формате')
        }
    })

    it('требует ровно 11 цифр в структуре 1+3+3+2+2', () => {
        for (const phone of [
            '8 900 123 45',
            '8 900 123 45 678',
            '8 90 123 45 67',
            '8 (900 123 45 67',
            '8 900 123 45 6',
        ]) {
            expect(phoneError(phone), phone).toBe('Номер в неправильном формате')
        }
    })

    it('отклоняет буквы и лишние символы', () => {
        for (const phone of ['abcdefghij', '8900123456a', '8900#1234567', '8 900 123 45 6a']) {
            expect(phoneError(phone), phone).toBe('Номер в неправильном формате')
        }
    })
})

describe('passwordError', () => {
    it('принимает пароль от 8 символов', () => {
        expect(passwordError('12345678')).toBeNull()
        expect(passwordError('очень длинный пароль')).toBeNull()
    })

    it('пустое поле не считается ошибкой', () => {
        expect(passwordError('')).toBeNull()
    })

    it('отклоняет короткий пароль', () => {
        expect(passwordError('1234567')).toBe('Пароль не короче 8 символов')
        expect(passwordError('a')).toBe('Пароль не короче 8 символов')
    })

    it('пробелы считаются символами пароля', () => {
        expect(passwordError('       ')).not.toBeNull() // 7
        expect(passwordError('        ')).toBeNull() // 8
    })
})
