package com.wafflestudio.team6.users

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "users")
class User(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(length = 255, unique = true, nullable = false)
    val username: String,

    @Column(length = 255, nullable = false)
    val password: String,

    @Column(length = 255, unique = true)
    val subject: String? = null,
)
