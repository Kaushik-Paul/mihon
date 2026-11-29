package tachiyomi.domain.release.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

@Inject
class GetApplicationRelease(
    private val service: ReleaseService,
) {
    suspend fun await(arguments: Arguments): Result {
        val release = service.latest(arguments) ?: return Result.NoNewUpdate

        // Check if latest version is different from current version
        val isNewVersion = isNewVersion(
            arguments.isNightly,
            arguments.commitCount,
            arguments.versionName,
            release.version,
        )
        return when {
            isNewVersion -> Result.NewUpdate(release)
            else -> Result.NoNewUpdate
        }
    }

    private fun isNewVersion(
        isNightly: Boolean,
        commitCount: Int,
        versionName: String,
        versionTag: String,
    ): Boolean {
        return if (isNightly) {
            // Nightly builds: based on releases in "mihonapp/mihon-preview" repo
            // tagged as something like "r1234"
            versionTag.replace("[^\\d.]".toRegex(), "").toInt() > commitCount
        } else {
            // Release builds: tagged as something like "v0.1.2-k3", where "-k3" is this fork's third build of v0.1.2
            val newVersion = versionNumbers(versionTag)
            val oldVersion = versionNumbers(versionName)
            (0..<maxOf(newVersion.size, oldVersion.size))
                .map { newVersion.getOrElse(it) { 0 }.compareTo(oldVersion.getOrElse(it) { 0 }) }
                .firstOrNull { it != 0 } == 1
        }
    }

    private fun versionNumbers(version: String): List<Int> {
        return "\\d+".toRegex().findAll(version).map { it.value.toInt() }.toList()
    }

    data class Arguments(
        val isFoss: Boolean,
        val isNightly: Boolean,
        val commitCount: Int,
        val versionName: String,
        val repository: String,
        val forceCheck: Boolean = false,
    )

    sealed interface Result {
        data class NewUpdate(val release: Release) : Result
        data object NoNewUpdate : Result
        data object OsTooOld : Result
    }
}
