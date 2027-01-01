package com.wafflestudio.team6.users

import org.springframework.security.core.userdetails.User as SecurityUser

class UserPrincipal(user: User) : SecurityUser(user.username, user.password, emptyList()) {
    val id: Long = checkNotNull(user.id)
}
