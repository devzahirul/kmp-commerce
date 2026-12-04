package io.github.devzahirul.commerce.core.domain.validation

import io.github.devzahirul.commerce.core.model.Address

/** Field name -> human readable error. Empty map means valid. */
typealias FieldErrors = Map<String, String>

object CredentialsValidator {
    const val FIELD_EMAIL = "email"
    const val FIELD_PASSWORD = "password"
    const val FIELD_NAME = "name"
    const val MIN_PASSWORD_LENGTH = 8

    // Intentionally simple: the only real email validation is sending an email. This catches typos.
    private val EMAIL = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]{2,}$""")

    fun validateLogin(
        email: String,
        password: String,
    ): FieldErrors =
        buildMap {
            emailError(email)?.let { put(FIELD_EMAIL, it) }
            if (password.isBlank()) put(FIELD_PASSWORD, "Password is required")
        }

    fun validateRegistration(
        name: String,
        email: String,
        password: String,
    ): FieldErrors =
        buildMap {
            if (name.isBlank()) put(FIELD_NAME, "Name is required")
            emailError(email)?.let { put(FIELD_EMAIL, it) }
            passwordError(password)?.let { put(FIELD_PASSWORD, it) }
        }

    private fun emailError(email: String): String? =
        when {
            email.isBlank() -> "Email is required"
            !EMAIL.matches(email.trim()) -> "Enter a valid email"
            else -> null
        }

    private fun passwordError(password: String): String? =
        when {
            password.length < MIN_PASSWORD_LENGTH -> "Use at least $MIN_PASSWORD_LENGTH characters"
            password.none(Char::isDigit) || password.none(Char::isLetter) -> "Use letters and numbers"
            else -> null
        }
}

object AddressValidator {
    const val FIELD_FULL_NAME = "fullName"
    const val FIELD_LINE1 = "line1"
    const val FIELD_CITY = "city"
    const val FIELD_POSTAL_CODE = "postalCode"
    const val FIELD_COUNTRY = "country"

    private val POSTAL = Regex("^[A-Za-z0-9][A-Za-z0-9 -]{2,9}$")

    fun validate(address: Address): FieldErrors =
        buildMap {
            if (address.fullName.isBlank()) put(FIELD_FULL_NAME, "Full name is required")
            if (address.line1.isBlank()) put(FIELD_LINE1, "Address is required")
            if (address.city.isBlank()) put(FIELD_CITY, "City is required")
            when {
                address.postalCode.isBlank() -> put(FIELD_POSTAL_CODE, "Postal code is required")
                !POSTAL.matches(address.postalCode.trim()) -> put(FIELD_POSTAL_CODE, "Enter a valid postal code")
            }
            if (address.country.isBlank()) put(FIELD_COUNTRY, "Country is required")
        }
}
