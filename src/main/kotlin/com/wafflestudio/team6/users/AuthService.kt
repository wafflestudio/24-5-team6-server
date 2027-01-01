package com.wafflestudio.team6.users

import com.wafflestudio.team6.users.dto.LoginRequest
import com.wafflestudio.team6.users.dto.SignupRequest
import com.wafflestudio.team6.users.dto.UserResponse
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val authenticationManager: AuthenticationManager,
) {
    fun signup(request: SignupRequest): UserResponse {
        val username = request.username.trim()
        validateCredentials(username, request.password)
        val user = User(
            username = username,
            password = checkNotNull(passwordEncoder.encode(request.password)),
        )
        val saved = try {
            userRepository.saveAndFlush(user)
        } catch (ex: DataIntegrityViolationException) {
            if (userRepository.existsByUsername(username)) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "Username already exists")
            }
            throw ex
        }
        return UserResponse(checkNotNull(saved.id), saved.username)
    }

    fun login(request: LoginRequest): Authentication {
        val username = request.username.trim()
        validateCredentials(username, request.password)
        val credentials = UsernamePasswordAuthenticationToken.unauthenticated(username, request.password)
        return try {
            authenticationManager.authenticate(credentials)
        } catch (_: BadCredentialsException) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password")
        }
    }

    fun currentUser(id: Long): UserResponse {
        val user = userRepository.findByIdOrNull(id)
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        return UserResponse(id, user.username)
    }

    private fun validateCredentials(username: String, password: String) {
        if (username.isEmpty() || '\u0000' in username) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid username")
        }
        // BCrypt는 UTF-8 기준 최대 72바이트까지 지원한다.
        if (password.isBlank() || password.toByteArray().size > 72) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid password")
        }
    }
}
