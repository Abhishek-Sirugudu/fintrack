package com.fintrack.apiservice.common.exception;

import com.fintrack.apiservice.common.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    @Test
    void missingRequestParameterReturnsConsistentBadRequestResponse() {
        MissingServletRequestParameterException exception =
                new MissingServletRequestParameterException("version", "Long");

        ResponseEntity<ErrorResponse> response =
                exceptionHandler.handleMissingRequestParameter(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getMessage()).isEqualTo("Missing request parameter");
        assertThat(response.getBody().getErrors())
                .containsExactlyEntriesOf(
                        java.util.Map.of("version", "Parameter is required")
                );
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    void dataIntegrityViolationReturnsConflictWithoutLeakingDetails() {
        DataIntegrityViolationException exception = new DataIntegrityViolationException(
                "could not execute statement; SQL [insert into fintrack_user]; constraint [uq_fintrack_user_email_lower]"
        );

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleDataIntegrityViolation(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("A data integrity conflict occurred");
        assertThat(response.getBody().getMessage()).doesNotContain("SQL", "fintrack_user", "uq_fintrack_user");
    }

    @Test
    void maxUploadSizeExceededReturnsPayloadTooLarge() {
        MaxUploadSizeExceededException exception = new MaxUploadSizeExceededException(10_485_760L);

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleMaxUploadSizeExceeded(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(413);
        assertThat(response.getBody().getMessage()).isEqualTo("Uploaded file exceeds the maximum allowed size");
    }

    @Test
    void unexpectedExceptionReturnsInternalServerErrorWithoutLeakingDetails() {
        RuntimeException exception = new RuntimeException("NullPointerException in secret internal query");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleUnexpectedException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(500);
        assertThat(response.getBody().getMessage()).isEqualTo("An unexpected error occurred");
        assertThat(response.getBody().getMessage()).doesNotContain("secret", "query");
    }
}