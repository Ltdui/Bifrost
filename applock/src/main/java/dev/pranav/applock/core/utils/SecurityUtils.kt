package dev.pranav.applock.core.utils

import android.util.Base64
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import dev.pranav.applock.core.utils.SecurityUtils.MAX_PASSWORD_LENGTH
import java.security.MessageDigest
import java.security.SecureRandom

object SecurityUtils {

    private const val HASH_ALGORITHM = "SHA-256"
    private const val SALT_LENGTH = 16
    const val MAX_PASSWORD_LENGTH = 64

    /**
     * Sanitizes the input string by filtering out control characters and null bytes.
     * Also limits the length to [MAX_PASSWORD_LENGTH].
     */
    fun sanitizePassword(input: String): String {
        return input
            .filter { it.code >= 32 && it.code != 127 }
            .take(MAX_PASSWORD_LENGTH)
    }

    /**
     * Generates a random cryptographic salt.
     */
    fun generateSalt(): ByteArray {
        return ByteArray(SALT_LENGTH).also { salt ->
            SecureRandom().nextBytes(salt)
        }
    }

    private const val V2 = "v2"
    private const val KEY_ALIAS = "byfrost_lock_hmac_v2"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    @Synchronized
    private fun deviceKey(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        check(create) { "Credential key unavailable" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
            .apply { init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setDigests(KeyProperties.DIGEST_SHA256).setKeySize(256).build()) }.generateKey()
    }

    private fun derive(value: String, salt: ByteArray, create: Boolean): ByteArray {
        val key = deviceKey(create)
        val mac = Mac.getInstance("HmacSHA256").apply { init(key) }
        val derived = mac.doFinal(sanitizePassword(value).toByteArray(Charsets.UTF_8))
        val secret = Base64.encodeToString(derived, Base64.NO_WRAP).toCharArray()
        derived.fill(0)
        val spec = PBEKeySpec(secret, salt, ITERATIONS, KEY_BITS)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword(); secret.fill('\u0000') }
    }

    fun protectCredential(value: String): String {
        val salt = generateSalt()
        return "$V2:${Base64.encodeToString(salt, Base64.NO_WRAP)}:${Base64.encodeToString(derive(value, salt, true), Base64.NO_WRAP)}"
    }

    fun isProtectedCredential(value: String) = value.startsWith("$V2:")

    fun verifyProtectedCredential(value: String, stored: String): Boolean = runCatching {
        val parts = stored.split(':')
        require(parts.size == 3 && parts[0] == V2)
        val salt = Base64.decode(parts[1], Base64.NO_WRAP)
        val expected = Base64.decode(parts[2], Base64.NO_WRAP)
        require(salt.size == SALT_LENGTH && expected.size == KEY_BITS / 8)
        MessageDigest.isEqual(derive(value, salt, false), expected)
    }.getOrDefault(false)

    fun hashPassword(password: String): String {
        return hashPassword(password, generateSalt())
    }

    /**
     * Hashes the password using SHA-256 with the provided salt.
     * Returns a Base64 encoded string containing the salt and the hash.
     * Format: salt:hash
     */
    fun hashPassword(password: String, salt: ByteArray): String {
        val sanitizedPassword = sanitizePassword(password)

        val md = MessageDigest.getInstance(HASH_ALGORITHM)
        md.update(salt)
        val hash = md.digest(sanitizedPassword.toByteArray(Charsets.UTF_8))

        val saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP)

        return "$saltBase64:$hashBase64"
    }

    fun isSaltedHash(value: String): Boolean {
        val parts = value.split(":")
        if (parts.size != 2) return false

        return try {
            Base64.decode(parts[0], Base64.NO_WRAP).size == SALT_LENGTH &&
                Base64.decode(parts[1], Base64.NO_WRAP).size == 32
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Verifies an input password against a stored salted hash string.
     */
    fun verifyPassword(inputPassword: String, storedSaltedHash: String): Boolean {
        return try {
            val parts = storedSaltedHash.split(":")
            if (parts.size != 2) return false

            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expectedHash = Base64.decode(parts[1], Base64.NO_WRAP)

            val sanitizedInput = sanitizePassword(inputPassword)

            val md = MessageDigest.getInstance(HASH_ALGORITHM)
            md.update(salt)
            val actualHash = md.digest(sanitizedInput.toByteArray(Charsets.UTF_8))

            MessageDigest.isEqual(actualHash, expectedHash)
        } catch (_: Exception) {
            false
        }
    }
}