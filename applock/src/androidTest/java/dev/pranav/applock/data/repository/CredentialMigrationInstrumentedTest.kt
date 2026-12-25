package dev.pranav.applock.data.repository

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.pranav.applock.core.utils.SecurityUtils
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** Separate, uniquely named preferences: never touches the installed user's credentials. */
@RunWith(AndroidJUnit4::class)
class CredentialMigrationInstrumentedTest {
    private fun isolated(): Context {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "credential_test_${UUID.randomUUID()}_"
        return object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                base.getSharedPreferences(prefix + name, mode)
        }
    }

    @Test fun legacyPinMigratesOnlyAfterVerifiedAndMethodsReplaceAtomically() {
        val context = isolated()
        val raw = context.getSharedPreferences("app_lock_prefs", Context.MODE_PRIVATE)
        val settings = context.getSharedPreferences("app_lock_settings", Context.MODE_PRIVATE)
        val legacy = SecurityUtils.hashPassword("483921")
        assertTrue(raw.edit().putString("password", legacy).putString("pattern", "1357").commit())
        assertTrue(settings.edit().putString("lock_type", PreferencesRepository.LOCK_TYPE_PIN).commit())
        val repo = PreferencesRepository(context)
        repo.setAutoUnlockEnabled(true)
        assertFalse(repo.shouldAutoSubmitPin(4))
        assertFalse(repo.validatePattern("1357"))
        assertFalse(repo.validatePassword("1234"))
        assertEquals(legacy, raw.getString("password", null))
        assertTrue(repo.validatePassword("483921"))
        assertTrue(raw.getString("password", "")!!.startsWith("v2:"))
        assertNull(repo.getPattern())
        assertTrue(repo.shouldAutoSubmitPin(6))
        assertFalse(repo.shouldAutoSubmitPin(4))
        assertTrue(repo.setCredential(PreferencesRepository.LOCK_TYPE_PATTERN, "01258"))
        assertEquals(PreferencesRepository.LOCK_TYPE_PATTERN, PreferencesRepository(context).getLockType())
        assertNull(repo.getPassword())
        assertFalse(repo.validatePassword("483921"))
        assertTrue(repo.validatePattern("01258"))
        assertTrue(repo.setCredential(PreferencesRepository.LOCK_TYPE_PASSWORD, "A test passphrase"))
        assertFalse(repo.validatePattern("01258"))
        assertTrue(repo.validatePassword("A test passphrase"))
    }

    @Test fun legacyPatternMigratesAndCooldownSurvivesRepositoryRecreation() {
        val context = isolated()
        context.getSharedPreferences("app_lock_prefs", Context.MODE_PRIVATE)
            .edit().putString("pattern", "01258").commit()
        context.getSharedPreferences("app_lock_settings", Context.MODE_PRIVATE)
            .edit().putString("lock_type", PreferencesRepository.LOCK_TYPE_PATTERN).commit()
        val repo = PreferencesRepository(context)
        assertTrue(repo.validatePattern("01258"))
        assertTrue(repo.getPattern()!!.startsWith("v2:"))
        repeat(5) { assertFalse(repo.validatePattern("87654")) }
        val reopened = PreferencesRepository(context)
        assertTrue(reopened.credentialCooldownMs() in 1..30_000L)
        assertFalse(reopened.validatePattern("01258"))
    }
}
