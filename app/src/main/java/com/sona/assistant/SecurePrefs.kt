package com.sona.assistant

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Android Keystore-backed encrypted storage. A second encrypted slot (backup) uses its own
 *  file and Keystore key, so reminders can keep an encrypted copy if the main slot fails. */
object SecurePrefs {
    private const val FILE = "sona_secure"
    private const val ALIAS = "sona_key_v1"
    private const val BACKUP_FILE = "sona_secure_backup"
    private const val BACKUP_ALIAS = "sona_key_backup_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun sp(c: Context): SharedPreferences = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun backupSp(c: Context): SharedPreferences = c.getSharedPreferences(BACKUP_FILE, Context.MODE_PRIVATE)

    private fun secretKey(alias: String): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun putIn(prefs: SharedPreferences, alias: String, name: String, value: String): Boolean {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(alias))
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val data = Base64.encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            prefs.edit().putString("enc_$name", "$iv:$data").apply()
            true
        } catch (_: Exception) {
            // Encryption failed. Store nothing here; the caller must not write plaintext.
            false
        }
    }

    private fun getFrom(prefs: SharedPreferences, alias: String, name: String): String? {
        val raw = prefs.getString("enc_$name", null)?.takeIf { it.isNotBlank() && it.contains(":") } ?: return null
        return try {
            val parts = raw.split(":", limit = 2)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey(alias),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun put(c: Context, name: String, value: String): Boolean = putIn(sp(c), ALIAS, name, value)

    fun get(c: Context, name: String): String? = getFrom(sp(c), ALIAS, name)

    fun remove(c: Context, name: String) {
        sp(c).edit().remove("enc_$name").apply()
    }

    // --- Encrypted backup slot (separate file and Keystore key) ---

    fun putBackup(c: Context, name: String, value: String): Boolean = putIn(backupSp(c), BACKUP_ALIAS, name, value)

    fun getBackup(c: Context, name: String): String? = getFrom(backupSp(c), BACKUP_ALIAS, name)

    fun removeBackup(c: Context, name: String) {
        backupSp(c).edit().remove("enc_$name").apply()
    }

    // --- Personal facts (e.g. "my mother is Rina"), stored encrypted like keys ---
    fun putFact(c: Context, relation: String, name: String): Boolean = put(c, "fact_$relation", name)

    fun getFact(c: Context, relation: String): String? = get(c, "fact_$relation")?.takeIf { it.isNotBlank() }

    fun removeFact(c: Context, relation: String) = remove(c, "fact_$relation")

    /** Removes every encrypted fact slot, including old slots that no longer decrypt. */
    fun clearFacts(c: Context) {
        val e = sp(c).edit()
        sp(c).all.keys.filter { it.startsWith("enc_fact_") }.forEach { e.remove(it) }
        e.apply()
    }

    /** All encrypted facts, keyed by bare relation (no "fact_" prefix). */
    fun allFacts(c: Context): Map<String, String> {
        val out = mutableMapOf<String, String>()
        sp(c).all.forEach { (k, v) ->
            if (k.startsWith("enc_fact_")) {
                val relation = k.removePrefix("enc_fact_")
                getFact(c, relation)?.let { out[relation] = it }
            }
        }
        return out
    }
}
