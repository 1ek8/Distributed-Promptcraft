    package com.promptcraft.common.error;

    import com.promptcraft.common.error.exceptions.BadRequestException;
    import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
    import io.jsonwebtoken.JwtException;
    import lombok.extern.slf4j.Slf4j;
    import org.springframework.http.HttpStatus;
    import org.springframework.http.ResponseEntity;
    import org.springframework.security.core.Authentication;
    import org.springframework.security.core.AuthenticationException;
    import org.springframework.security.access.AccessDeniedException;
    import org.springframework.security.core.userdetails.UsernameNotFoundException;
    import org.springframework.web.bind.MethodArgumentNotValidException;
    import org.springframework.web.server.ResponseStatusException;
    import org.springframework.web.bind.annotation.ExceptionHandler;
    import org.springframework.web.bind.annotation.RestControllerAdvice;

    import java.util.List;

    @Slf4j
    @RestControllerAdvice
    public class GlobalExceptionHandler {

        @ExceptionHandler(ResourceNotFoundException.class)
        public ResponseEntity<ApiResponse> handleResourceNotFound(ResourceNotFoundException exception) {
            ApiError apiError = new ApiError(HttpStatus.NOT_FOUND, exception.getResourceName()+" with id: "+exception.getResourceId() + "  not found.");
            log.error(apiError.toString());

            return buildErrorResponseEntity(apiError);
        }

        @ExceptionHandler(BadRequestException.class)
        public ResponseEntity<ApiResponse> handleBadRequest(BadRequestException exception) {
            ApiError apiError = new ApiError(HttpStatus.BAD_REQUEST, exception.getMessage());
            log.error(apiError.toString(), exception);

            return buildErrorResponseEntity(apiError);
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ApiResponse> handleInputValidationError(MethodArgumentNotValidException ex) {

            List<ApiFieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                    .map(error ->  new ApiFieldError(error.getField(), error.getDefaultMessage()))
                    .toList();

            ApiError apiError = new ApiError(HttpStatus.BAD_REQUEST, "Input validation failed", errors);
            log.error(apiError.toString(), ex);

            return buildErrorResponseEntity(apiError);
        }

        @ExceptionHandler(Exception.class)
        public ResponseEntity<ApiResponse> handleInternalServerError(Exception exception) {
            ApiError apiError = new ApiError(HttpStatus.INTERNAL_SERVER_ERROR, exception.getMessage());
            log.error(apiError.toString(), exception);

            return buildErrorResponseEntity(apiError);
        }

        @ExceptionHandler(JwtException.class)
        public ResponseEntity<ApiError> handleJwtException(JwtException ex) {
            ApiError apiError = new ApiError(HttpStatus.UNAUTHORIZED, "Invalid JWT token: " + ex.getMessage());
            log.error(apiError.toString(), ex);
            return ResponseEntity.status(apiError.status()).body(apiError);
        }

        @ExceptionHandler(UsernameNotFoundException.class)
        public ResponseEntity<ApiError> handleUsernameNotFoundException(UsernameNotFoundException ex) {
            ApiError apiError = new ApiError(HttpStatus.NOT_FOUND, "Username not found: " + ex.getMessage());
            log.error(apiError.toString(), ex);
            return ResponseEntity.status(apiError.status()).body(apiError);
        }

        @ExceptionHandler(AuthenticationException.class)
        public ResponseEntity<ApiError> handleAuthenticatioException(AuthenticationException ex) {
            ApiError apiError = new ApiError(HttpStatus.UNAUTHORIZED, "Authentication failed: " + ex.getMessage());
            log.error(apiError.toString(), ex);
            return ResponseEntity.status(apiError.status()).body(apiError);
        }

        @ExceptionHandler(ResponseStatusException.class)
        public ResponseEntity<ApiResponse> handleResponseStatus(ResponseStatusException ex) {
            ApiError apiError = new ApiError(HttpStatus.valueOf(ex.getStatusCode().value()), ex.getReason());
            log.error(apiError.toString());

            return buildErrorResponseEntity(apiError);
        }

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
            ApiError apiError = new ApiError(HttpStatus.FORBIDDEN, ex.getMessage());
            log.error(apiError.toString(), ex);
            return ResponseEntity.status(apiError.status()).body(apiError);
        }

        private ResponseEntity<ApiResponse> buildErrorResponseEntity(ApiError apiError) {
            return new ResponseEntity<>(new ApiResponse<>(apiError), apiError.status());
        }

    }
