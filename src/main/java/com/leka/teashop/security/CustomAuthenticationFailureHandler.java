package com.leka.teashop.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Sends the user back to the login page with a reason: not verified yet, banned, or bad credentials.
 */
@Component
public class CustomAuthenticationFailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String reason;
        if (exception instanceof DisabledException) {
            reason = "userInactive";
        } else if (exception instanceof LockedException) {
            reason = "userBanned";
        } else {
            reason = "badCredentials";
        }
        response.sendRedirect(request.getContextPath() + "/login?" + reason);
    }
}
