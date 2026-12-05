import { describe, expect, it } from 'vitest'
import { EMPTY_FORM, fieldsFromApplication } from '../../src/common/applicationFields'
import { makeApplication, PERSON } from './factories.ts'

describe('EMPTY_FORM', () => {
    it('пустая форма подачи: одно пустое поле руководителя, без соавтора и направления', () => {
        expect(EMPTY_FORM.title).toBe('')
        expect(EMPTY_FORM.directionId).toBeNull()
        expect(EMPTY_FORM.coAuthor).toBeNull()
        expect(EMPTY_FORM.applicantCategory).toBe('STUDENT')
        expect(EMPTY_FORM.supervisors).toEqual([{ fullName: '', workplace: '' }])
    })
})

describe('fieldsFromApplication', () => {
    it('переносит заявку с одним автором в поля формы редактирования', () => {
        const fields = fieldsFromApplication(makeApplication({ title: 'Моя тема', directionId: 7 }))

        expect(fields.title).toBe('Моя тема')
        expect(fields.groupName).toBe('ПрИн-467')
        expect(fields.fundingType).toBe('BUDGET')
        expect(fields.directionId).toBe(7)
        expect(fields.coAuthor).toBeNull()
    })

    it('данные второго автора попадают в поля соавтора', () => {
        const coAuthor = { ...PERSON, id: 'p2', email: 'co@example.com' }
        const application = makeApplication({
            authors: [
                { person: PERSON, groupName: 'ПрИн-467', fundingType: 'BUDGET' },
                { person: coAuthor, groupName: 'ПрИн-468', fundingType: 'CONTRACT' },
            ],
        })

        const fields = fieldsFromApplication(application)

        expect(fields.coAuthor).toEqual({ email: 'co@example.com', groupName: 'ПрИн-468', fundingType: 'CONTRACT' })
        expect(fields.supervisors).toEqual(application.supervisors)
        expect(fields.supervisors[0]).not.toBe(application.supervisors[0])
    })
})
