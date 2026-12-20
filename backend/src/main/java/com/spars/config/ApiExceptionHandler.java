package com.spars.config;

import com.spars.exception.BadRequestException;
import com.spars.exception.ConflictException;
import com.spars.exception.ResourceNotFoundException;
import com.spars.exception.UnauthorizedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

  @ExceptionHandler({ResourceNotFoundException.class, org.springframework.web.servlet.resource.NoResourceFoundException.class})
  public ResponseEntity<Map<String, Object>> notFound(Exception e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.NOT_FOUND.value());
    body.put("error", e.getMessage() != null ? e.getMessage() : "Resource not found");
    body.put("message", e.getMessage() != null ? e.getMessage() : "Resource not found");
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
  }

  @ExceptionHandler(ConflictException.class)
  public ResponseEntity<Map<String, Object>> conflict(ConflictException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.CONFLICT.value());
    body.put("error", e.getMessage());
    body.put("message", e.getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
  }

  @ExceptionHandler(UnauthorizedException.class)
  public ResponseEntity<Map<String, Object>> unauthorized(UnauthorizedException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.UNAUTHORIZED.value());
    body.put("error", e.getMessage());
    body.put("message", e.getMessage());
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(body);
  }

  @ExceptionHandler(BadRequestException.class)
  public ResponseEntity<Map<String, Object>> badRequestCustom(BadRequestException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.BAD_REQUEST.value());
    body.put("error", e.getMessage());
    body.put("message", e.getMessage());
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException e) {
    // If message contains "not found", return 404 to ensure unknown student ID returns 404
    if (e.getMessage() != null && e.getMessage().toLowerCase().contains("not found")) {
      Map<String, Object> body = new HashMap<>();
      body.put("status", HttpStatus.NOT_FOUND.value());
      body.put("error", e.getMessage());
      body.put("message", e.getMessage());
      return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.BAD_REQUEST.value());
    body.put("error", e.getMessage());
    body.put("message", e.getMessage());
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException e) {
    Map<String, String> fieldErrors = new HashMap<>();
    for (FieldError fe : e.getBindingResult().getFieldErrors()) {
      fieldErrors.put(fe.getField(), fe.getDefaultMessage());
    }
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.BAD_REQUEST.value());
    body.put("error", "Validation failed");
    body.put("message", "Validation failed for one or more fields");
    body.put("details", fieldErrors);
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
  public ResponseEntity<Map<String, Object>> notReadable(org.springframework.http.converter.HttpMessageNotReadableException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.BAD_REQUEST.value());
    body.put("error", "Malformed or unreadable JSON payload in request");
    body.put("message", "Request payload is invalid or unreadable");
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler({com.spars.exception.ForbiddenException.class, org.springframework.security.access.AccessDeniedException.class})
  public ResponseEntity<Map<String, Object>> forbidden(Exception e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.FORBIDDEN.value());
    body.put("error", e.getMessage() != null ? e.getMessage() : "Access denied");
    body.put("message", e.getMessage() != null ? e.getMessage() : "Access denied");
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
  }

  @ExceptionHandler(org.springframework.dao.DataAccessException.class)
  public ResponseEntity<Map<String, Object>> databaseUnavailable(org.springframework.dao.DataAccessException e) {
    org.slf4j.LoggerFactory.getLogger(ApiExceptionHandler.class)
            .error("Database connectivity or operational error: {}", e.getMessage());
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
    body.put("error", "Database service temporarily unavailable. Please retry shortly.");
    body.put("message", "Database service temporarily unavailable. Please retry shortly.");
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
  }

  @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
  public ResponseEntity<Map<String, Object>> typeMismatch(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.BAD_REQUEST.value());
    String paramName = e.getName() != null ? e.getName() : "parameter";
    body.put("error", "Invalid parameter: " + paramName);
    body.put("message", "Invalid parameter value for '" + paramName + "': " + e.getValue());
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(jakarta.validation.ConstraintViolationException.class)
  public ResponseEntity<Map<String, Object>> constraintViolation(jakarta.validation.ConstraintViolationException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.BAD_REQUEST.value());
    body.put("error", "Constraint violation");
    body.put("message", e.getMessage() != null ? e.getMessage() : "Validation constraint failed");
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class)
  public ResponseEntity<Map<String, Object>> missingParam(org.springframework.web.bind.MissingServletRequestParameterException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.BAD_REQUEST.value());
    body.put("error", "Missing required parameter: " + e.getParameterName());
    body.put("message", "Required request parameter '" + e.getParameterName() + "' is not present");
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> methodNotSupported(org.springframework.web.HttpRequestMethodNotSupportedException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.METHOD_NOT_ALLOWED.value());
    body.put("error", "Method Not Allowed");
    body.put("message", "Request method '" + e.getMethod() + "' is not supported for this endpoint");
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(body);
  }

  @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> mediaTypeNotSupported(org.springframework.web.HttpMediaTypeNotSupportedException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.UNSUPPORTED_MEDIA_TYPE.value());
    body.put("error", "Unsupported Media Type");
    body.put("message", "Content-Type is not supported: " + e.getContentType());
    return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(body);
  }

  @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
  public ResponseEntity<Map<String, Object>> maxUploadSize(org.springframework.web.multipart.MaxUploadSizeExceededException e) {
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.PAYLOAD_TOO_LARGE.value());
    body.put("error", "Payload Too Large");
    body.put("message", "Uploaded file exceeds maximum allowed upload size");
    return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(body);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, Object>> generalException(Exception e) {
    org.slf4j.LoggerFactory.getLogger(ApiExceptionHandler.class)
            .error("Unhandled internal server error: {}", e.getMessage(), e);
    Map<String, Object> body = new HashMap<>();
    body.put("status", HttpStatus.INTERNAL_SERVER_ERROR.value());
    body.put("error", "An internal server error occurred. Please contact the administrator.");
    body.put("message", "An internal server error occurred. Please contact the administrator.");
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
  }
}
