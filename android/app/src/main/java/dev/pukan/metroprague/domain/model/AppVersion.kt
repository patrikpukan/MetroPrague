package dev.pukan.metroprague.domain.model

/** The installed app's version name (for example `1.0.0`) and build number. */
data class AppVersion(
    val name: String,
    val code: Int,
)
