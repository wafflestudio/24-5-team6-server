package com.wafflestudio.team6.users

import com.wafflestudio.team6.users.dto.LoginRequest
import com.wafflestudio.team6.users.dto.SignupRequest
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@SpringBootTest
@Transactional
class AuthServiceIntegrationTest @Autowired constructor(
    private val authService: AuthService,
    private val users: UserRepository,
    private val entityManager: EntityManager,
) {
    @Test
    fun `여러 일반 계정은 subject 없이 저장되고 각자 아이디로 로그인할 수 있다`() {
        val password = "password123"
        val accounts = List(2) {
            authService.signup(SignupRequest("local-${UUID.randomUUID()}", password))
        }
        entityManager.clear()

        assertNotEquals(accounts[0].id, accounts[1].id)
        for (account in accounts) {
            val stored = assertNotNull(users.findByUsername(account.username))
            assertNull(stored.subject)
            assertNotEquals(password, stored.password)

            val login = authService.login(LoginRequest(account.username, password))
            assertEquals(account.id, assertIs<UserPrincipal>(login.principal).id)
        }
    }
}
