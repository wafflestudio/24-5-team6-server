package com.wafflestudio.team6.users

import com.wafflestudio.team6.users.dto.LoginRequest
import com.wafflestudio.team6.users.dto.SignupRequest
import com.wafflestudio.team6.users.dto.UserResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.context.SecurityContextRepository
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.security.web.csrf.CsrfTokenRepository
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class AuthController(
    private val authService: AuthService,
    private val contexts: SecurityContextRepository,
    private val csrfTokens: CsrfTokenRepository,
) {
    @GetMapping("/api/auth/csrf")
    fun csrf(token: CsrfToken): CsrfToken = token

    @PostMapping("/api/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(@Valid @RequestBody body: SignupRequest): UserResponse = authService.signup(body)

    @PostMapping("/api/auth/login")
    fun login(
        @Valid @RequestBody body: LoginRequest,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): UserResponse {
        val authentication = authService.login(body)
        if (request.getSession(false) != null) {
            request.changeSessionId()
        }
        val context = SecurityContextHolder.createEmptyContext()
        context.authentication = authentication
        SecurityContextHolder.setContext(context)
        contexts.saveContext(context, request, response)
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response)

        val user = authentication.principal as UserPrincipal
        return UserResponse(user.id, user.username)
    }

    @GetMapping("/api/users/me")
    fun me(@AuthenticationPrincipal user: UserPrincipal): UserResponse = authService.currentUser(user.id)
}
