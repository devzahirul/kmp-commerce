package io.github.devzahirul.commerce.core.data

import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.map
import io.github.devzahirul.commerce.core.common.onSuccess
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.model.Session
import io.github.devzahirul.commerce.core.network.CommerceApi
import io.github.devzahirul.commerce.core.network.dto.toDomain
import kotlinx.coroutines.flow.StateFlow

class AuthRepositoryImpl(
    private val api: CommerceApi,
    private val sessionStore: SessionStore,
) : AuthRepository {
    override val session: StateFlow<Session?> = sessionStore.session

    override suspend fun login(
        email: String,
        password: String,
    ): AppResult<Session> = api.login(email.trim(), password).map { it.toDomain() }.onSuccess(sessionStore::save)

    override suspend fun register(
        name: String,
        email: String,
        password: String,
    ): AppResult<Session> = api.register(name.trim(), email.trim(), password).map { it.toDomain() }.onSuccess(sessionStore::save)

    override suspend fun logout() = sessionStore.clear()
}
