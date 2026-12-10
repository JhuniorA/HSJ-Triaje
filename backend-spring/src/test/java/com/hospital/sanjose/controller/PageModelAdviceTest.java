package com.hospital.sanjose.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.security.web.csrf.CsrfToken;

class PageModelAdviceTest {
    @Test
    void resolvesFormCsrfBeforeRenderingAndNormalizesContextPath() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/app");
        request.setRequestURI("/app/registro");
        AtomicBoolean tokenResolved = new AtomicBoolean();
        request.setAttribute(CsrfToken.class.getName(), new CsrfToken() {
            @Override
            public String getHeaderName() {
                return "X-CSRF-TOKEN";
            }

            @Override
            public String getParameterName() {
                return "_csrf";
            }

            @Override
            public String getToken() {
                tokenResolved.set(true);
                return "token";
            }
        });
        ExtendedModelMap model = new ExtendedModelMap();

        new PageModelAdvice().addCurrentUser(null, request, model);

        assertTrue(tokenResolved.get());
        assertEquals("/registro", model.get("requestUri"));
    }
}
