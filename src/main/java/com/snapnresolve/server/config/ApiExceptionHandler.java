package com.snapnresolve.server.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;

import com.snapnresolve.server.complaint.DuplicateComplaintException;

/**
 * Turns every error into the same simple JSON the app can show:
 * { "status": 409, "message": "An account with this email already exists." }
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatus(ResponseStatusException ex) {
        return body(ex.getStatusCode().value(), ex.getReason());
    }

    // a rule in SignupRequest / LoginRequest was broken (empty email, short password...)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .findFirst()
                .orElse("Please check the details you entered.");
        return body(400, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleBadJson(HttpMessageNotReadableException ex) {
        return body(400, "The request body is missing or is not valid JSON.");
    }

    // the database refused a row, e.g. two signups with the same email at the same moment
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(DataIntegrityViolationException ex) {
        return body(409, "This conflicts with data that already exists.");
    }

    // a photo bigger than the limit in application.properties (10 MB)
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleTooBig(MaxUploadSizeExceededException ex) {
        return body(413, "The photo is too big. The limit is 10 MB.");
    }

    // POST /api/photos was called without the "file" part
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, Object>> handleMissingFile(MissingServletRequestPartException ex) {
        return body(400, "Please choose a photo to upload.");
    }

    // the photo was not sent as form-data (for example, sent as JSON)
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleWrongType(HttpMediaTypeNotSupportedException ex) {
        return body(415, "Send the photo as form-data with the field name 'file'.");
    }

    // the same problem is already open in this building: tell the app which complaint it is
    @ExceptionHandler(DuplicateComplaintException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicate(DuplicateComplaintException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", 409);
        body.put("message", ex.getMessage());
        body.put("duplicate_id", ex.getDuplicateId());
        body.put("similarity", ex.getSimilarity());
        return ResponseEntity.status(409).body(body);
    }

    private ResponseEntity<Map<String, Object>> body(int status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
