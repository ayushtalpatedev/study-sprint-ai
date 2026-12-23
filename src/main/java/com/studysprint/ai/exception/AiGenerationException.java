package com.studysprint.ai.exception;

import org.springframework.http.HttpStatus;

public class AiGenerationException extends AppException {
    public AiGenerationException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }

    public AiGenerationException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }
}
