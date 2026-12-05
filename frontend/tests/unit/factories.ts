import type { Application, Person } from '../../src/common/types'

export const PERSON: Person = {
    id: 'p1',
    fullName: 'Иванов Иван Иванович',
    email: 'ivan@example.com',
    phone: '89001234567',
    role: 'PARTICIPANT',
    directionId: null,
}

/* Заявка с полями по умолчанию */
export function makeApplication(over: Partial<Application> = {}): Application {
    return {
        id: 'app-1',
        title: 'Тема',
        annotation: 'Аннотация',
        thesisText: 'Текст тезисов',
        applicantCategory: 'STUDENT',
        status: 'SUBMITTED',
        createdAt: '2026-12-01T10:00:00Z',
        updatedAt: '2026-12-01T10:00:00Z',
        editCount: 0,
        lastEditedAt: null,
        withdrawnAt: null,
        moderationComment: null,
        decidedAt: null,
        decidedByName: null,
        transferDirectionId: null,
        directionId: 7,
        supervisors: [{ fullName: 'Дроботов Алексей Владимирович', workplace: 'ВолгГТУ' }],
        authors: [{ person: PERSON, groupName: 'ПрИн-467', fundingType: 'BUDGET' }],
        ...over,
    }
}
