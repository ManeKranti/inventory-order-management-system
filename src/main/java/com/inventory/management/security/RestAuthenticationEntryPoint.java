package com.inventory.management.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Answers with a JSON 401 when an API request has no valid username and password.
 * (The web pages redirect to the login page instead.)
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        response.setHeader("WWW-Authenticate", "Basic realm=\"Inventory API\"");
        ApiErrorWriter.write(response, HttpStatus.UNAUTHORIZED,
                "Authentication is required. Send a valid username and password (HTTP Basic).",
                request.getRequestURI());
    }
}