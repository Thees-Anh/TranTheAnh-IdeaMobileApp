package com.pawquest.data.auth

import android.content.Context
import android.util.AtomicFile
import com.pawquest.data.security.KeystoreAesGcm
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest

/**
 * Keystore-backed AES-256-GCM, atomic writes, excluded from Android backup. No passwords stored.
 * Sessions written by earlier versions (default 128-bit Keystore key, unversioned file) are
 * re-encrypted under the 256-bit key on first load and the old file and key are removed.
 */
class EncryptedSessionManager(context: Context, projectUrl: String) : SessionManager {
    private val projectId = MessageDigest.getInstance("SHA-256").digest(projectUrl.toByteArray())
        .take(12).joinToString("") { "%02x".format(it) }
    private val legacyAlias = "pawquest.supabase.$projectId"
    private val crypto = KeystoreAesGcm("pawquest.supabase.v2.$projectId")
    private val file = AtomicFile(File(context.noBackupFilesDir, "supabase-session-v2-$projectId.bin"))
    private val legacyFile = AtomicFile(File(context.noBackupFilesDir, "supabase-session-$projectId.bin"))
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private fun write(session: UserSession) {
        val bytes = crypto.encrypt(json.encodeToString(session).toByteArray(Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
        val stream = file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) }
        catch (error: Exception) { file.failWrite(stream); throw error }
    }

    private fun decode(source: AtomicFile, cipher: KeystoreAesGcm): UserSession {
        val stored = source.openRead().use { it.readBytes().toString(Charsets.UTF_8) }
        return json.decodeFromString(cipher.decrypt(stored).toString(Charsets.UTF_8))
    }

    private fun removeLegacy() {
        legacyFile.delete()
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(legacyAlias) }
    }

    override suspend fun saveSession(session: UserSession) = withContext(Dispatchers.IO) {
        lock.withLock { write(session); removeLegacy() }
    }

    override suspend fun loadSession(): UserSession = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                if (file.baseFile.exists()) decode(file, crypto)
                else decode(legacyFile, KeystoreAesGcm(legacyAlias)).also { write(it); removeLegacy() }
            } catch (_: Exception) {
                // Missing/corrupt data or an invalidated Keystore key requires a new login.
                file.delete()
                removeLegacy()
                throw NoSessionFoundException()
            }
        }
    }

    override suspend fun deleteSession() = withContext(Dispatchers.IO) {
        lock.withLock { file.delete(); removeLegacy() }
    }
}
