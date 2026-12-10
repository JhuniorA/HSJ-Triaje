package com.hospital.sanjose.controller;

import java.util.Map;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class AppErrorController implements ErrorController {
    @RequestMapping("/error")
    public ModelAndView handleError(
            HttpServletRequest request, HttpServletResponse response) {
        if (response.isCommitted()) {
            return new ModelAndView();
        }

        Object statusAttribute = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int statusCode = statusAttribute instanceof Number status
                ? status.intValue()
                : HttpStatus.INTERNAL_SERVER_ERROR.value();
        HttpStatus status = HttpStatus.resolve(statusCode);
        if (status == null || !status.isError()) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        String view = switch (status.value()) {
            case 403 -> "error/403";
            case 404 -> "error/404";
            default -> "error/generic";
        };
        ModelAndView modelAndView = new ModelAndView(view, Map.of("status", status.value()));
        modelAndView.setStatus(status);
        return modelAndView;
    }
}
