package io.github.devzahirul.commerce.core.domain

import io.github.devzahirul.commerce.core.domain.validation.AddressValidator
import io.github.devzahirul.commerce.core.domain.validation.CredentialsValidator
import io.github.devzahirul.commerce.core.testing.TestData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ValidatorsTest {
    @Test
    fun `valid login has no errors`() {
        assertTrue(CredentialsValidator.validateLogin("ada@example.com", "x").isEmpty())
    }

    @Test
    fun `login requires well formed email and a password`() {
        val errors = CredentialsValidator.validateLogin("not-an-email", "")
        assertEquals(setOf(CredentialsValidator.FIELD_EMAIL, CredentialsValidator.FIELD_PASSWORD), errors.keys)
    }

    @Test
    fun `email edge cases`() {
        listOf("", " ", "a@b", "a@b.c", "a b@c.com", "@x.com").forEach {
            assertTrue(CredentialsValidator.FIELD_EMAIL in CredentialsValidator.validateLogin(it, "p"), "expected '$it' invalid")
        }
        listOf("a@b.co", "first.last+tag@sub.example.org", " ada@example.com ").forEach {
            assertTrue(CredentialsValidator.validateLogin(it, "p").isEmpty(), "expected '$it' valid")
        }
    }

    @Test
    fun `registration enforces password strength and name`() {
        assertEquals(
            setOf(CredentialsValidator.FIELD_NAME, CredentialsValidator.FIELD_PASSWORD),
            CredentialsValidator.validateRegistration("", "ada@example.com", "short1").keys,
        )
        assertTrue(CredentialsValidator.FIELD_PASSWORD in CredentialsValidator.validateRegistration("A", "ada@example.com", "onlyletters"))
        assertTrue(CredentialsValidator.validateRegistration("Ada", "ada@example.com", "letters123").isEmpty())
    }

    @Test
    fun `address validation`() {
        assertTrue(AddressValidator.validate(TestData.address).isEmpty())
        val errors = AddressValidator.validate(TestData.address.copy(fullName = " ", city = "", postalCode = "!"))
        assertEquals(
            setOf(AddressValidator.FIELD_FULL_NAME, AddressValidator.FIELD_CITY, AddressValidator.FIELD_POSTAL_CODE),
            errors.keys,
        )
    }
}
