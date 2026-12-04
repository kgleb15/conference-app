import type { Application, ApplicationFields, ApplicationStatus, Direction, ExpertApplication, LoginResponse } from '../common/types'
import { getToken } from './auth'

export type StatusFilter = 'ALL' | ApplicationStatus
export type EditedFilter = 'ALL' | 'true' | 'false'
export type DecisionAction = 'approve' | 'reject' | 'request-revision'
export type TransferAction = 'accept-transfer' | 'decline-transfer' | 'cancel-transfer'

/* Ошибка HTTP: хранит код ответа сервера */
export class ApiError extends Error {
    status: number

    constructor(status: number) {
        super(`HTTP ${status}`)
        this.status = status
    }
}

/* Что делать, если сервер не принял токен */
let onUnauthorized: (() => void) | null = null

export function setUnauthorizedHandler(handler: (() => void) | null): void {
    onUnauthorized = handler
}

/* Общий запрос: добавляет токен и проверяет код ответа */
async function request(path: string, method = 'GET', body?: unknown) {
    const headers: Record<string, string> = { 'Content-Type': 'application/json' }
    const token = getToken()
    if (token !== '') {
        headers['Authorization'] = `Bearer ${token}`
    }
    const res = await fetch(path, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
    })
    if (!res.ok) {
        if (res.status === 401 && token !== '') {
            onUnauthorized?.() // токен просрочен или недействителен
        }
        throw new ApiError(res.status)
    }
    if (res.status === 204) {
        return null // пустой ответ
    }
    return res.json()
}

/* Вход */
export function login(email: string, password: string): Promise<LoginResponse> {
    return request('/auth/login', 'POST', { email, password })
}

export function fetchOrganizerApplications(status: StatusFilter, edited: EditedFilter): Promise<Application[]> {
    const params = new URLSearchParams()
    if (status !== 'ALL') {
        params.set('status', status);
    }
    if (edited !== 'ALL') {
        params.set('edited', edited);
    }
    return request(`/organizer/applications?${params}`)
}

export async function moderateApplication(id: string, action: DecisionAction, comment: string): Promise<void> {
    await request(`/organizer/applications/${id}/${action}`, 'PATCH', { comment })
}

export async function deleteApplication(id: string): Promise<void> {
    await request(`/organizer/applications/${id}`, 'DELETE')
}

export async function submitApplication(data: ApplicationFields): Promise<void> {
    await request('/applications', 'POST', data)
}

export async function register(data: { fullName: string, email: string, phone: string, password: string }): Promise<void> {
    await request('/persons', 'POST', data)
}

export function fetchMyApplications(): Promise<Application[]> {
    return request('/applications')
}

export async function editApplication(id: string, data: ApplicationFields): Promise<void> {
    await request(`/applications/${id}`, 'PUT', data)
}

export async function withdrawApplication(id: string): Promise<void> {
    await request(`/applications/${id}/withdraw`, 'PATCH')
}

export function fetchExpertApplications(): Promise<ExpertApplication[]> {
    return request('/expert/applications')
}

export async function registerExpert(data: { fullName: string, email: string, password: string, directionId: number }): Promise<void> {
    await request('/persons/expert', 'POST', data)
}

export function fetchDirections(): Promise<Direction[]> {
    return request('/directions')
}

export async function transferApplication(id: string, directionId: number): Promise<void> {
    await request(`/organizer/applications/${id}/transfer`, 'PATCH', { directionId })
}

export async function registerOrganizer(data: { fullName: string, email: string, password: string, directionId: number }): Promise<void> {
    await request('/persons/organizer', 'POST', data)
}

export function fetchIncomingTransfers(): Promise<Application[]> {
    return request('/organizer/applications/incoming')
}

export async function changeTransfer(id: string, action: TransferAction): Promise<void> {
    await request(`/organizer/applications/${id}/${action}`, 'PATCH')
}
