package com.wafflestudio.team6.users.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

class SignupRequest(
    @field:NotBlank
    @field:Size(max = 255)
    val username: String,

    @field:NotBlank
    @field:Size(min = 8)
    val password: String,
)
