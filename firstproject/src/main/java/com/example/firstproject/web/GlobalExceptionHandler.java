package com.example.firstproject.web;

import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.time.Instant;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @Value
    static class ErrorBody {
        String message;
        String code;
        long timestamp;
    }

    private ResponseEntity<ErrorBody> body(HttpStatus status, String message,String code) {
        return ResponseEntity.status(status)
                .body(new ErrorBody(message, code, Instant.now().toEpochMilli()));
    }

    // 입력(JSON) 파싱 실패
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorBody> handleBadJson(HttpMessageNotReadableException e) {
        log.warn("Bad JSON", e);
        return body(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다.", "BAD_JSON");
    }

    // @Valid DTO 검증 실패
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorBody> handleValidation(MethodArgumentNotValidException e) {
        FieldError fe = e.getBindingResult().getFieldError();
        String msg = (fe != null && fe.getDefaultMessage() != null)
                ? fe.getDefaultMessage()
                : "입력값을 확인하세요.";
        return body(HttpStatus.BAD_REQUEST, msg, "VALIDATION_ERROR");
    }

    // 비즈니스 입력 오류
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorBody> handleIllegalArg(IllegalArgumentException e){
        return body(HttpStatus.BAD_REQUEST, e.getMessage(), "BAD_REQUEST");
    }

    // 중복 / UNIQUE 위반
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorBody> handleConflict(DataIntegrityViolationException e){
        log.warn("Data integrity violation", e);
        return body(HttpStatus.CONFLICT, "이미 존재하거나 저장할 수 없습니다.", "CONFLICT");
    }

    // 존재하지 않을 때
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> handleEtc(Exception e){
        log.error("Unhandled exception", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "알 수 없는 오류가 발생했습니다.", "INTERNAL_ERROR");
    }

    // 그 외
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorBody> handleNotFound(NotFoundException e){
        return body(HttpStatus.NOT_FOUND, e.getMessage(), "NOT_FOUND");
    }


}
