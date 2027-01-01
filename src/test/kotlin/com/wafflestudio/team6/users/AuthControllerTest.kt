package com.wafflestudio.team6.users

import com.wafflestudio.team6.config.SecurityConfig
import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.ArgumentCaptor
import org.mockito.BDDMockito.given
import org.mockito.Mockito.any
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.core.context.SecurityContext
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@WebMvcTest(AuthController::class)
@Import(SecurityConfig::class, AuthService::class)
class AuthControllerTest @Autowired constructor(
    private val mvc: MockMvc,
    private val encoder: PasswordEncoder,
) {
    @MockitoBean
    private lateinit var users: UserRepository

    private lateinit var csrf: Cookie

    @BeforeEach
    fun fetchCsrfToken() {
        val response = mvc.get("/api/auth/csrf").andExpect {
            status { isOk() }
        }.andReturn().response
        csrf = assertNotNull(response.getCookie("XSRF-TOKEN"))
    }

    @Test
    fun `일반 회원가입은 비밀번호를 해싱하고 subject와 로그인 세션을 비워 둔다`() {
        val input = ArgumentCaptor.forClass(User::class.java)
        val saved = User(id = 1, username = "alice", password = "stored-hash")
        given(users.saveAndFlush(input.capture() ?: saved)).willReturn(saved)

        val result = submit("/api/auth/signup", username = "  alice  ").andExpect {
            status { isCreated() }
            content { json(USER_JSON, JsonCompareMode.STRICT) }
        }.andReturn()

        assertNull(result.request.getSession(false))
        assertEquals("alice", input.value.username)
        assertNull(input.value.subject)
        assertNotEquals(PASSWORD, input.value.password)
        assertTrue(encoder.matches(PASSWORD, input.value.password))
    }

    @Test
    fun `아이디가 중복되면 409를 반환한다`() {
        val duplicate = User(username = "alice", password = "stored-hash")
        given(users.saveAndFlush(any(User::class.java) ?: duplicate))
            .willThrow(DataIntegrityViolationException("duplicate username"))
        given(users.existsByUsername("alice")).willReturn(true)

        submit("/api/auth/signup").andExpect { status { isConflict() } }
    }

    @ParameterizedTest
    @CsvSource("'   ',password123", "alice,short", "alice,'        '")
    fun `유효하지 않은 가입 정보는 저장하지 않는다`(username: String, password: String) {
        submit("/api/auth/signup", username, password).andExpect { status { isBadRequest() } }
        verifyNoInteractions(users)
    }

    @ParameterizedTest
    @ValueSource(strings = ["/api/auth/signup", "/api/auth/login"])
    fun `UTF-8 기준 72바이트를 초과하는 비밀번호는 거절한다`(path: String) {
        submit(path, password = "가".repeat(25)).andExpect { status { isBadRequest() } }
        verifyNoInteractions(users)
    }

    @ParameterizedTest
    @ValueSource(strings = ["/api/auth/signup", "/api/auth/login", "/api/auth/logout"])
    fun `CSRF 헤더가 없으면 요청을 거절한다`(path: String) {
        mvc.post(path) {
            cookie(csrf)
            contentType = MediaType.APPLICATION_JSON
            content = """{"username":"alice","password":"$PASSWORD"}"""
        }.andExpect { status { isForbidden() } }
        verifyNoInteractions(users)
    }

    @ParameterizedTest
    @CsvSource("missing,password123", "alice,wrong-password")
    fun `없는 아이디와 틀린 비밀번호 모두 세션 없이 401을 반환한다`(username: String, password: String) {
        stubAccount()
        val result = submit("/api/auth/login", username, password).andExpect {
            status { isUnauthorized() }
        }.andReturn()
        assertNull(result.request.getSession(false))
    }

    @Test
    fun `로그인한 세션에서만 내 정보를 조회하고 로그아웃하면 세션과 쿠키가 무효화된다`() {
        stubAccount()
        val login = submit("/api/auth/login").andExpect {
            status { isOk() }
            content { json(USER_JSON, JsonCompareMode.STRICT) }
        }.andReturn()
        val loggedIn = assertIs<MockHttpSession>(login.request.getSession(false))
        val context = assertIs<SecurityContext>(loggedIn.getAttribute(SPRING_SECURITY_CONTEXT_KEY))
        val auth = assertNotNull(context.authentication)
        assertNull(auth.credentials)
        assertNull(assertIs<UserPrincipal>(auth.principal).password)
        val rotated = assertNotNull(login.response.getCookie("XSRF-TOKEN"))
        assertNotEquals(csrf.value, rotated.value)

        mvc.get("/api/users/me").andExpect { status { isUnauthorized() } }
        mvc.get("/api/users/me") { session = loggedIn }.andExpect {
            status { isOk() }
            content { json(USER_JSON, JsonCompareMode.STRICT) }
        }

        mvc.post("/api/auth/logout") {
            session = loggedIn
            cookie(rotated)
            header("X-XSRF-TOKEN", rotated.value)
        }.andExpect {
            status { isNoContent() }
            cookie {
                maxAge("JSESSIONID", 0)
                maxAge("XSRF-TOKEN", 0)
            }
        }
        assertTrue(loggedIn.isInvalid)
    }

    @Test
    fun `기존 세션으로 로그인하면 세션 ID를 교체한다`() {
        stubAccount()
        val existing = MockHttpSession()
        val originalId = existing.id

        submit("/api/auth/login", existing = existing).andExpect { status { isOk() } }
        assertNotEquals(originalId, existing.id)
    }

    private fun stubAccount() {
        val alice = User(id = 1, username = "alice", password = checkNotNull(encoder.encode(PASSWORD)))
        given(users.findByUsername("alice")).willReturn(alice)
        given(users.findById(1L)).willReturn(Optional.of(alice))
    }

    private fun submit(
        path: String,
        username: String = "alice",
        password: String = PASSWORD,
        existing: MockHttpSession? = null,
    ) = mvc.post(path) {
        session = existing
        cookie(csrf)
        header("X-XSRF-TOKEN", csrf.value)
        contentType = MediaType.APPLICATION_JSON
        content = """{"username":"$username","password":"$password"}"""
    }

    companion object {
        private const val PASSWORD = "password123"
        private const val USER_JSON = """{"id":1,"username":"alice"}"""
    }
}
