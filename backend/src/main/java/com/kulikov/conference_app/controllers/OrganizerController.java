package com.kulikov.conference_app.controllers;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;

import com.kulikov.conference_app.model.application.Application;
import com.kulikov.conference_app.dto.response.ApplicationResponse;
import com.kulikov.conference_app.model.application.ApplicationStatus;
import com.kulikov.conference_app.dto.request.ModerationRequest;
import com.kulikov.conference_app.dto.request.TransferRequest;
import com.kulikov.conference_app.services.ApplicationService;
import com.kulikov.conference_app.services.ServiceListResult;
import com.kulikov.conference_app.services.ServiceResult;

import jakarta.validation.Valid;

/**
 * HTTP слой для организатора
 */
@RestController
@RequestMapping("/organizer/applications")
public class OrganizerController {

    private final ApplicationService _applicationService;

    public OrganizerController(ApplicationService applicationService) {
        this._applicationService = applicationService;
    }

    /**
     * Возвращает все заявки (с фильтром по статусу)
     *
     * @param status - фильтр по статусу (SUBMITTED, WITHDRAWN, APPROVED, REJECTED,
     *               REVISION_REQUESTED) или null
     * @return 200 со списком заявок
     */
    @GetMapping
    ResponseEntity<List<ApplicationResponse>> getApplications(@RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) Boolean edited) {
        return toListResponse(_applicationService.findAllForOrganizer(status, edited));
    }

    /**
     * Возвращает заявки, которые передали в направление организатора из других направлений
     *
     * @return 200 со списком; 401 / 403
     */
    @GetMapping("/incoming")
    ResponseEntity<List<ApplicationResponse>> getIncoming() {
        return toListResponse(_applicationService.findIncomingTransfers());
    }

    /**
     * Утверждает заявку
     *
     * @param id - идентификатор заявки
     * @return 200 с утверждённой заявкой; 404 если такой заявки нет; 409 если по
     *         заявке
     *         уже нельзя принять решение; 401 если запрос не идентифицирован;
     *         403 если пользователь не организатор
     */
    @PatchMapping("/{id}/approve")
    ResponseEntity<ApplicationResponse> approve(@PathVariable String id) {
        return toResponse(_applicationService.approve(id, null));
    }

    /**
     * Отклоняет заявку
     *
     * @param id      - идентификатор заявки
     * @param request - комментарий организатора
     * @return 200 с отклонённой заявкой; 400 если нет комментария; 404 если такой
     *         заявки нет;
     *         409 если по заявке уже нельзя принять решение; 401 если запрос не
     *         идентифицирован;
     *         403 если пользователь не организатор
     */
    @PatchMapping("/{id}/reject")
    ResponseEntity<ApplicationResponse> reject(@PathVariable String id,
            @Valid @RequestBody ModerationRequest request) {
        return toResponse(_applicationService.reject(id, request.comment()));
    }

    /**
     * Отправляет заявку на доработку
     *
     * @param id      - идентификатор заявки
     * @param request - комментарий организатора, что нужно исправить
     * @return 200 с заявкой на доработке; 400 если нет комментария; 404 если такой
     *         заявки нет;
     *         409 если по заявке уже нельзя принять решение; 401 если запрос не
     *         идентифицирован;
     *         403 если пользователь не организатор
     */
    @PatchMapping("/{id}/request-revision")
    ResponseEntity<ApplicationResponse> requestRevision(@PathVariable String id,
            @Valid @RequestBody ModerationRequest request) {
        return toResponse(_applicationService.requestRevision(id, request.comment()));
    }

    /**
     * Переводит заявку в другое направление
     *
     * @param id      - идентификатор заявки
     * @param request - номер направления, в которое переводим
     * @return 200 с заявкой; 400 если направления нет; 404 если заявки нет или она
     *         не из вашего направления; 409 если заявку нельзя перевести или у
     *         автора уже 2 заявки в новом направлении; 401 / 403
     */
    @PatchMapping("/{id}/transfer")
    ResponseEntity<ApplicationResponse> transfer(@PathVariable String id,
            @Valid @RequestBody TransferRequest request) {
        return toResponse(_applicationService.transfer(id, request.directionId()));
    }

    /**
     * Принимает заявку, переданную из другого направления
     *
     * @return 200 с заявкой; 404 если заявка не передана вам; 409 если у автора уже
     *         2 заявки в вашем направлении; 401 / 403
     */
    @PatchMapping("/{id}/accept-transfer")
    ResponseEntity<ApplicationResponse> acceptTransfer(@PathVariable String id) {
        return toResponse(_applicationService.acceptTransfer(id));
    }

    /**
     * Отклоняет передачу, заявка возвращается в прежнее направление
     *
     * @return 200 с заявкой; 404 если заявка не передана вам; 401 / 403
     */
    @PatchMapping("/{id}/decline-transfer")
    ResponseEntity<ApplicationResponse> declineTransfer(@PathVariable String id) {
        return toResponse(_applicationService.declineTransfer(id));
    }

    /**
     * Отменяет передачу заявки своего направления
     *
     * @return 200 с заявкой; 404 если заявки нет в вашем направлении; 409 если
     *         заявка не передаётся; 401 / 403
     */
    @PatchMapping("/{id}/cancel-transfer")
    ResponseEntity<ApplicationResponse> cancelTransfer(@PathVariable String id) {
        return toResponse(_applicationService.cancelTransfer(id));
    }

    /**
     * Удаляет отозванную заявку своего направления
     *
     * @param id - идентификатор заявки
     * @return 204 если удалена; 404 если заявки нет или она не из нужного
     *         направления; 409 если заявка не отозвана; 401 / 403
     */
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable String id) {
        HttpStatus httpStatus;
        switch (_applicationService.delete(id)) {
            case OK:
                httpStatus = HttpStatus.NO_CONTENT;
                break;
            case NOT_FOUND:
                httpStatus = HttpStatus.NOT_FOUND;
                break;
            case INVALID_STATE:
                httpStatus = HttpStatus.CONFLICT;
                break;
            case UNAUTHORIZED:
                httpStatus = HttpStatus.UNAUTHORIZED;
                break;
            case FORBIDDEN:
                httpStatus = HttpStatus.FORBIDDEN;
                break;
            default:
                httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        return new ResponseEntity<>(httpStatus);
    }

    /**
     * Переводит ServiceStatus в HTTP ответ
     *
     * @param result - результат операции сервиса
     * @return HTTP ответ
     */
    private ResponseEntity<ApplicationResponse> toResponse(ServiceResult result) {
        HttpStatus httpStatus;
        switch (result.status()) {
            case OK:
                httpStatus = HttpStatus.OK;
                break;
            case NOT_FOUND:
                httpStatus = HttpStatus.NOT_FOUND;
                break;
            case INVALID_STATE:
                httpStatus = HttpStatus.CONFLICT;
                break;
            case UNAUTHORIZED:
                httpStatus = HttpStatus.UNAUTHORIZED;
                break;
            case FORBIDDEN:
                httpStatus = HttpStatus.FORBIDDEN;
                break;
            case INVALID_DIRECTION:
                httpStatus = HttpStatus.BAD_REQUEST;
                break;
            case LIMIT_EXCEEDED:
                httpStatus = HttpStatus.CONFLICT;
                break;
            default:
                httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        ApplicationResponse body = result.application() == null
                ? null
                : ApplicationResponse.from(result.application());
        return new ResponseEntity<>(body, httpStatus);
    }

    private ResponseEntity<List<ApplicationResponse>> toListResponse(ServiceListResult result) {
        HttpStatus httpStatus;
        switch (result.status()) {
            case OK:
                httpStatus = HttpStatus.OK;
                break;
            case UNAUTHORIZED:
                httpStatus = HttpStatus.UNAUTHORIZED;
                break;
            case FORBIDDEN:
                httpStatus = HttpStatus.FORBIDDEN;
                break;
            default:
                httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        List<ApplicationResponse> body = null;
        if (result.applications() != null) {
            body = new ArrayList<>();
            for (Application application : result.applications()) {
                body.add(ApplicationResponse.from(application));
            }
        }
        return new ResponseEntity<>(body, httpStatus);
    }
}
