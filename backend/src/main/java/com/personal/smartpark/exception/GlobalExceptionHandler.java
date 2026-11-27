package com.personal.smartpark.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.personal.smartpark.DTO.ApiError;

/**
 * One error shape for everything: {timestamp,status,error,code,message,path,fieldErrors?}.
 * Never includes stack traces, SQL, constraint names or secrets.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Constraint name -> safe client error. Checked in order; the first match wins. */
    private static final Map<String, String[]> CONSTRAINTS = new LinkedHashMap<>();
    static {
        CONSTRAINTS.put("uq_session_active_vehicle", new String[] {"VEHICLE_ALREADY_PARKED", "This vehicle is already parked inside"});
        CONSTRAINTS.put("uq_session_active_slot", new String[] {"SLOT_UNAVAILABLE", "That slot was just taken. Please try again."});
        CONSTRAINTS.put("uq_payment_session", new String[] {"ALREADY_EXITED", "This vehicle's exit has already been processed"});
        CONSTRAINTS.put("uq_vehicles_plate", new String[] {"PLATE_ALREADY_REGISTERED", "This plate number is already registered"});
        CONSTRAINTS.put("uq_slots_code", new String[] {"SLOT_CODE_TAKEN", "A slot with this code already exists"});
        CONSTRAINTS.put("uq_users_email", new String[] {"EMAIL_ALREADY_REGISTERED", "This email is already registered"});
        CONSTRAINTS.put("uq_reg_one_pending_per_user", new String[] {"EMAIL_ALREADY_REGISTERED", "This email is already registered"});
        CONSTRAINTS.put("uq_queue_waiting_vehicle", new String[] {"VEHICLE_ALREADY_WAITING", "This vehicle is already on the waiting list"});
        CONSTRAINTS.put("ck_users_phone_immutable", new String[] {"PHONE_IMMUTABLE", "A phone number cannot be changed after registration"});
        CONSTRAINTS.put("ck_vehicles_identity_immutable", new String[] {"VEHICLE_IDENTITY_IMMUTABLE", "A registered vehicle's plate, owner and phone cannot be changed"});
        CONSTRAINTS.put("ck_vehicles_registered_owner", new String[] {"VEHICLE_NOT_REGISTERED", "Only vehicles registered by a customer are allowed"});
        CONSTRAINTS.put("uq_operator_employee_id", new String[] {"EMPLOYEE_ID_ALREADY_REGISTERED", "This employee ID is already registered"});
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApi(ApiException ex, WebRequest request) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), ex.getFieldErrors(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have permission to perform this action", null, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleIntegrity(DataIntegrityViolationException ex, WebRequest request) {
        String detail = String.valueOf(rootMessage(ex));
        for (Map.Entry<String, String[]> e : CONSTRAINTS.entrySet()) {
            if (detail.contains(e.getKey())) {
                return build(HttpStatus.CONFLICT, e.getValue()[0], e.getValue()[1], null, request);
            }
        }
        log.warn("Data integrity violation: {}", ex.getClass().getSimpleName());
        return build(HttpStatus.CONFLICT, "DATA_CONFLICT", "The request conflicts with existing data", null, request);
    }

    /** Lock wait timeout / deadlock between two gates: safe to retry. */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Object> handleLock(PessimisticLockingFailureException ex, WebRequest request) {
        log.warn("Lock conflict: {}", ex.getClass().getSimpleName());
        return build(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "Another operation was in progress. Please try again.",
                null, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unhandled exception", ex); // server log only; the client gets a generic message
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred", null, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        ex.getBindingResult().getGlobalErrors()
                .forEach(ge -> fields.putIfAbsent(ge.getObjectName(), ge.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "One or more fields are invalid", fields, request);
    }

    /** Covers malformed JSON, bad parameter types, 404/405/415 etc. with safe, generic messages. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status;
        try {
            status = HttpStatus.valueOf(statusCode.value());
        } catch (IllegalArgumentException unknownStatus) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String message = switch (status) {
            case BAD_REQUEST -> "The request is malformed or has invalid parameters";
            case NOT_FOUND -> "Resource not found";
            case METHOD_NOT_ALLOWED -> "HTTP method not supported for this endpoint";
            case UNSUPPORTED_MEDIA_TYPE -> "Unsupported content type";
            case NOT_ACCEPTABLE -> "Not acceptable";
            default -> "The request could not be processed";
        };
        return build(status, status.name(), message, null, request);
    }

    private ResponseEntity<Object> build(HttpStatus status, String code, String message,
            Map<String, String> fieldErrors, WebRequest request) {
        String path = request.getDescription(false).replaceFirst("^uri=", "");
        ApiError error = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), code, message, path,
                fieldErrors);
        return ResponseEntity.status(status).body(error);
    }

    private static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage();
    }
}
