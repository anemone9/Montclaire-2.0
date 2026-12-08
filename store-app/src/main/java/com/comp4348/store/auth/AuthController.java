package com.comp4348.store.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

// Owner: Member A
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContexts;
    private final SessionAuthenticationStrategy sessionStrategy;

    public AuthController(AuthService authService, AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContexts, SessionAuthenticationStrategy sessionStrategy) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.securityContexts = securityContexts;
        this.sessionStrategy = sessionStrategy;
    }

    public record LoginRequest(@NotBlank @Size(max = 255) String username,
                               @NotBlank @Size(max = 256) String password) {
    }

    public record UserResponse(Long id, String username, String email, String fullName) {
        static UserResponse from(AppUser user) {
            return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName());
        }
    }

    public record CsrfResponse(String token, String headerName) { }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) { return new CsrfResponse(token.getToken(), token.getHeaderName()); }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest credentials,
                              HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(credentials.username(), credentials.password()));
        sessionStrategy.onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContexts.saveContext(context, request, response);
        return UserResponse.from(authService.currentUser(authentication));
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) { return UserResponse.from(authService.currentUser(authentication)); }
}
