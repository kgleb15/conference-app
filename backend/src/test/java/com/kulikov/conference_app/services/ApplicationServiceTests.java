package com.kulikov.conference_app.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.kulikov.conference_app.auth.CurrentUser;
import com.kulikov.conference_app.config.ConferenceProperties;
import com.kulikov.conference_app.model.application.ApplicantCategory;
import com.kulikov.conference_app.model.application.Application;
import com.kulikov.conference_app.dto.request.ApplicationRequest;
import com.kulikov.conference_app.model.application.ApplicationStatus;
import com.kulikov.conference_app.model.application.FundingType;
import com.kulikov.conference_app.model.Direction;
import com.kulikov.conference_app.model.person.Expert;
import com.kulikov.conference_app.model.person.Organizer;
import com.kulikov.conference_app.model.person.Participant;
import com.kulikov.conference_app.dto.request.ParticipantRequest;
import com.kulikov.conference_app.model.person.Person;
import com.kulikov.conference_app.dto.request.StaffRequest;
import com.kulikov.conference_app.dto.request.SupervisorRequest;
import com.kulikov.conference_app.model.person.PersonRole;
import com.kulikov.conference_app.repositories.memory.InMemoryApplicationRepository;
import com.kulikov.conference_app.repositories.memory.InMemoryDirectionRepository;
import com.kulikov.conference_app.repositories.memory.InMemoryPersonRepository;

public class ApplicationServiceTests {

    private static final Instant DEADLINE = Instant.parse("2026-03-15T23:59:59Z");
    private static final String BEFORE = "2026-03-10T12:00:00Z";
    private static final String AFTER = "2026-03-16T00:00:00Z";

    private static final Instant DEADLINE_T2 = Instant.parse("2026-03-20T23:59:59Z");
    private static final String AFTER_T2 = "2026-03-21T00:00:00Z";

    private static final List<SupervisorRequest> SUPERVISORS = List.of(
            new SupervisorRequest("Дроботов Алексей Владимирович", "ВолгГТУ, каф. АПП"));

    private final InMemoryApplicationRepository _appRepo = new InMemoryApplicationRepository();
    private final InMemoryPersonRepository _personRepo = new InMemoryPersonRepository();
    private final InMemoryDirectionRepository _dirRepo = new InMemoryDirectionRepository();

    private ApplicationService serviceAt(String now, String personId) {
        ConferenceProperties props = new ConferenceProperties();
        props.setDeadlineT1(DEADLINE);
        props.setDeadlineT2(DEADLINE_T2);
        Clock clock = Clock.fixed(Instant.parse(now), ZoneOffset.UTC);
        CurrentUser currentUser = new CurrentUser() {
            @Override
            public Optional<String> personId() {
                if (personId == null || personId.isBlank()) {
                    return Optional.empty();
                }
                return Optional.of(personId);
            }
        };
        return new ApplicationService(_appRepo, _personRepo, _dirRepo, currentUser, props, clock);
    }

    private Direction direction(int id) {
        return _dirRepo.findById(id).orElseThrow();
    }

    /** Регистрирует участника и возвращает его сущность */
    private Person registerPerson(String fullName) {
        ParticipantRequest req = new ParticipantRequest(fullName,
                "abc123@yandex.ru", "88000000000", "password123");
        return _personRepo.save(new Participant(req, "hash"));
    }

    /** Регистрирует организатора направления 7 */
    private Person registerOrganizer(String fullName) {
        return registerOrganizer(fullName, 7);
    }

    /** Регистрирует организатора указанного направления */
    private Person registerOrganizer(String fullName, int directionId) {
        StaffRequest req = new StaffRequest(fullName, "org" + directionId + "@yandex.ru", "password123", directionId);
        return _personRepo.save(new Organizer(req, "hash", direction(directionId)));
    }

    /** Регистрирует члена экспертной комиссии направления 7 */
    private Person registerExpert(String fullName) {
        return registerExpert(fullName, 7);
    }

    /** Регистрирует члена экспертной комиссии указанного направления */
    private Person registerExpert(String fullName, int directionId) {
        StaffRequest req = new StaffRequest(fullName, "exp" + directionId + "@yandex.ru", "password123", directionId);
        return _personRepo.save(new Expert(req, "hash", direction(directionId)));
    }

    /** Создаёт запрос заявки с заданным заголовком */
    private ApplicationRequest request(String title) {
        return new ApplicationRequest(title, "Аннотация", "Текст тезиса", "ПрИн-467",
                ApplicantCategory.STUDENT, FundingType.BUDGET, 7, SUPERVISORS, null);
    }

    /** Создаёт запрос заявки в указанное направление */
    private ApplicationRequest requestIn(String title, int directionId) {
        return new ApplicationRequest(title, "Аннотация", "Текст тезиса", "ПрИн-467",
                ApplicantCategory.STUDENT, FundingType.BUDGET, directionId, SUPERVISORS, null);
    }

    private Application create(ApplicationService service, String title) {
        return service.submit(request(title)).application();
    }

    /** Участник подаёт заявку и сразу отзывает её */
    private Application withdrawnApplication(Person participant) {
        ApplicationService service = serviceAt(BEFORE, participant.getId());
        Application created = create(service, "Тема");
        service.withdraw(created.getId());
        return created;
    }

    /**
     * Считает количество заявок у текущего пользователя
     */
    private int count(ApplicationService service) {
        ServiceListResult result = service.findAll();
        if (result.applications() == null) {
            return 0;
        }
        int n = 0;
        for (Application a : result.applications()) {
            n++;
        }
        return n;
    }

    /** Переводит заявку в REVISION_REQUESTED, как это сделает организатор */
    private void requestRevision(Application a, Person organizer) {
        a.requestRevision(organizer, "Допишите введение", Instant.parse(BEFORE));
    }

    // ---------------- GET ----------------

    @Test
    void test_getApplications() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        assertEquals(0, count(service));

        Application first = create(service, "Первая");
        create(service, "Вторая");

        assertEquals(2, count(service));

        ServiceResult result = service.get(first.getId());
        assertEquals(ServiceStatus.OK, result.status());

        Application a = result.application();
        assertEquals(first.getId(), a.getId());
        assertEquals(ApplicationStatus.SUBMITTED, a.getStatus());
        assertEquals(first.getCreatedAt(), a.getCreatedAt());
        assertEquals(first.getUpdatedAt(), a.getUpdatedAt());
        assertEquals("Первая", a.getTitle());
        assertEquals("Текст тезиса", a.getThesisText());
        assertEquals("Аннотация", a.getAnnotation());

        assertNotNull(a.getOwner());
        assertEquals(owner.getId(), a.getOwner().getId());
        assertEquals("Иванов Иван Иванович", a.getOwner().getFullName());
        assertEquals("ПрИн-467", a.getGroupName());
        assertEquals(ApplicantCategory.STUDENT, a.getApplicantCategory());
        assertEquals(FundingType.BUDGET, a.getFundingType());
        assertEquals("abc123@yandex.ru", a.getOwner().getEmail());
        assertEquals("88000000000", a.getOwner().getPhone());
        assertEquals(PersonRole.PARTICIPANT, a.getOwner().getRole());
    }

    @Test
    void test_findAll_showsOnlyOwnApplications() {
        Person first = registerPerson("Иванов Иван Иванович");
        Person second = registerPerson("Петров Пётр Петрович");

        ApplicationService firstService = serviceAt(BEFORE, first.getId());
        ApplicationService secondService = serviceAt(BEFORE, second.getId());

        create(firstService, "Первая");
        create(firstService, "Вторая");
        create(secondService, "Третья");

        assertEquals(2, count(firstService));
        assertEquals(1, count(secondService));

        ServiceListResult firstList = firstService.findAll();
        assertEquals(ServiceStatus.OK, firstList.status());
        for (Application a : firstList.applications()) {
            assertEquals(first.getId(), a.getOwner().getId());
        }
    }

    @Test
    void test_findAll_noCurrentUser() {
        ApplicationService service = serviceAt(BEFORE, null);

        ServiceListResult result = service.findAll();

        assertEquals(ServiceStatus.UNAUTHORIZED, result.status());
        assertNull(result.applications());
    }

    @Test
    void test_getApplication() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application created = create(service, "Тема");

        ServiceResult result = service.get(created.getId());

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());

        Application a = result.application();
        assertEquals(created.getId(), a.getId());
        assertEquals("Тема", a.getTitle());
        assertEquals("Текст тезиса", a.getThesisText());
        assertEquals("Аннотация", a.getAnnotation());
        assertEquals(ApplicationStatus.SUBMITTED, a.getStatus());
        assertEquals(owner.getId(), a.getOwner().getId());
        assertEquals("Иванов Иван Иванович", a.getOwner().getFullName());
        assertEquals("ПрИн-467", a.getGroupName());
        assertEquals(ApplicantCategory.STUDENT, a.getApplicantCategory());
        assertEquals(FundingType.BUDGET, a.getFundingType());
        assertEquals("abc123@yandex.ru", a.getOwner().getEmail());
        assertEquals("88000000000", a.getOwner().getPhone());

        ServiceResult missing = service.get("0987654321");
        assertEquals(ServiceStatus.NOT_FOUND, missing.status());
        assertNull(missing.application());
    }

    @Test
    void test_get_otherPersonsApplication() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person other = registerPerson("Петров Пётр Петрович");

        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application created = create(ownerService, "Тема");

        ApplicationService otherService = serviceAt(BEFORE, other.getId());
        ServiceResult result = otherService.get(created.getId());

        assertEquals(ServiceStatus.NOT_FOUND, result.status());
        assertNull(result.application());
    }

    @Test
    void test_get_noCurrentUser() {
        ApplicationService service = serviceAt(BEFORE, null);

        ServiceResult result = service.get("1234567890");

        assertEquals(ServiceStatus.UNAUTHORIZED, result.status());
        assertNull(result.application());
    }

    // ---------------- POST ----------------

    @Test
    void test_submit_returnsCreated() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());

        ServiceResult result = service.submit(request("Тема"));

        assertEquals(ServiceStatus.CREATED, result.status());
        assertNotNull(result.application());
        assertEquals("Тема", result.application().getTitle());
        assertEquals("Текст тезиса", result.application().getThesisText());
        assertEquals("Аннотация", result.application().getAnnotation());
        assertEquals(ApplicationStatus.SUBMITTED, result.application().getStatus());

        assertEquals(owner.getId(), result.application().getOwner().getId());
        assertEquals("Иванов Иван Иванович", result.application().getOwner().getFullName());
        assertEquals("ПрИн-467", result.application().getGroupName());
        assertEquals(ApplicantCategory.STUDENT, result.application().getApplicantCategory());
        assertEquals(FundingType.BUDGET, result.application().getFundingType());
        assertEquals("abc123@yandex.ru", result.application().getOwner().getEmail());
        assertEquals("88000000000", result.application().getOwner().getPhone());

        assertEquals(1, count(service));
    }

    @Test
    void test_submit_afterDeadline() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(AFTER, owner.getId());

        ServiceResult result = service.submit(request("Тема"));

        assertEquals(ServiceStatus.DEADLINE_PASSED, result.status());
        assertNull(result.application());
        assertEquals(0, count(service));
    }

    @Test
    void test_submit_noCurrentUser() {
        ApplicationService service = serviceAt(BEFORE, null);

        ServiceResult result = service.submit(request("Тема"));

        assertEquals(ServiceStatus.UNAUTHORIZED, result.status());
        assertNull(result.application());
        assertEquals(0, count(service));
    }

    @Test
    void test_submit_unknownCurrentUser() {
        ApplicationService service = serviceAt(BEFORE, "123");

        ServiceResult result = service.submit(request("Тема"));

        assertEquals(ServiceStatus.UNAUTHORIZED, result.status());
        assertNull(result.application());
        assertEquals(0, count(service));
    }

    // ---------------- PUT ----------------

    @Test
    void test_edit_updatesExisting() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application created = create(service, "Старая");

        ServiceResult result = service.edit(created.getId(), request("Новая"));

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());
        assertEquals(created.getId(), result.application().getId());
        assertEquals("Новая", result.application().getTitle());
        assertEquals("Текст тезиса", result.application().getThesisText());
        assertEquals("Аннотация", result.application().getAnnotation());
        assertEquals(ApplicationStatus.SUBMITTED, result.application().getStatus());

        assertEquals(owner.getId(), result.application().getOwner().getId());
        assertEquals("Иванов Иван Иванович", result.application().getOwner().getFullName());
        assertEquals("ПрИн-467", result.application().getGroupName());
        assertEquals(ApplicantCategory.STUDENT, result.application().getApplicantCategory());
        assertEquals(FundingType.BUDGET, result.application().getFundingType());
        assertEquals("abc123@yandex.ru", result.application().getOwner().getEmail());
        assertEquals("88000000000", result.application().getOwner().getPhone());

        assertEquals(1, count(service));
    }

    @Test
    void test_edit_withdrawn() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application created = create(service, "Тема");
        service.withdraw(created.getId());

        ServiceResult found = service.get(created.getId());
        assertEquals(ServiceStatus.OK, found.status());
        Application a = found.application();

        assertEquals(created.getId(), a.getId());
        assertEquals("Тема", a.getTitle());
        assertEquals("Текст тезиса", a.getThesisText());
        assertEquals("Аннотация", a.getAnnotation());
        assertEquals(owner.getId(), a.getOwner().getId());
        assertEquals("Иванов Иван Иванович", a.getOwner().getFullName());
        assertEquals("ПрИн-467", a.getGroupName());
        assertEquals(ApplicantCategory.STUDENT, a.getApplicantCategory());
        assertEquals(FundingType.BUDGET, a.getFundingType());
        assertEquals("abc123@yandex.ru", a.getOwner().getEmail());
        assertEquals("88000000000", a.getOwner().getPhone());
        assertEquals(ApplicationStatus.WITHDRAWN, a.getStatus());

        ServiceResult result = service.edit(created.getId(), request("Другая"));

        assertEquals(ServiceStatus.WITHDRAWN, result.status());
        assertNull(result.application());
        assertEquals(1, count(service));
    }

    @Test
    void test_edit_afterDeadline() {
        Person owner = registerPerson("Иванов Иван Иванович");

        ApplicationService before = serviceAt(BEFORE, owner.getId());
        Application created = create(before, "Тема");

        ApplicationService after = serviceAt(AFTER, owner.getId());
        ServiceResult result = after.edit(created.getId(), request("Новая"));

        assertEquals(ServiceStatus.DEADLINE_PASSED, result.status());
        assertNull(result.application());

        ServiceResult stored = after.get(created.getId());
        assertEquals("Тема", stored.application().getTitle());
        assertEquals("Текст тезиса", stored.application().getThesisText());
        assertEquals("Аннотация", stored.application().getAnnotation());
        assertEquals(owner.getId(), stored.application().getOwner().getId());
        assertEquals(1, count(after));
    }

    @Test
    void test_edit_otherPersonsApplication() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person other = registerPerson("Петров Пётр Петрович");

        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application created = create(ownerService, "Тема");

        ApplicationService otherService = serviceAt(BEFORE, other.getId());
        ServiceResult result = otherService.edit(created.getId(), request("Взлом"));

        assertEquals(ServiceStatus.NOT_FOUND, result.status());
        assertNull(result.application());

        // Заявка не изменилась
        ServiceResult stored = ownerService.get(created.getId());
        assertEquals("Тема", stored.application().getTitle());
    }

    // ---------------- PATCH ----------------

    @Test
    void test_withdraw_changesStatusToWithdrawn() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application created = create(service, "Тема");

        ServiceResult result = service.withdraw(created.getId());

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());
        assertEquals(ApplicationStatus.WITHDRAWN, result.application().getStatus());
        assertEquals("Текст тезиса", result.application().getThesisText());
        assertEquals("Аннотация", result.application().getAnnotation());
        assertEquals(owner.getId(), result.application().getOwner().getId());
        assertEquals(1, count(service));
    }

    @Test
    void test_withdraw_unknownId() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());

        ServiceResult result = service.withdraw("0101010101");

        assertEquals(ServiceStatus.NOT_FOUND, result.status());
        assertNull(result.application());
        assertEquals(0, count(service));
    }

    @Test
    void test_withdraw_doubleTimes() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application created = create(service, "Тема");

        ServiceResult result = service.withdraw(created.getId());

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());
        assertEquals(ApplicationStatus.WITHDRAWN, result.application().getStatus());

        ServiceResult result2 = service.withdraw(created.getId());

        assertEquals(ServiceStatus.OK, result2.status());
        assertNotNull(result2.application());
        assertEquals(ApplicationStatus.WITHDRAWN, result2.application().getStatus());

        assertEquals("Текст тезиса", result2.application().getThesisText());
        assertEquals("Аннотация", result2.application().getAnnotation());
        assertEquals(owner.getId(), result2.application().getOwner().getId());
        assertEquals(1, count(service));
    }

    @Test
    void test_withdraw_afterDeadline() {
        Person owner = registerPerson("Иванов Иван Иванович");

        ApplicationService before = serviceAt(BEFORE, owner.getId());
        Application created = create(before, "Тема");

        ApplicationService after = serviceAt(AFTER, owner.getId());
        ServiceResult result = after.withdraw(created.getId());

        assertEquals(ServiceStatus.DEADLINE_PASSED, result.status());
        assertNull(result.application());

        ServiceResult stored = after.get(created.getId());
        assertEquals(ApplicationStatus.SUBMITTED, stored.application().getStatus());
        assertEquals("Текст тезиса", stored.application().getThesisText());
        assertEquals("Аннотация", stored.application().getAnnotation());
        assertEquals(owner.getId(), stored.application().getOwner().getId());
        assertEquals(1, count(after));
    }

    @Test
    void test_withdraw_noCurrentUser() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService withUser = serviceAt(BEFORE, owner.getId());
        Application created = create(withUser, "Тема");

        ApplicationService withoutUser = serviceAt(BEFORE, null);
        ServiceResult result = withoutUser.withdraw(created.getId());

        assertEquals(ServiceStatus.UNAUTHORIZED, result.status());
        assertNull(result.application());
    }

    @Test
    void test_withdraw_otherPersonsApplication_returnsNotFound() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person other = registerPerson("Петров Пётр Петрович");

        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application created = create(ownerService, "Тема");

        ApplicationService otherService = serviceAt(BEFORE, other.getId());
        ServiceResult result = otherService.withdraw(created.getId());

        assertEquals(ServiceStatus.NOT_FOUND, result.status());
        assertNull(result.application());

        // Статус не изменился
        ServiceResult stored = ownerService.get(created.getId());
        assertEquals(ApplicationStatus.SUBMITTED, stored.application().getStatus());
    }

    @Test
    void test_submit_organizerForbidden() {
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService service = serviceAt(BEFORE, organizer.getId());

        ServiceResult result = service.submit(request("Тема"));

        assertEquals(ServiceStatus.FORBIDDEN, result.status());
        assertNull(result.application());
        assertEquals(0, count(service));
    }

    @Test
    void test_edit_organizerForbidden() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application created = create(ownerService, "Тема");

        ServiceResult result = serviceAt(BEFORE, organizer.getId()).edit(created.getId(), request("12345"));

        assertEquals(ServiceStatus.FORBIDDEN, result.status());
        assertNull(result.application());

        Application stored = ownerService.get(created.getId()).application();
        assertEquals("Тема", stored.getTitle());
        assertEquals("Текст тезиса", stored.getThesisText());
        assertEquals("Аннотация", stored.getAnnotation());
        assertEquals(ApplicationStatus.SUBMITTED, stored.getStatus());
        assertEquals(0, stored.getEditCount());
        assertNull(stored.getLastEditedAt());
        assertNull(stored.getWithdrawnAt());
        assertEquals(owner.getId(), stored.getOwner().getId());
        assertEquals(1, count(ownerService));
    }

    @Test
    void test_withdraw_organizerForbidden() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application created = create(ownerService, "Тема");

        ServiceResult result = serviceAt(BEFORE, organizer.getId()).withdraw(created.getId());

        assertEquals(ServiceStatus.FORBIDDEN, result.status());
        assertNull(result.application());

        Application stored = ownerService.get(created.getId()).application();
        assertEquals(ApplicationStatus.SUBMITTED, stored.getStatus());
        assertEquals("Тема", stored.getTitle());
        assertEquals(0, stored.getEditCount());
        assertNull(stored.getWithdrawnAt());
        assertEquals(owner.getId(), stored.getOwner().getId());
        assertEquals(1, count(ownerService));
    }

    @Test
    void test_findAllForOrganizer_returnsAllApplications() {
        Person first = registerPerson("Иванов Иван Иванович");
        Person second = registerPerson("Петров Пётр Петрович");
        Person organizer = registerOrganizer("Сидоров Сидор");

        ApplicationService firstService = serviceAt(BEFORE, first.getId());
        ApplicationService secondService = serviceAt(BEFORE, second.getId());
        ApplicationService orgService = serviceAt(BEFORE, organizer.getId());

        create(firstService, "Первая");
        create(firstService, "Вторая");
        create(secondService, "Третья");

        ServiceListResult result = orgService.findAllForOrganizer(null, null);

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.applications());
        assertEquals(3, result.applications().size());
    }

    @Test
    void test_findAllForOrganizer_noCurrentUser() {
        ServiceListResult result = serviceAt(BEFORE, null).findAllForOrganizer(null, null);

        assertEquals(ServiceStatus.UNAUTHORIZED, result.status());
        assertNull(result.applications());
    }

    @Test
    void test_findAllForOrganizer_participantForbidden() {
        Person participant = registerPerson("Иванов Иван Иванович");
        create(serviceAt(BEFORE, participant.getId()), "Первая");

        ServiceListResult result = serviceAt(BEFORE, participant.getId()).findAllForOrganizer(null, null);

        assertEquals(ServiceStatus.FORBIDDEN, result.status());
        assertNull(result.applications());
        assertNotNull(participant);
    }

    @Test
    void test_findAllForOrganizer_filterByStatus() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");

        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        ApplicationService orgService = serviceAt(BEFORE, organizer.getId());

        create(ownerService, "Первая");
        Application second = create(ownerService, "Вторая");
        ownerService.withdraw(second.getId());

        ServiceListResult submitted = orgService.findAllForOrganizer(ApplicationStatus.SUBMITTED, null);

        assertEquals(ServiceStatus.OK, submitted.status());
        assertEquals(1, submitted.applications().size());
        assertEquals("Первая", submitted.applications().get(0).getTitle());

        ServiceListResult withdrawn = orgService.findAllForOrganizer(ApplicationStatus.WITHDRAWN, null);
        assertEquals(ServiceStatus.OK, withdrawn.status());
        assertEquals(1, withdrawn.applications().size());
        assertEquals("Вторая", withdrawn.applications().get(0).getTitle());
    }

    @Test
    void test_findAllForOrganizer_filterByEdited() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");

        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        ApplicationService orgService = serviceAt(BEFORE, organizer.getId());

        create(ownerService, "Не изменённая");
        Application edited = create(ownerService, "Изменённая");
        ownerService.edit(edited.getId(), request("После правки"));

        ServiceListResult onlyEdited = orgService.findAllForOrganizer(null, true);
        assertEquals(ServiceStatus.OK, onlyEdited.status());
        assertEquals(1, onlyEdited.applications().size());
        assertEquals("После правки", onlyEdited.applications().get(0).getTitle());

        ServiceListResult onlyNotEdited = orgService.findAllForOrganizer(null, false);
        assertEquals(ServiceStatus.OK, onlyNotEdited.status());
        assertEquals(1, onlyNotEdited.applications().size());
        assertEquals("Не изменённая", onlyNotEdited.applications().get(0).getTitle());
    }

    @Test
    void test_edit_revisionRequestedAfterT1BeforeT2() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        requestRevision(created, organizer);

        ServiceResult result = serviceAt(AFTER, owner.getId()).edit(created.getId(), request("Доработанная"));

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());
        assertEquals(created.getId(), result.application().getId());
        assertEquals("Доработанная", result.application().getTitle());
        assertEquals("Текст тезиса", result.application().getThesisText());
        assertEquals("Аннотация", result.application().getAnnotation());
        assertEquals(ApplicationStatus.SUBMITTED, result.application().getStatus());
        assertEquals(1, result.application().getEditCount());
        assertNotNull(result.application().getLastEditedAt());
        assertNull(result.application().getWithdrawnAt());
        assertEquals(owner.getId(), result.application().getOwner().getId());
        assertEquals(organizer.getId(), result.application().getDecidedBy().getId());
        assertEquals("Допишите введение", result.application().getModerationComment());
        assertEquals(1, count(serviceAt(AFTER, owner.getId())));
    }

    @Test
    void test_edit_revisionRequestedAfterT2() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        requestRevision(created, organizer);

        ApplicationService late = serviceAt(AFTER_T2, owner.getId());
        ServiceResult result = late.edit(created.getId(), request("Слишком поздно"));

        assertEquals(ServiceStatus.DEADLINE_PASSED, result.status());
        assertNull(result.application());
        Application stored = late.get(created.getId()).application();
        assertEquals("Тема", stored.getTitle());
        assertEquals(ApplicationStatus.REVISION_REQUESTED, stored.getStatus());
        assertEquals(0, stored.getEditCount());
        assertNull(stored.getLastEditedAt());
    }

    @Test
    void test_edit_approvedAndRejectedInvalidState() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application approved = create(service, "Утверждённая");
        Application rejected = create(service, "Отклонённая");
        approved.approve(organizer, null, Instant.parse(BEFORE));
        rejected.reject(organizer, "Нет", Instant.parse(BEFORE));

        ServiceResult first = service.edit(approved.getId(), request("Новая"));
        ServiceResult second = service.edit(rejected.getId(), request("Новая"));

        assertEquals(ServiceStatus.INVALID_STATE, first.status());
        assertNull(first.application());
        assertEquals(ServiceStatus.INVALID_STATE, second.status());
        assertNull(second.application());

        assertEquals("Утверждённая", service.get(approved.getId()).application().getTitle());
        assertEquals(ApplicationStatus.APPROVED, service.get(approved.getId()).application().getStatus());
        assertEquals("Отклонённая", service.get(rejected.getId()).application().getTitle());
        assertEquals(ApplicationStatus.REJECTED, service.get(rejected.getId()).application().getStatus());
        assertEquals(0, service.get(approved.getId()).application().getEditCount());
        assertEquals(0, service.get(rejected.getId()).application().getEditCount());
    }

    @Test
    void test_withdraw_revisionRequestedAfterT1() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        requestRevision(created, organizer);

        assertEquals(ApplicationStatus.REVISION_REQUESTED, created.getStatus());
        ServiceResult result = serviceAt(AFTER, owner.getId()).withdraw(created.getId());

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());
        assertEquals(ApplicationStatus.WITHDRAWN, result.application().getStatus());
        assertNotNull(result.application().getWithdrawnAt());
        assertEquals("Тема", result.application().getTitle());
        assertEquals(owner.getId(), result.application().getOwner().getId());
        assertEquals("Допишите введение", result.application().getModerationComment());
    }

    @Test
    void test_withdraw_revisionRequestedAfterT2() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        requestRevision(created, organizer);

        ApplicationService late = serviceAt(AFTER_T2, owner.getId());
        ServiceResult result = late.withdraw(created.getId());

        assertEquals(ServiceStatus.DEADLINE_PASSED, result.status());
        assertNull(result.application());
        assertEquals(ApplicationStatus.REVISION_REQUESTED, late.get(created.getId()).application().getStatus());
        assertNull(late.get(created.getId()).application().getWithdrawnAt());
    }

    @Test
    void test_withdraw_alreadyApproved() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application created = create(service, "Тема");
        created.approve(organizer, "Принята", Instant.parse(BEFORE));

        ServiceResult result = service.withdraw(created.getId());

        assertEquals(ServiceStatus.INVALID_STATE, result.status());
        assertNull(result.application());

        Application stored = service.get(created.getId()).application();
        assertEquals(ApplicationStatus.APPROVED, stored.getStatus());
        assertNull(stored.getWithdrawnAt());
        assertEquals("Принята", stored.getModerationComment());
        assertEquals(1, count(service));
    }

    @Test
    void test_approve_byOrganizer() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application created = create(ownerService, "Тема");

        ServiceResult result = serviceAt(BEFORE, organizer.getId()).approve(created.getId(), "Принята");

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());
        Application a = result.application();
        assertEquals(created.getId(), a.getId());
        assertEquals(ApplicationStatus.APPROVED, a.getStatus());
        assertEquals("Принята", a.getModerationComment());
        assertEquals(Instant.parse(BEFORE), a.getDecidedAt());
        assertEquals(Instant.parse(BEFORE), a.getUpdatedAt());
        assertNotNull(a.getDecidedBy());
        assertEquals(organizer.getId(), a.getDecidedBy().getId());
        assertEquals(PersonRole.ORGANIZER, a.getDecidedBy().getRole());
        assertEquals("Тема", a.getTitle());
        assertEquals("Текст тезиса", a.getThesisText());
        assertEquals("Аннотация", a.getAnnotation());
        assertEquals(owner.getId(), a.getOwner().getId());
        assertEquals(0, a.getEditCount());
        assertNull(a.getWithdrawnAt());
    }

    @Test
    void test_reject_byOrganizer() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");

        ServiceResult result = serviceAt(AFTER_T2, organizer.getId()).reject(created.getId(), "Не по теме");

        assertEquals(ServiceStatus.OK, result.status());
        assertEquals(ApplicationStatus.REJECTED, result.application().getStatus());
        assertEquals("Не по теме", result.application().getModerationComment());
        assertEquals(Instant.parse(AFTER_T2), result.application().getDecidedAt());
        assertEquals(organizer.getId(), result.application().getDecidedBy().getId());
        assertEquals(owner.getId(), result.application().getOwner().getId());
        assertEquals(0, result.application().getEditCount());
    }

    @Test
    void test_requestRevision_byOrganizer() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application created = create(ownerService, "Тема");

        ServiceResult result = serviceAt(BEFORE, organizer.getId()).requestRevision(created.getId(), "Допишите");

        assertEquals(ServiceStatus.OK, result.status());
        assertEquals(ApplicationStatus.REVISION_REQUESTED, result.application().getStatus());
        assertEquals("Допишите", result.application().getModerationComment());
        assertEquals(Instant.parse(BEFORE), result.application().getDecidedAt());
        assertEquals(organizer.getId(), result.application().getDecidedBy().getId());

        // участник после T1, но до T2 дорабатывает заявку
        ServiceResult edited = serviceAt(AFTER, owner.getId()).edit(created.getId(), request("Доработанная"));
        assertEquals(ServiceStatus.OK, edited.status());
        assertEquals(ApplicationStatus.SUBMITTED, edited.application().getStatus());
        assertEquals(1, edited.application().getEditCount());
    }

    @Test
    void test_moderation_noCurrentUserOrParticipant() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");

        ApplicationService anonymous = serviceAt(BEFORE, null);
        assertEquals(ServiceStatus.UNAUTHORIZED, anonymous.approve(created.getId(), "ok").status());
        assertEquals(ServiceStatus.UNAUTHORIZED, anonymous.reject(created.getId(), "no").status());
        assertEquals(ServiceStatus.UNAUTHORIZED, anonymous.requestRevision(created.getId(), "fix").status());

        ApplicationService participant = serviceAt(BEFORE, owner.getId());
        ServiceResult forbidden = participant.approve(created.getId(), "ok");
        assertEquals(ServiceStatus.FORBIDDEN, forbidden.status());
        assertNull(forbidden.application());
        assertEquals(ServiceStatus.FORBIDDEN, participant.reject(created.getId(), "no").status());
        assertEquals(ServiceStatus.FORBIDDEN, participant.requestRevision(created.getId(), "fix").status());

        assertEquals(ApplicationStatus.SUBMITTED, created.getStatus());
        assertNull(created.getDecidedBy());
        assertNull(created.getDecidedAt());
        assertNull(created.getModerationComment());
    }

    @Test
    void test_submit_limitExceeded() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person other = registerPerson("Петров Пётр Петрович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());

        assertEquals(ServiceStatus.CREATED, service.submit(request("Первая")).status());
        assertEquals(ServiceStatus.CREATED, service.submit(request("Вторая")).status());

        ServiceResult third = service.submit(request("Третья"));

        assertEquals(ServiceStatus.LIMIT_EXCEEDED, third.status());
        assertNull(third.application());
        assertEquals(2, count(service));
        assertEquals(2, _appRepo.findAll().size());

        ServiceResult otherResult = serviceAt(BEFORE, other.getId()).submit(request("Чужая"));
        assertEquals(ServiceStatus.CREATED, otherResult.status());
        assertEquals(3, _appRepo.findAll().size());
    }

    @Test
    void test_submit_withdrawnApplicationFreesSlot() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application first = create(service, "Первая");
        create(service, "Вторая");
        assertEquals(ServiceStatus.LIMIT_EXCEEDED, service.submit(request("Третья")).status());

        service.withdraw(first.getId());
        ServiceResult third = service.submit(request("Третья"));

        assertEquals(ServiceStatus.CREATED, third.status());
        assertEquals("Третья", third.application().getTitle());
        assertEquals(3, count(service));
        assertEquals(ServiceStatus.LIMIT_EXCEEDED, service.submit(request("Четвёртая")).status());
        assertEquals(3, _appRepo.findAll().size());
    }

    @Test
    void test_submit_approvedAndRejected() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        ApplicationService service = serviceAt(BEFORE, owner.getId());
        Application first = create(service, "Первая");
        Application second = create(service, "Вторая");

        first.approve(organizer, null, Instant.parse(BEFORE));
        assertEquals(ServiceStatus.LIMIT_EXCEEDED, service.submit(request("Третья")).status());

        second.reject(organizer, "Нет", Instant.parse(BEFORE));
        ServiceResult third = service.submit(request("Третья"));

        assertEquals(ServiceStatus.CREATED, third.status());
        assertEquals(ApplicationStatus.SUBMITTED, third.application().getStatus());
        assertEquals(owner.getId(), third.application().getOwner().getId());
        assertEquals(3, count(service));
    }

    @Test
    void test_findAllForExpert_onlyApproved() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Person expert = registerExpert("Кузнецов Кузьма Кузьмич");
        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application approved = create(ownerService, "Утверждённая");
        Application submitted = create(ownerService, "Поданная");
        approved.approve(organizer, "Принята", Instant.parse(BEFORE));

        ServiceListResult result = serviceAt(BEFORE, expert.getId()).findAllForExpert();

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.applications());
        assertEquals(1, result.applications().size());

        Application a = result.applications().get(0);
        assertEquals(approved.getId(), a.getId());
        assertEquals(ApplicationStatus.APPROVED, a.getStatus());
        assertEquals("Утверждённая", a.getTitle());
        assertEquals("Текст тезиса", a.getThesisText());
        assertEquals("Аннотация", a.getAnnotation());
        assertEquals("Принята", a.getModerationComment());
        assertEquals(Instant.parse(BEFORE), a.getDecidedAt());
        assertEquals(organizer.getId(), a.getDecidedBy().getId());

        assertEquals(ApplicationStatus.SUBMITTED, submitted.getStatus());
        assertEquals(2, _appRepo.findAll().size());
    }

    @Test
    void test_findAllForExpert_noCurrentUser() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        created.approve(organizer, "Принята", Instant.parse(BEFORE));

        ServiceListResult result = serviceAt(BEFORE, null).findAllForExpert();

        assertEquals(ServiceStatus.UNAUTHORIZED, result.status());
        assertNull(result.applications());
        assertEquals(ApplicationStatus.APPROVED, created.getStatus());
        assertEquals(1, _appRepo.findAll().size());
    }

    @Test
    void test_findAllForExpert_participantForbidden() {
        Person participant = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, participant.getId()), "Тема");
        created.approve(organizer, "Принята", Instant.parse(BEFORE));

        ServiceListResult result = serviceAt(BEFORE, participant.getId()).findAllForExpert();

        assertEquals(ServiceStatus.FORBIDDEN, result.status());
        assertNull(result.applications());
        assertEquals(PersonRole.PARTICIPANT, participant.getRole());
        assertEquals(ApplicationStatus.APPROVED, created.getStatus());
    }

    @Test
    void test_findAllForExpert_organizerForbidden() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        created.approve(organizer, "Принята", Instant.parse(BEFORE));

        ServiceListResult result = serviceAt(BEFORE, organizer.getId()).findAllForExpert();

        assertEquals(ServiceStatus.FORBIDDEN, result.status());
        assertNull(result.applications());
        assertEquals(PersonRole.ORGANIZER, organizer.getRole());
        assertEquals(ApplicationStatus.APPROVED, created.getStatus());
    }

    @Test
    void test_getForExpert_approved() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Сидоров Сидор");
        Person expert = registerExpert("Кузнецов Кузьма Кузьмич");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        created.approve(organizer, "Принята", Instant.parse(BEFORE));

        ServiceResult result = serviceAt(BEFORE, expert.getId()).getForExpert(created.getId());

        assertEquals(ServiceStatus.OK, result.status());
        assertNotNull(result.application());
        Application a = result.application();
        assertEquals(created.getId(), a.getId());
        assertEquals(ApplicationStatus.APPROVED, a.getStatus());
        assertEquals("Тема", a.getTitle());
        assertEquals("Текст тезиса", a.getThesisText());
        assertEquals("Аннотация", a.getAnnotation());
        assertEquals("Принята", a.getModerationComment());
        assertEquals(Instant.parse(BEFORE), a.getDecidedAt());
        assertEquals(organizer.getId(), a.getDecidedBy().getId());
        assertEquals(owner.getId(), a.getOwner().getId());
        assertEquals(0, a.getEditCount());
        assertNull(a.getWithdrawnAt());
    }

    @Test
    void test_getForExpert_notApproved() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person expert = registerExpert("Кузнецов Кузьма Кузьмич");
        Application created = create(serviceAt(BEFORE, owner.getId()), "Поданная");

        ServiceResult result = serviceAt(BEFORE, expert.getId()).getForExpert(created.getId());

        assertEquals(ServiceStatus.NOT_FOUND, result.status());
        assertNull(result.application());
        assertEquals(ApplicationStatus.SUBMITTED, created.getStatus());

        ServiceResult unknown = serviceAt(BEFORE, expert.getId()).getForExpert("нет-такой-заявки");
        assertEquals(ServiceStatus.NOT_FOUND, unknown.status());
        assertNull(unknown.application());
    }

    // ---------------- Направления ----------------

    @Test
    void test_submit_limitIsPerDirection() {
        Person owner = registerPerson("Иванов Иван Иванович");
        ApplicationService service = serviceAt(BEFORE, owner.getId());

        ServiceResult first = service.submit(requestIn("Первая", 7));
        assertEquals(ServiceStatus.CREATED, first.status());
        assertEquals(7, first.application().getDirection().getId());
        assertEquals("Программно-информационное обеспечение", first.application().getDirection().getName());
        assertEquals(owner.getId(), first.application().getOwner().getId());
        assertEquals(ServiceStatus.CREATED, service.submit(requestIn("Вторая", 7)).status());

        ServiceResult third = service.submit(requestIn("Третья", 7));
        assertEquals(ServiceStatus.LIMIT_EXCEEDED, third.status());
        assertNull(third.application());
        assertEquals(2, _appRepo.findAll().size());

        // в другое направление можно подать ещё две
        ServiceResult other = service.submit(requestIn("В другое", 8));
        assertEquals(ServiceStatus.CREATED, other.status());
        assertEquals(8, other.application().getDirection().getId());
        assertEquals("Экономика и управление", other.application().getDirection().getName());
        assertEquals(ServiceStatus.CREATED, service.submit(requestIn("В другое 2", 8)).status());

        ServiceResult fourth = service.submit(requestIn("В другое 3", 8));
        assertEquals(ServiceStatus.LIMIT_EXCEEDED, fourth.status());
        assertNull(fourth.application());
        assertEquals(4, _appRepo.findAll().size());
        assertEquals(4, count(service));
    }

    @Test
    void test_findAllForOrganizer_onlyOwnDirection() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer7 = registerOrganizer("Сидоров Сидор", 7);
        Person organizer8 = registerOrganizer("Орлов Олег", 8);
        Person organizer9 = registerOrganizer("Громов Глеб", 9);
        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application a7 = ownerService.submit(requestIn("В седьмое", 7)).application();
        Application a8 = ownerService.submit(requestIn("В восьмое", 8)).application();

        ServiceListResult r7 = serviceAt(BEFORE, organizer7.getId()).findAllForOrganizer(null, null);
        ServiceListResult r8 = serviceAt(BEFORE, organizer8.getId()).findAllForOrganizer(null, null);
        ServiceListResult r9 = serviceAt(BEFORE, organizer9.getId()).findAllForOrganizer(null, null);

        assertEquals(ServiceStatus.OK, r7.status());
        assertEquals(1, r7.applications().size());
        assertEquals(a7.getId(), r7.applications().get(0).getId());
        assertEquals("В седьмое", r7.applications().get(0).getTitle());
        assertEquals(7, r7.applications().get(0).getDirection().getId());
        assertEquals(owner.getId(), r7.applications().get(0).getOwner().getId());

        assertEquals(ServiceStatus.OK, r8.status());
        assertEquals(1, r8.applications().size());
        assertEquals(a8.getId(), r8.applications().get(0).getId());
        assertEquals(8, r8.applications().get(0).getDirection().getId());
    }

    @Test
    void test_moderation_otherDirectionIsNotFound() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person foreignOrganizer = registerOrganizer("Орлов Олег", 8);
        Person ownOrganizer = registerOrganizer("Сидоров Сидор", 7);
        Application created = serviceAt(BEFORE, owner.getId()).submit(requestIn("В седьмое", 7)).application();
        ApplicationService service = serviceAt(BEFORE, foreignOrganizer.getId());

        ServiceResult approve = service.approve(created.getId(), null);
        ServiceResult reject = service.reject(created.getId(), "Нет");
        ServiceResult revision = service.requestRevision(created.getId(), "Допишите");

        assertEquals(ServiceStatus.NOT_FOUND, approve.status());
        assertNull(approve.application());
        assertEquals(ServiceStatus.NOT_FOUND, reject.status());
        assertNull(reject.application());
        assertEquals(ServiceStatus.NOT_FOUND, revision.status());
        assertNull(revision.application());

        assertEquals(ApplicationStatus.SUBMITTED, created.getStatus());
        assertNull(created.getDecidedBy());
        assertNull(created.getModerationComment());
        assertNull(created.getDecidedAt());
    }

    @Test
    void test_expert_seesOnlyOwnDirection() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer7 = registerOrganizer("Сидоров Сидор", 7);
        Person organizer8 = registerOrganizer("Орлов Олег", 8);
        Person expert7 = registerExpert("Кузнецов Кузьма", 7);
        Person expert8 = registerExpert("Лебедев Лев", 8);
        ApplicationService ownerService = serviceAt(BEFORE, owner.getId());
        Application a7 = ownerService.submit(requestIn("В седьмое", 7)).application();
        Application a8 = ownerService.submit(requestIn("В восьмое", 8)).application();
        serviceAt(BEFORE, organizer7.getId()).approve(a7.getId(), null);
        serviceAt(BEFORE, organizer8.getId()).approve(a8.getId(), null);

        ServiceListResult list7 = serviceAt(BEFORE, expert7.getId()).findAllForExpert();
        ServiceListResult list8 = serviceAt(BEFORE, expert8.getId()).findAllForExpert();

        assertEquals(ServiceStatus.OK, list7.status());
        assertEquals(1, list7.applications().size());
        assertEquals(a7.getId(), list7.applications().get(0).getId());
        assertEquals("В седьмое", list7.applications().get(0).getTitle());
        assertEquals(ServiceStatus.OK, list8.status());
        assertEquals(1, list8.applications().size());
        assertEquals(a8.getId(), list8.applications().get(0).getId());

        ServiceResult own = serviceAt(BEFORE, expert7.getId()).getForExpert(a7.getId());
        assertEquals(ServiceStatus.OK, own.status());
        assertEquals(a7.getId(), own.application().getId());
        assertEquals(ApplicationStatus.APPROVED, own.application().getStatus());
    }

    @Test
    void test_transfer_waitsForAcceptanceInOtherDirection() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer7 = registerOrganizer("Сидоров Сидор", 7);
        Person organizer8 = registerOrganizer("Орлов Олег", 8);
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");

        ServiceResult result = serviceAt(BEFORE, organizer7.getId()).transfer(created.getId(), 8);

        assertEquals(ServiceStatus.OK, result.status());
        assertEquals(ApplicationStatus.TRANSFER_PENDING, result.application().getStatus());
        assertEquals(7, result.application().getDirection().getId());
        assertEquals(8, result.application().getTransferTarget().getId());

        // у прежнего организатора заявка видна, но решение по ней принять нельзя
        ApplicationService oldService = serviceAt(BEFORE, organizer7.getId());
        assertEquals(1, oldService.findAllForOrganizer(null, null).applications().size());
        assertEquals(ServiceStatus.INVALID_STATE, oldService.approve(created.getId(), null).status());

        // у нового она во входящих, но не в основном списке
        ApplicationService newService = serviceAt(BEFORE, organizer8.getId());
        assertEquals(0, newService.findAllForOrganizer(null, null).applications().size());
        assertEquals(1, newService.findIncomingTransfers().applications().size());
        assertEquals(ServiceStatus.NOT_FOUND, newService.approve(created.getId(), null).status());

        // после принятия заявка в новом направлении
        ServiceResult accepted = newService.acceptTransfer(created.getId());
        assertEquals(ServiceStatus.OK, accepted.status());
        assertEquals(ApplicationStatus.SUBMITTED, accepted.application().getStatus());
        assertEquals(8, accepted.application().getDirection().getId());
        assertNull(accepted.application().getTransferTarget());
        assertEquals(8, _appRepo.findById(created.getId()).get().getDirection().getId());

        assertEquals(1, newService.findAllForOrganizer(null, null).applications().size());
        assertEquals(0, newService.findIncomingTransfers().applications().size());
        assertEquals(0, oldService.findAllForOrganizer(null, null).applications().size());
        assertEquals(ServiceStatus.NOT_FOUND, oldService.approve(created.getId(), null).status());
        assertEquals(ServiceStatus.OK, newService.approve(created.getId(), null).status());
    }

    @Test
    void test_declineAndCancelTransfer_returnApplicationToSubmitted() {
        Person owner = registerPerson("Иванов Иван Иванович");
        Person organizer7 = registerOrganizer("Сидоров Сидор", 7);
        Person organizer8 = registerOrganizer("Орлов Олег", 8);
        Application created = create(serviceAt(BEFORE, owner.getId()), "Тема");
        ApplicationService service7 = serviceAt(BEFORE, organizer7.getId());
        ApplicationService service8 = serviceAt(BEFORE, organizer8.getId());

        // получатель отказывается
        service7.transfer(created.getId(), 8);
        ServiceResult declined = service8.declineTransfer(created.getId());
        assertEquals(ServiceStatus.OK, declined.status());
        assertEquals(ApplicationStatus.SUBMITTED, declined.application().getStatus());
        assertEquals(7, declined.application().getDirection().getId());
        assertNull(declined.application().getTransferTarget());

        // отправитель сам отменяет
        service7.transfer(created.getId(), 8);
        ServiceResult cancelled = service7.cancelTransfer(created.getId());
        assertEquals(ServiceStatus.OK, cancelled.status());
        assertEquals(ApplicationStatus.SUBMITTED, cancelled.application().getStatus());
    }

    // ---------------- Удаление ----------------

    @Test
    void test_delete() {
        Person participant = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Организатор");
        Application created = withdrawnApplication(participant);

        // заявка существует и отозвана до удаления
        assertEquals(ApplicationStatus.WITHDRAWN, _appRepo.findById(created.getId()).orElseThrow().getStatus());
        assertNotNull(created.getWithdrawnAt());
        assertEquals(1, _appRepo.findAll().size());

        ServiceStatus status = serviceAt(BEFORE, organizer.getId()).delete(created.getId());

        assertEquals(ServiceStatus.OK, status);
        assertTrue(_appRepo.findById(created.getId()).isEmpty());
        assertEquals(0, _appRepo.findAll().size());
        assertEquals(ServiceStatus.NOT_FOUND, serviceAt(BEFORE, organizer.getId()).delete(created.getId()));
    }

    @Test
    void test_delete_notWithdrawn() {
        Person participant = registerPerson("Иванов Иван Иванович");
        Person organizer = registerOrganizer("Организатор");
        Application created = create(serviceAt(BEFORE, participant.getId()), "Тема");

        assertEquals(ApplicationStatus.SUBMITTED, _appRepo.findById(created.getId()).orElseThrow().getStatus());
        assertNull(created.getWithdrawnAt());

        ServiceStatus status = serviceAt(BEFORE, organizer.getId()).delete(created.getId());

        assertEquals(ServiceStatus.INVALID_STATE, status);
        assertTrue(_appRepo.findById(created.getId()).isPresent());
        assertEquals(ApplicationStatus.SUBMITTED, _appRepo.findById(created.getId()).orElseThrow().getStatus());
        assertEquals("Тема", _appRepo.findById(created.getId()).orElseThrow().getTitle());
        assertEquals(1, _appRepo.findAll().size());
    }

    @Test
    void test_delete_otherDirection() {
        Person participant = registerPerson("Иванов Иван Иванович");
        Person otherOrganizer = registerOrganizer("Чужой организатор", 8);
        Application created = withdrawnApplication(participant);

        assertEquals(ApplicationStatus.WITHDRAWN, _appRepo.findById(created.getId()).orElseThrow().getStatus());
        assertEquals(7, created.getDirection().getId());

        ServiceStatus status = serviceAt(BEFORE, otherOrganizer.getId()).delete(created.getId());

        assertEquals(ServiceStatus.NOT_FOUND, status);
        assertTrue(_appRepo.findById(created.getId()).isPresent());
        assertEquals(ApplicationStatus.WITHDRAWN, _appRepo.findById(created.getId()).orElseThrow().getStatus());
        assertEquals(7, _appRepo.findById(created.getId()).orElseThrow().getDirection().getId());
        assertEquals(1, _appRepo.findAll().size());
    }

    @Test
    void test_delete_notOrganizer() {
        Person participant = registerPerson("Иванов Иван Иванович");
        Application created = withdrawnApplication(participant);

        assertEquals(ApplicationStatus.WITHDRAWN, _appRepo.findById(created.getId()).orElseThrow().getStatus());
        assertEquals(PersonRole.PARTICIPANT, participant.getRole());

        assertEquals(ServiceStatus.FORBIDDEN, serviceAt(BEFORE, participant.getId()).delete(created.getId()));
        assertEquals(ServiceStatus.UNAUTHORIZED, serviceAt(BEFORE, null).delete(created.getId()));
        assertTrue(_appRepo.findById(created.getId()).isPresent());
        assertEquals(ApplicationStatus.WITHDRAWN, _appRepo.findById(created.getId()).orElseThrow().getStatus());
        assertEquals(1, _appRepo.findAll().size());
    }
}
