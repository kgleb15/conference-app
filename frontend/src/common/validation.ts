const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const PHONE_PATTERN = /^(?:\+7|8)[\s-]?(?:\(\d{3}\)|\d{3})[\s-]?\d{3}[\s-]?\d{2}[\s-]?\d{2}$/

/* Текст ошибки для email */
export function emailError(email: string): string | null {
    const value = email.trim()
    if (value === '' || EMAIL_PATTERN.test(value)) {
        return null
    }
    return 'Введите email в формате name@example.com'
}

/* Текст ошибки для телефона */
export function phoneError(phone: string): string | null {
    const value = phone.trim()
    if (value === '' || PHONE_PATTERN.test(value)) {
        return null
    }
    return 'Номер в неправильном формате'
}

/* Текст ошибки для пароля */
export function passwordError(password: string): string | null {
    if (password === '' || password.length >= 8) {
        return null
    }
    return 'Пароль не короче 8 символов'
}
