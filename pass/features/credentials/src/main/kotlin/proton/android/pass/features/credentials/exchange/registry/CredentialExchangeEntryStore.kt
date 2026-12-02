/*
 * Copyright (c) 2026 Proton AG
 * This file is part of Proton AG and Proton Pass.
 *
 * Proton Pass is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Pass is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Pass.  If not, see <https://www.gnu.org/licenses/>.
 */

package proton.android.pass.features.credentials.exchange.registry

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import proton.android.pass.domain.UserId
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject

/**
 * Keeps the secret identifier registered for each account's export entry.
 *
 * The system hands the identifier of the selected entry back to the export activity, which only
 * proceeds when it matches one registered here. That rejects requests crafted by other apps.
 */
internal interface CredentialExchangeEntryStore {

    fun getOrCreateEntryId(userId: UserId): String

    fun findUserId(entryId: String): UserId?

    fun retainOnly(userIds: Set<UserId>)

}

internal class CredentialExchangeEntryStoreImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : CredentialExchangeEntryStore {

    private val preferences: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val secureRandom: SecureRandom by lazy { SecureRandom() }

    @Synchronized
    override fun getOrCreateEntryId(userId: UserId): String {
        val key = keyFor(userId)
        preferences.getString(key, null)?.let { existing -> return existing }

        val entryId = generateEntryId()
        preferences.edit().putString(key, entryId).apply()
        return entryId
    }

    override fun findUserId(entryId: String): UserId? {
        val candidate = entryId.toByteArray()
        return preferences.all.entries
            .firstOrNull { (key, value) ->
                key.startsWith(KEY_PREFIX) &&
                    value is String &&
                    MessageDigest.isEqual(value.toByteArray(), candidate)
            }
            ?.key
            ?.removePrefix(KEY_PREFIX)
            ?.let(::UserId)
    }

    @Synchronized
    override fun retainOnly(userIds: Set<UserId>) {
        val keysToKeep = userIds.map(::keyFor).toSet()
        val staleKeys = preferences.all.keys.filter { key -> key.startsWith(KEY_PREFIX) && key !in keysToKeep }
        if (staleKeys.isEmpty()) return

        val editor = preferences.edit()
        staleKeys.forEach { key -> editor.remove(key) }
        editor.apply()
    }

    private fun keyFor(userId: UserId): String = "$KEY_PREFIX${userId.id}"

    private fun generateEntryId(): String = ByteArray(ENTRY_ID_SIZE_BYTES)
        .also(secureRandom::nextBytes)
        .let { bytes -> Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING) }

    private companion object {

        private const val PREFS_NAME = "credential_exchange_entries"

        private const val KEY_PREFIX = "entry_"

        private const val ENTRY_ID_SIZE_BYTES = 32

    }

}
