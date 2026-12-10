import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DesktopPackageVersionTest {
    @Test
    fun `plain versions pass through`() {
        assertEquals("1.2.3", DesktopPackageVersion.of("1.2.3"))
        assertEquals("1.0.0", DesktopPackageVersion.of("1.0.0"))
    }

    @Test
    fun `pre-release and build metadata are stripped`() {
        assertEquals("1.0.0", DesktopPackageVersion.of("1.0.0-rc.1"))
        assertEquals("1.2.3", DesktopPackageVersion.of("1.2.3+build.5"))
        assertEquals("2.0.0", DesktopPackageVersion.of("2.0.0-beta.2+sha.4e3f169"))
        assertEquals("1.0.0", DesktopPackageVersion.of("1.0.0-dryrun.48245903557"))
    }

    @Test
    fun `MSI limits fail fast with an explanation`() {
        val e = assertFailsWith<IllegalArgumentException> { DesktopPackageVersion.of("256.0.0") }
        assertTrue("MSI installer limits" in e.message!!, e.message)
        DesktopPackageVersion.of("255.255.65535")
        assertFailsWith<IllegalArgumentException> { DesktopPackageVersion.of("1.0.65536") }
    }

    @Test
    fun `major zero is rejected early with the macOS reason`() {
        listOf("0.1.0", "0.9.9-rc.1", "0.0.1").forEach { v ->
            val e = assertFailsWith<IllegalArgumentException>(v) { DesktopPackageVersion.of(v) }
            assertTrue("jpackage requires the first version number to be at least 1" in e.message!!, e.message)
        }
    }

    @Test
    fun `non-semantic versions are rejected`() {
        listOf("v1.0.0", "1.0", "01.0.0", "1.0.0-", "1.0.0-rc.1 extra", "").forEach { bad ->
            assertFailsWith<IllegalArgumentException>(bad) { DesktopPackageVersion.of(bad) }
        }
    }
}
