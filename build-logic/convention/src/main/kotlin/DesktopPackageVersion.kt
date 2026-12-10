/**
 * The version native desktop installers accept, derived from the release's semantic version (#49).
 *
 * Compose Desktop validates `packageVersion` while *configuring* `:shared`: DMG, MSI and DEB need a
 * purely numeric `MAJOR.MINOR.PATCH`, and MSI caps MAJOR/MINOR at 255 and PATCH at 65535. A
 * pre-release tag such as `v1.0.0-rc.1` used to fail every release job, not only the desktop one,
 * because configuring the build configures `:shared` (verified locally).
 *
 * The full semver stays the version of record (tag, Android versionName, release title); installers
 * get its numeric core: `1.0.0-rc.1` -> `1.0.0`, `1.2.3+build.5` -> `1.2.3`.
 *
 * MAJOR must be at least 1. macOS jpackage refuses anything else ("The first number in an
 * app-version cannot be zero or negative", captured from the CI dry run on PR #60), and it fails
 * only after minutes of building on a macOS runner. Rejecting it here fails every OS early, with
 * the reason. Release tags therefore start at v1.0.0.
 */
object DesktopPackageVersion {
    private val SEMVER = Regex(
        """^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)""" + // MAJOR.MINOR.PATCH, no leading zeros
            """(?:-[0-9A-Za-z.-]+)?(?:\+[0-9A-Za-z.-]+)?$""", // optional -pre and +build
    )
    private const val MAX_MAJOR_MINOR = 255
    private const val MAX_PATCH = 65535

    fun of(version: String): String {
        val match = requireNotNull(SEMVER.matchEntire(version.trim())) {
            "Release version '$version' is not semantic (MAJOR.MINOR.PATCH[-pre][+build])"
        }
        val (major, minor, patch) = match.destructured.toList().map(String::toInt)
        require(major >= 1) {
            "Release version '$version' can't be packaged for macOS: jpackage requires the first version " +
                "number to be at least 1. Tag releases v1.0.0 or later (v1.0.0-rc.1 for a pre-release)."
        }
        require(major <= MAX_MAJOR_MINOR && minor <= MAX_MAJOR_MINOR && patch <= MAX_PATCH) {
            "Release version '$version' exceeds the MSI installer limits " +
                "(MAJOR and MINOR <= $MAX_MAJOR_MINOR, PATCH <= $MAX_PATCH)"
        }
        return "$major.$minor.$patch"
    }
}
