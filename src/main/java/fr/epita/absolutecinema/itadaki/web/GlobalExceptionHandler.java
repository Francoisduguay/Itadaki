package fr.epita.absolutecinema.itadaki.web;

import fr.epita.absolutecinema.itadaki.ai.AiAnalysisException;
import fr.epita.absolutecinema.itadaki.service.InvalidDateRangeException;
import fr.epita.absolutecinema.itadaki.service.InvalidImageException;
import fr.epita.absolutecinema.itadaki.service.InvalidProfileException;
import fr.epita.absolutecinema.itadaki.service.MealNotFoundException;
import fr.epita.absolutecinema.itadaki.service.NotFoodException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Turns errors into RFC 9457 problem details. Spring's own exceptions
 * (validation, missing part, upload too large...) are handled by the parent class.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MealNotFoundException.class)
    ProblemDetail notFound(MealNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Meal not found", e.getMessage());
    }

    @ExceptionHandler(InvalidImageException.class)
    ProblemDetail invalidImage(InvalidImageException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid image", e.getMessage());
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    ProblemDetail invalidRange(InvalidDateRangeException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid date range", e.getMessage());
    }

    @ExceptionHandler(InvalidProfileException.class)
    ProblemDetail invalidProfile(InvalidProfileException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid profile", e.getMessage());
    }

    @ExceptionHandler(NotFoodException.class)
    ProblemDetail notFood(NotFoodException e) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "No food detected", e.getMessage());
        problem.setProperty("seen", e.getSeen());
        return problem;
    }

    @ExceptionHandler(AiAnalysisException.class)
    ProblemDetail aiFailure(AiAnalysisException e) {
        log.error("AI analysis failed", e);
        HttpStatus status = e.isTimeout() ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY;
        return problem(status, "AI analysis failed", e.getMessage());
    }

    /** Adds the invalid fields to the default "Invalid request content." problem. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail body = ex.getBody();
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        body.setDetail("Invalid request: " + errors.keySet());
        body.setProperty("errors", errors);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
