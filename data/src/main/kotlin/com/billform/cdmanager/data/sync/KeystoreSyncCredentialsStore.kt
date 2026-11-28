package com.billform.cdmanager.data.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.billform.cdmanager.domain.model.SyncCredentialsSummary
import com.billform.cdmanager.domain.model.WebDavCredentials
import com.billform.cdmanager.domain.port.SyncCredentialsStore
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.syncCredentialsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "sync_credentials")

/**
 * 云同步凭据存储：应用密码经 Android Keystore 的 AES/GCM 密钥加密后落盘。
 *
 * 密文与 IV 存于 DataStore；密钥不出 Keystore，因此应用备份中不含可解密的密码。
 */
class KeystoreSyncCredentialsStore(
    private val context: Context,
) : SyncCredentialsStore {

    override suspend fun current(): WebDavCredentials? {
        val preferences = context.syncCredentialsDataStore.data.first()

        val serverUrl = preferences[KEY_SERVER_URL]?.takeIf { it.isNotBlank() } ?: return null
        val username = preferences[KEY_USERNAME].orEmpty()
        val cipherText = preferences[KEY_PASSWORD_CIPHER] ?: return null
        val iv = preferences[KEY_PASSWORD_IV] ?: return null

        val password = decrypt(cipherText, iv) ?: return null
        return WebDavCredentials(serverUrl = serverUrl, username = username, appPassword = password)
    }

    override fun observeSummary(): Flow<SyncCredentialsSummary> =
        context.syncCredentialsDataStore.data
            .map { preferences ->
                val serverUrl = preferences[KEY_SERVER_URL]?.takeIf { it.isNotBlank() }
                if (serverUrl == null || preferences[KEY_PASSWORD_CIPHER] == null) {
                    SyncCredentialsSummary.NOT_CONFIGURED
                } else {
                    SyncCredentialsSummary(
                        configured = true,
                        serverUrl = serverUrl,
                        username = preferences[KEY_USERNAME].orEmpty(),
                    )
                }
            }

    override suspend fun save(credentials: WebDavCredentials) {
        val encrypted = encrypt(credentials.appPassword)
        context.syncCredentialsDataStore.edit { preferences ->
            preferences[KEY_SERVER_URL] = credentials.serverUrl
            preferences[KEY_USERNAME] = credentials.username
            preferences[KEY_PASSWORD_CIPHER] = encrypted.cipherText
            preferences[KEY_PASSWORD_IV] = encrypted.iv
        }
    }

    override suspend fun clear() {
        context.syncCredentialsDataStore.edit { it.clear() }
    }

    private class Encrypted(val cipherText: String, val iv: String)

    private fun encrypt(plainText: String): Encrypted {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val cipherText = cipher.doFinal(plainText.toByteArray())
        return Encrypted(
            cipherText = Base64.encodeToString(cipherText, Base64.NO_WRAP),
            iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
        )
    }

    /** 解密失败（例如密钥被系统失效）视为未配置，由用户重新填写。 */
    private fun decrypt(cipherText: String, iv: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, Base64.decode(iv, Base64.NO_WRAP)),
        )
        String(cipher.doFinal(Base64.decode(cipherText, Base64.NO_WRAP)))
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "cdmanager_sync_credentials"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128

        val KEY_SERVER_URL = stringPreferencesKey("server_url")
        val KEY_USERNAME = stringPreferencesKey("username")
        val KEY_PASSWORD_CIPHER = stringPreferencesKey("password_cipher")
        val KEY_PASSWORD_IV = stringPreferencesKey("password_iv")
    }
}
