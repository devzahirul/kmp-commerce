package io.github.devzahirul.commerce.core.model

data class User(val id: String, val email: String, val name: String)

/** Auth session. `token` is opaque to the client. Secure storage is tracked in #20. */
data class Session(val token: String, val user: User)
