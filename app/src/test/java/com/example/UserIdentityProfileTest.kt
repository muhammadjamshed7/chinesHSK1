package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CloudProgressMerge
import com.example.data.CloudProgressSnapshot
import com.example.util.LessonCompletion
import com.example.util.StorageManager
import com.example.util.UserIdentity
import com.example.util.UserProfileIdentity
import com.example.util.UserProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserIdentityProfileTest {

    @Test
    fun firstNameExtractionHandlesFullSingleCustomAndMissingNamesWithoutJimi() {
        val amjad = UserIdentity.mergeAuthenticatedProfile(
            current = UserProgress(),
            incoming = UserProfileIdentity(
                uid = "uid_amjad",
                displayName = "Amjad Khan",
                firstName = "Amjad",
                lastName = "Khan",
                email = "amjad@example.com",
                photoUrl = "https://example.com/amjad.png"
            )
        )
        assertEquals("Amjad", UserIdentity.firstNameForGreeting(amjad))
        assertEquals("Amjad Khan", UserIdentity.effectiveDisplayName(amjad))

        val singleName = UserIdentity.mergeAuthenticatedProfile(
            current = UserProgress(),
            incoming = UserProfileIdentity(uid = "uid_chen", displayName = "Chen")
        )
        assertEquals("Chen", UserIdentity.firstNameForGreeting(singleName))

        val customName = amjad.copy(name = "Ammy Khan", hasCustomName = true)
        assertEquals("Ammy", UserIdentity.firstNameForGreeting(customName))
        assertEquals("Ammy Khan", UserIdentity.effectiveDisplayName(customName))

        val missing = UserIdentity.mergeAuthenticatedProfile(
            current = UserProgress(),
            incoming = UserProfileIdentity(uid = "uid_empty")
        )
        assertEquals("Learner", UserIdentity.firstNameForGreeting(missing))
        assertEquals("Learner", UserIdentity.effectiveDisplayName(missing))
        assertNotEquals("Jimi", UserIdentity.firstNameForGreeting(missing))
        assertNotEquals("Jimi", UserIdentity.effectiveDisplayName(missing))
    }

    @Test
    fun customDisplayNameSurvivesSubsequentGoogleSignIns() {
        val customized = UserProgress(
            name = "Ammy",
            hasCustomName = true,
            firstName = "Amjad",
            lastName = "Khan",
            email = "amjad@example.com",
            photoUrl = "https://example.com/old.png",
            totalXp = 90
        )

        val afterResignIn = UserIdentity.mergeAuthenticatedProfile(
            current = customized,
            incoming = UserProfileIdentity(
                uid = "uid_amjad",
                displayName = "Amjad Khan",
                firstName = "Amjad",
                lastName = "Khan",
                email = "amjad@example.com",
                photoUrl = "https://example.com/new.png"
            )
        )

        assertEquals("Ammy", afterResignIn.name)
        assertTrue(afterResignIn.hasCustomName)
        assertEquals("Ammy", UserIdentity.firstNameForGreeting(afterResignIn))
        assertEquals("https://example.com/new.png", afterResignIn.photoUrl)
        assertEquals(90, afterResignIn.totalXp)
    }

    @Test
    fun legacyDefaultJimiIsReplacedWhilePreservingLearningProgressAndCustomLegacyNames() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val legacyPrefs = context.getSharedPreferences(
            com.example.util.AccountStorage.scopedName("jimi_hsk1_storage", "uid_legacy_jimi"),
            Context.MODE_PRIVATE
        )
        legacyPrefs.edit().putString(
            "jimi_hsk1_progress_v1",
            """{"schemaVersion":2,"name":"Jimi","totalXp":155,"completedLessons":{"L01":{"stars":3,"bestScore":5,"completedAtIso":"2026-12-20"}}}"""
        ).commit()

        val loadedJimi = StorageManager(context, "uid_legacy_jimi").load()
        assertFalse(loadedJimi.hasCustomName)
        assertEquals("", loadedJimi.name)
        assertEquals(155, loadedJimi.totalXp)
        assertTrue(loadedJimi.completedLessons.containsKey("L01"))

        val mergedWithGoogle = UserIdentity.mergeAuthenticatedProfile(
            current = loadedJimi,
            incoming = UserProfileIdentity(
                uid = "uid_legacy_jimi",
                displayName = "Amjad Khan",
                firstName = "Amjad",
                lastName = "Khan",
                email = "amjad@example.com"
            )
        )
        assertEquals("Amjad Khan", mergedWithGoogle.name)
        assertEquals("Amjad", UserIdentity.firstNameForGreeting(mergedWithGoogle))
        assertEquals(155, mergedWithGoogle.totalXp)
        assertTrue(mergedWithGoogle.completedLessons.containsKey("L01"))

        // Existing user who already had a custom non-"Jimi" name keeps it across Google sign-in.
        val legacyNamedPrefs = context.getSharedPreferences(
            com.example.util.AccountStorage.scopedName("jimi_hsk1_storage", "uid_legacy_named"),
            Context.MODE_PRIVATE
        )
        legacyNamedPrefs.edit().putString(
            "jimi_hsk1_progress_v1",
            """{"schemaVersion":2,"name":"Tariq","totalXp":200}"""
        ).commit()

        val loadedTariq = StorageManager(context, "uid_legacy_named").load()
        assertTrue(loadedTariq.hasCustomName)
        assertEquals("Tariq", loadedTariq.name)
        val mergedTariq = UserIdentity.mergeAuthenticatedProfile(
            current = loadedTariq,
            incoming = UserProfileIdentity(
                uid = "uid_legacy_named",
                displayName = "Muhammad Tariq",
                firstName = "Muhammad",
                lastName = "Tariq"
            )
        )
        assertEquals("Tariq", mergedTariq.name)
        assertTrue(mergedTariq.hasCustomName)
        assertEquals(200, mergedTariq.totalXp)
    }

    @Test
    fun multipleAccountsStayCompletelyIsolatedAcrossSwitchesAndRestarts() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val amjadStorage = StorageManager(context, "uid_amjad_iso")
        amjadStorage.save(
            UserProgress(
                name = "Ammy",
                hasCustomName = true,
                firstName = "Amjad",
                lastName = "Khan",
                email = "amjad@example.com",
                photoUrl = "https://example.com/amjad.png",
                totalXp = 320,
                completedLessons = mapOf(
                    "L01" to LessonCompletion("L01", 3, 5, "2026-12-27")
                )
            )
        )

        val saraStorage = StorageManager(context, "uid_sara_iso")
        saraStorage.save(
            UserProgress(
                name = "Sara Ali",
                hasCustomName = false,
                firstName = "Sara",
                lastName = "Ali",
                email = "sara@example.com",
                photoUrl = "https://example.com/sara.png",
                totalXp = 45
            )
        )

        // Simulate sign-out -> Sara -> sign-out -> Amjad restart reads
        val reloadedSara = StorageManager(context, "uid_sara_iso").load()
        assertEquals("Sara", UserIdentity.firstNameForGreeting(reloadedSara))
        assertEquals("Sara Ali", UserIdentity.effectiveDisplayName(reloadedSara))
        assertEquals("sara@example.com", reloadedSara.email)
        assertEquals("https://example.com/sara.png", reloadedSara.photoUrl)
        assertEquals(45, reloadedSara.totalXp)
        assertTrue(reloadedSara.completedLessons.isEmpty())

        val reloadedAmjad = StorageManager(context, "uid_amjad_iso").load()
        assertEquals("Ammy", UserIdentity.firstNameForGreeting(reloadedAmjad))
        assertTrue(reloadedAmjad.hasCustomName)
        assertEquals("amjad@example.com", reloadedAmjad.email)
        assertEquals("https://example.com/amjad.png", reloadedAmjad.photoUrl)
        assertEquals(320, reloadedAmjad.totalXp)
        assertTrue(reloadedAmjad.completedLessons.containsKey("L01"))

        // Guest account sees neither user's profile or progress
        val guest = StorageManager(context, null).load()
        assertEquals("Learner", UserIdentity.firstNameForGreeting(guest))
        assertEquals("", guest.email)
        assertEquals("", guest.photoUrl)
        assertEquals(0, guest.totalXp)
    }

    @Test
    fun cloudMergePreservesCustomNameFromAnotherDeviceAndLegacyCloudDocs() {
        // New device signs in with Google name (not customized) while server already has custom name.
        val server = CloudProgressSnapshot(
            userId = "uid_amjad",
            displayName = "Ammy",
            hasCustomName = true,
            firstName = "Amjad",
            lastName = "Khan",
            email = "amjad@example.com",
            photoUrl = "https://example.com/amjad.png",
            totalXp = 100
        )
        val newDeviceLocal = CloudProgressSnapshot(
            userId = "uid_amjad",
            displayName = "Amjad Khan",
            hasCustomName = false,
            firstName = "Amjad",
            lastName = "Khan",
            email = "amjad@example.com",
            photoUrl = "https://example.com/amjad.png",
            totalXp = 0
        )
        val merged = CloudProgressMerge.combine(baseline = null, local = newDeviceLocal, remote = server)
        assertEquals("Ammy", merged.displayName)
        assertTrue(merged.hasCustomName)
        assertEquals("Amjad", merged.firstName)
        assertEquals("Khan", merged.lastName)
        assertEquals("amjad@example.com", merged.email)
        assertEquals(100, merged.totalXp)

        // Legacy cloud doc with "Jimi" and no hasCustomName flag migrates cleanly.
        val legacyJimiDoc = CloudProgressSnapshot.fromMap(
            mapOf(
                "userId" to "uid_amjad",
                "displayName" to "Jimi",
                "totalXp" to 80
            )
        )
        assertEquals("", legacyJimiDoc.displayName)
        assertFalse(legacyJimiDoc.hasCustomName)
        assertEquals(80, legacyJimiDoc.totalXp)

        val replaced = CloudProgressMerge.combine(baseline = null, local = newDeviceLocal, remote = legacyJimiDoc)
        assertEquals("Amjad Khan", replaced.displayName)
        assertFalse(replaced.hasCustomName)
        assertEquals(80, replaced.totalXp)

        // Legacy cloud doc with custom non-"Jimi" name keeps it.
        val legacyCustomDoc = CloudProgressSnapshot.fromMap(
            mapOf(
                "userId" to "uid_alex",
                "displayName" to "Alex",
                "totalXp" to 250
            )
        )
        assertEquals("Alex", legacyCustomDoc.displayName)
        assertTrue(legacyCustomDoc.hasCustomName)
        assertEquals(250, legacyCustomDoc.totalXp)
    }

    @Test
    fun cloudPayloadNeverWritesJimiPlaceholderWhenNameMissing() {
        val snapshot = CloudProgressSnapshot.fromLocal(
            uid = "uid_no_name",
            progress = UserProgress(),
            completedGrammarIds = emptySet(),
            bookmarkedWordIds = emptySet(),
            mistakeWordIds = emptySet(),
            masteredWritingWordIds = emptySet(),
            practicedHanziChars = emptySet()
        )
        val map = snapshot.toLocalMap()
        assertEquals("Learner", map["displayName"])
        assertEquals(false, map["hasCustomName"])
        assertEquals("", map["firstName"])
        assertEquals("", map["lastName"])
        assertEquals("", map["email"])
        assertEquals("", map["photoUrl"])
    }

    @Test
    fun photoUrlSanitizationRejectsNonHttpsAndCloudRoundTripPreservesIdentity() {
        assertEquals("https://lh3.googleusercontent.com/a/avatar", UserIdentity.sanitizePhotoUrl("https://lh3.googleusercontent.com/a/avatar"))
        assertEquals("", UserIdentity.sanitizePhotoUrl("http://example.com/avatar.png"))
        assertEquals("", UserIdentity.sanitizePhotoUrl("file:///etc/passwd"))
        assertEquals("", UserIdentity.sanitizePhotoUrl("javascript:alert(1)"))
        assertEquals("", UserIdentity.sanitizePhotoUrl("https://example.com/bad url"))

        val snap = CloudProgressSnapshot.fromMap(
            mapOf(
                "userId" to "uid_sara",
                "displayName" to "Sara Ali",
                "hasCustomName" to true,
                "firstName" to "Sara",
                "lastName" to "Ali",
                "email" to "sara@example.com",
                "photoUrl" to "http://insecure.example.com/a.png"
            )
        )
        assertEquals("Sara Ali", snap.displayName)
        assertTrue(snap.hasCustomName)
        assertEquals("", snap.photoUrl)
    }
}
