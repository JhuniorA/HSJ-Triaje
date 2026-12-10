package com.hospital.sanjose.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.dto.ApiError;

@ControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({BindException.class, ConstraintViolationException.class,
            HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            TypeMismatchException.class})
    public Object handleInvalidRequest(
            Exception exception, HttpServletRequest request, HttpServletResponse response) {
        return respond(request, response, HttpStatus.BAD_REQUEST,
                "Los datos enviados no son válidos.");
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public Object handleNotFound(HttpServletRequest request, HttpServletResponse response) {
        return respond(request, response, HttpStatus.NOT_FOUND,
                "No se encontró el recurso solicitado.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Object handleUnsupportedMethod(
            HttpServletRequest request, HttpServletResponse response) {
        return respond(request, response, HttpStatus.METHOD_NOT_ALLOWED,
                "El método HTTP no está permitido para este recurso.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public Object handleAccessDenied(HttpServletRequest request, HttpServletResponse response) {
        return respond(request, response, HttpStatus.FORBIDDEN,
                "No tienes permisos para esta operación.");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public Object handleStatusException(
            ResponseStatusException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        String message = exception.getReason() == null
                ? "La solicitud no se pudo completar."
                : exception.getReason();
        return respond(request, response, status, message);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public Object handleConflict(HttpServletRequest request, HttpServletResponse response) {
        return respond(request, response, HttpStatus.CONFLICT,
                "La operación entra en conflicto con datos existentes.");
    }

    @ExceptionHandler(RestClientException.class)
    public Object handleExternalServiceFailure(
            RestClientException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        LOGGER.warn("Fallo de comunicación con un servicio externo.", exception);
        return respond(request, response, HttpStatus.SERVICE_UNAVAILABLE,
                "Un servicio externo no está disponible temporalmente.");
    }

    @ExceptionHandler(Exception.class)
    public Object handleUnexpectedFailure(
            Exception exception, HttpServletRequest request, HttpServletResponse response) {
        LOGGER.error("Error no controlado al procesar la solicitud.", exception);
        return respond(request, response, HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrió un error interno. Inténtalo más tarde.");
    }

    private static Object respond(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String message) {
        if (response.isCommitted()) {
            return new ModelAndView();
        }
        if (isApiRequest(request)) {
            return ResponseEntity.status(status).body(new ApiError(message));
        }

        String view = switch (status.value()) {
            case 403 -> "error/403";
            case 404 -> "error/404";
            default -> "error/generic";
        };
        ModelAndView modelAndView = new ModelAndView(view);
        modelAndView.addObject("status", status.value());
        modelAndView.setStatus(status);
        return modelAndView;
    }

    private static boolean isApiRequest(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = requestUri.startsWith(contextPath)
                ? requestUri.substring(contextPath.length())
                : requestUri;
        return path.startsWith("/api/")
                || path.equals("/admin/sqlgpt/consultar")
                || path.equals("/sqlgpt/consultar");
    }
}
