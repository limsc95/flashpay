package com.flashpay.orderapi.global.exception;

import java.util.stream.Collectors;

import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import lombok.extern.slf4j.Slf4j;

/**
 * 에러 응답은 ProblemDetail(RFC 9457) 형식에 code 필드를 붙여서 통일.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusinessException(BusinessException e) {
        // 품절 같은 정상적인 실패도 여기로 온다. 부하 상황에서 로그가 병목이 되지 않게 debug로 둔다
        log.debug("business exception: code={}, message={}", e.getErrorCode(), e.getMessage());
        return toProblemDetail(e.getErrorCode(), e.getMessage());
    }

    // @RequestBody 검증 실패 (@NotNull, @Positive 등)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleBodyValidation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return toProblemDetail(ErrorCode.INVALID_INPUT, detail);
    }

    // 헤더, 경로 변수 같은 파라미터에 붙인 검증 실패 (@NotBlank, @Size 등)
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleParameterValidation(HandlerMethodValidationException e) {
        String detail = e.getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return toProblemDetail(ErrorCode.INVALID_INPUT, detail);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingHeader(MissingRequestHeaderException e) {
        return toProblemDetail(ErrorCode.INVALID_INPUT, e.getHeaderName() + " 헤더가 필요합니다.");
    }

    // JSON 문법이 틀렸거나 숫자 자리에 문자가 온 경우
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleNotReadable(HttpMessageNotReadableException e) {
        return toProblemDetail(ErrorCode.INVALID_INPUT, "요청 본문을 읽을 수 없습니다.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return toProblemDetail(ErrorCode.INVALID_INPUT, e.getName() + " 값이 올바르지 않습니다.");
    }

    private ProblemDetail toProblemDetail(ErrorCode errorCode, String detail) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), detail);
        problemDetail.setTitle(errorCode.name());
        problemDetail.setProperty("code", errorCode.name());
        return problemDetail;
    }
}
