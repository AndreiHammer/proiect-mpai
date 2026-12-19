package com.csie.proiectmpai.presentation.advice;

import com.csie.proiectmpai.exception.DuplicateResourceException;
import com.csie.proiectmpai.service.state.InvalidOrderStateTransitionException;
import com.csie.proiectmpai.utils.Constants;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice(basePackages = "com.csie.proiectmpai.presentation.controller")
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    public ModelAndView handleNotFound(EntityNotFoundException ex) {
        log.warn("Resource not found: {}", ex.getMessage());
        return buildErrorView(HttpStatus.NOT_FOUND, "Resource Not Found", ex.getMessage());
    }

    @ExceptionHandler({
            IllegalArgumentException.class,
            IllegalStateException.class,
            InvalidOrderStateTransitionException.class
    })
    public ModelAndView handleBadRequest(RuntimeException ex) {
        log.warn("Invalid request: {}", ex.getMessage());
        return buildErrorView(HttpStatus.BAD_REQUEST, "Invalid Operation", ex.getMessage());
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ModelAndView handleDuplicateResource(DuplicateResourceException ex) {
        log.warn("Duplicate resource conflict: {}", ex.getMessage());
        return buildErrorView(HttpStatus.CONFLICT, "Duplicate Resource", ex.getMessage());
    }

    @ExceptionHandler({
            ObjectOptimisticLockingFailureException.class,
            OptimisticLockException.class
    })
    public ModelAndView handleOptimisticLock(RuntimeException ex) {
        log.warn("Optimistic locking conflict: {}", ex.getMessage());
        return buildErrorView(
                HttpStatus.CONFLICT,
                "Concurrent Modification",
                "Stock or product data was updated concurrently. Please refresh and try again.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleAccessDenied(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        return buildErrorView(HttpStatus.FORBIDDEN, "Access Denied", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleUnexpected(Exception ex) {
        log.error("Unexpected error in MVC controller", ex);
        return buildErrorView(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unexpected Error",
                "Something went wrong while processing your request.");
    }

    private ModelAndView buildErrorView(HttpStatus status, String title, String message) {
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ERROR, status);
        modelAndView.addObject("statusCode", status.value());
        modelAndView.addObject("errorTitle", title);
        modelAndView.addObject("errorMessage", message);
        return modelAndView;
    }
}
