package com.example.util

import com.google.firebase.auth.FirebaseUser

/**
 * Profile identity captured from Google Sign-In / Firebase Auth and scoped per Firebase UID.
 */
data class UserProfileIdentity(
    val uid: String = "",
    val displayName: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val photoUrl: String = ""
)

object UserIdentity {
    const val LEGACY_DEVELOPER_NAME = "Jimi"
    const val NEUTRAL_FALLBACK_NAME = "Learner"
    const val MAX_DISPLAY_NAME_LENGTH = 24
    const val MAX_NAME_PART_LENGTH = 64
    const val MAX_EMAIL_LENGTH = 128
    const val MAX_PHOTO_URL_LENGTH = 512

    /** Permits only HTTPS avatar URLs within the allowed length bound. */
    fun sanitizePhotoUrl(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > MAX_PHOTO_URL_LENGTH) return ""
        return if (trimmed.startsWith("https://", ignoreCase = true) && !trimmed.any { it.isWhitespace() }) {
            trimmed
        } else {
            ""
        }
    }

    /** True only when a stored name is a legacy unset placeholder ("Jimi" with no custom flag). */
    fun isLegacyDefaultName(name: String, hasCustomName: Boolean): Boolean =
        !hasCustomName && name.trim().equals(LEGACY_DEVELOPER_NAME, ignoreCase = true)

    /** Infers hasCustomName for pre-existing local/cloud records saved before the flag existed. */
    fun inferLegacyCustomName(savedName: String): Boolean {
        val trimmed = savedName.trim()
        return trimmed.isNotEmpty() &&
            !trimmed.equals(LEGACY_DEVELOPER_NAME, ignoreCase = true) &&
            !trimmed.equals(NEUTRAL_FALLBACK_NAME, ignoreCase = true)
    }

    /** Splits a full display name into (firstName, lastName) when explicit parts are missing. */
    fun splitFullName(fullName: String): Pair<String, String> {
        val cleaned = fullName.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return "" to ""
        val spaceIndex = cleaned.indexOf(' ')
        return if (spaceIndex < 0) {
            cleaned.take(MAX_NAME_PART_LENGTH) to ""
        } else {
            val first = cleaned.substring(0, spaceIndex).trim().take(MAX_NAME_PART_LENGTH)
            val last = cleaned.substring(spaceIndex + 1).trim().take(MAX_NAME_PART_LENGTH)
            first to last
        }
    }

    /** Builds a profile identity from a FirebaseUser plus optional Google ID token details. */
    fun fromFirebaseUser(
        user: FirebaseUser,
        supplemental: UserProfileIdentity? = null
    ): UserProfileIdentity {
        val extra = supplemental?.takeIf { it.uid.isBlank() || it.uid == user.uid }
        val providerDisplay = user.providerData
            .firstOrNull { !it.displayName.isNullOrBlank() }?.displayName
        val providerEmail = user.providerData
            .firstOrNull { !it.email.isNullOrBlank() }?.email
        val providerPhoto = user.providerData
            .firstOrNull { it.photoUrl != null }?.photoUrl?.toString()

        val rawDisplay = listOf(
            extra?.displayName,
            user.displayName,
            providerDisplay
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()

        val (splitFirst, splitLast) = splitFullName(rawDisplay)
        val first = extra?.firstName?.trim().takeUnless { it.isNullOrBlank() } ?: splitFirst
        val last = extra?.lastName?.trim().takeUnless { it.isNullOrBlank() } ?: splitLast
        val combinedDisplay = rawDisplay.ifBlank {
            listOf(first, last).filter { it.isNotBlank() }.joinToString(" ")
        }
        val email = listOf(
            user.email,
            providerEmail,
            extra?.email
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim().take(MAX_EMAIL_LENGTH)
        val photo = listOf(
            user.photoUrl?.toString(),
            providerPhoto,
            extra?.photoUrl
        ).map(::sanitizePhotoUrl).firstOrNull { it.isNotEmpty() }.orEmpty()

        return UserProfileIdentity(
            uid = user.uid,
            displayName = combinedDisplay.take(MAX_NAME_PART_LENGTH * 2),
            firstName = first.take(MAX_NAME_PART_LENGTH),
            lastName = last.take(MAX_NAME_PART_LENGTH),
            email = email,
            photoUrl = photo
        )
    }

    /** Computes a safe, non-developer display name stored in UserProgress / Firestore displayName. */
    fun sanitizeStoredDisplayName(rawName: String, hasCustomName: Boolean): String {
        val trimmed = rawName.trim().take(MAX_DISPLAY_NAME_LENGTH)
        if (trimmed.isEmpty()) return ""
        return if (isLegacyDefaultName(trimmed, hasCustomName)) "" else trimmed
    }

    /** Full name to show in Profile header (custom name wins; never falls back to developer name). */
    fun effectiveDisplayName(progress: UserProgress): String {
        if (progress.hasCustomName && progress.name.isNotBlank()) {
            return progress.name.trim()
        }
        val combinedFromParts = listOf(progress.firstName, progress.lastName)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (combinedFromParts.isNotBlank()) return combinedFromParts
        if (progress.name.isNotBlank() && !isLegacyDefaultName(progress.name, progress.hasCustomName)) {
            return progress.name.trim()
        }
        return NEUTRAL_FALLBACK_NAME
    }

    /** Short first name for personalized Home greetings (e.g., "Amjad", never "Jimi"). */
    fun firstNameForGreeting(progress: UserProgress): String {
        if (progress.hasCustomName && progress.name.isNotBlank()) {
            return splitFullName(progress.name).first.ifBlank { NEUTRAL_FALLBACK_NAME }
        }
        val explicitFirst = progress.firstName.trim()
        if (explicitFirst.isNotBlank()) {
            return splitFullName(explicitFirst).first.ifBlank { NEUTRAL_FALLBACK_NAME }
        }
        if (progress.name.isNotBlank() && !isLegacyDefaultName(progress.name, progress.hasCustomName)) {
            return splitFullName(progress.name).first.ifBlank { NEUTRAL_FALLBACK_NAME }
        }
        return NEUTRAL_FALLBACK_NAME
    }

    /**
     * Merges freshly authenticated Google/Firebase profile data into an account's stored progress.
     * Custom display names are strictly preserved; legacy unset "Jimi" placeholders are replaced.
     */
    fun mergeAuthenticatedProfile(
        current: UserProgress,
        incoming: UserProfileIdentity
    ): UserProgress {
        val incomingFull = incoming.displayName.trim().ifBlank {
            listOf(incoming.firstName, incoming.lastName)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }
        val (splitFirst, splitLast) = splitFullName(incomingFull)

        val resolvedFirst = incoming.firstName.trim().ifBlank { splitFirst }
            .ifBlank { current.firstName.trim() }
            .take(MAX_NAME_PART_LENGTH)
        val resolvedLast = incoming.lastName.trim().ifBlank { splitLast }
            .ifBlank { current.lastName.trim() }
            .take(MAX_NAME_PART_LENGTH)
        val resolvedEmail = incoming.email.trim()
            .ifBlank { current.email.trim() }
            .take(MAX_EMAIL_LENGTH)
        val resolvedPhoto = sanitizePhotoUrl(incoming.photoUrl)
            .ifBlank { sanitizePhotoUrl(current.photoUrl) }

        val currentSafeName = sanitizeStoredDisplayName(current.name, current.hasCustomName)
        val resolvedName = if (current.hasCustomName && currentSafeName.isNotBlank()) {
            currentSafeName
        } else {
            val googleCandidate = incomingFull.ifBlank {
                listOf(resolvedFirst, resolvedLast).filter { it.isNotBlank() }.joinToString(" ")
            }.take(MAX_DISPLAY_NAME_LENGTH)
            googleCandidate.ifBlank { currentSafeName }
        }

        return current.copy(
            name = resolvedName,
            hasCustomName = current.hasCustomName && currentSafeName.isNotBlank(),
            firstName = resolvedFirst,
            lastName = resolvedLast,
            email = resolvedEmail,
            photoUrl = resolvedPhoto
        )
    }

    /** Returns the display name used when populating Firestore's required 1..24 char displayName. */
    fun cloudDisplayName(progress: UserProgress): String =
        sanitizeStoredDisplayName(progress.name, progress.hasCustomName)
            .ifBlank {
                listOf(progress.firstName, progress.lastName)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .take(MAX_DISPLAY_NAME_LENGTH)
            }
            .ifBlank { NEUTRAL_FALLBACK_NAME }
            .take(MAX_DISPLAY_NAME_LENGTH)

    /** Resolves an account name from a CloudProgressSnapshot without falling back to "Jimi". */
    fun cloudDisplayNameOrFallback(raw: String, hasCustomName: Boolean): String =
        sanitizeStoredDisplayName(raw, hasCustomName).ifBlank { NEUTRAL_FALLBACK_NAME }
}
