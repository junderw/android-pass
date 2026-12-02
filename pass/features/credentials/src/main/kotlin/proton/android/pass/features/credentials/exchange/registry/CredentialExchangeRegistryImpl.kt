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
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.credentials.providerevents.ProviderEventsManager
import androidx.credentials.providerevents.exception.ClearExportProviderConfigurationException
import androidx.credentials.providerevents.exception.RegisterExportProviderConfigurationException
import androidx.credentials.providerevents.transfer.ClearExportRequest
import androidx.credentials.providerevents.transfer.ExportEntry
import androidx.credentials.providerevents.transfer.RegisterExportRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import proton.android.pass.appconfig.api.AppConfig
import proton.android.pass.appconfig.api.BuildFlavor.Companion.supportCredentialTransfer
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.data.api.usecases.ObserveReadyAccounts
import proton.android.pass.data.api.usecases.ObserveUser
import proton.android.pass.domain.UserId
import proton.android.pass.domain.account.Account
import proton.android.pass.domain.account.User
import proton.android.pass.features.credentials.exchange.shared.CredentialExchangeTypes
import proton.android.pass.log.api.PassLogger
import proton.android.pass.preferences.FeatureFlag
import proton.android.pass.preferences.FeatureFlagsPreferencesRepository
import javax.inject.Inject

internal class CredentialExchangeRegistryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val appConfig: AppConfig,
    private val observeReadyAccounts: ObserveReadyAccounts,
    private val observeUser: ObserveUser,
    private val featureFlagsRepository: FeatureFlagsPreferencesRepository,
    private val entryStore: CredentialExchangeEntryStore,
    private val appDispatchers: AppDispatchers
) : CredentialExchangeRegistry {

    private val providerEventsManager: ProviderEventsManager by lazy { ProviderEventsManager.create(context) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun start(scope: CoroutineScope) {
        if (!appConfig.flavor.supportCredentialTransfer()) {
            PassLogger.i(TAG, "Credential transfer is not supported by this build")
            return
        }

        observeReadyAccounts()
            .flatMapLatest { accounts -> observeExportAccounts(accounts) }
            .distinctUntilChanged()
            .onEach { accounts ->
                safeRunCatching { syncEntries(accounts) }
                    .onFailure { error -> logSyncFailure(error) }
            }
            .catch { error ->
                PassLogger.w(TAG, "Stopped syncing credential export entries")
                PassLogger.w(TAG, error)
            }
            .launchIn(scope)
    }

    private fun observeExportAccounts(accounts: List<Account>): Flow<List<ExportAccount>> {
        if (accounts.isEmpty()) return flowOf(emptyList())

        val accountFlows = accounts.map { account ->
            combine(
                featureFlagsRepository.get<Boolean>(FeatureFlag.PASS_CREDENTIAL_EXCHANGE, account.userId),
                // The entry label is cosmetic, so a user that cannot be loaded must not stop the sync
                observeUser(account.userId).catch { emit(null) }
            ) { isEnabled, user ->
                if (isEnabled) account.toExportAccount(user) else null
            }
        }
        return combine(accountFlows) { exportAccounts -> exportAccounts.filterNotNull() }
    }

    private suspend fun syncEntries(accounts: List<ExportAccount>) = withContext(appDispatchers.io) {
        entryStore.retainOnly(accounts.map { it.userId }.toSet())

        if (accounts.isEmpty()) {
            providerEventsManager.clearExport(ClearExportRequest())
            PassLogger.i(TAG, "Cleared credential export entries")
            return@withContext
        }

        val icon = loadProviderIcon()
        val entries = accounts.map { account ->
            ExportEntry(
                id = entryStore.getOrCreateEntryId(account.userId),
                accountDisplayName = PROVIDER_NAME,
                userDisplayName = account.displayName,
                icon = icon,
                supportedCredentialTypes = CredentialExchangeTypes.exportTypes
            )
        }
        providerEventsManager.registerExport(RegisterExportRequest.create(context, entries))
        PassLogger.i(TAG, "Registered ${entries.size} credential export entries")
    }

    private fun loadProviderIcon(): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(context.applicationInfo)
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun logSyncFailure(error: Throwable) {
        when (error) {
            // Builds without Google Play services have no credential transfer provider
            is RegisterExportProviderConfigurationException,
            is ClearExportProviderConfigurationException -> {
                PassLogger.i(TAG, "Credential transfer is not available on this device")
            }

            else -> {
                PassLogger.w(TAG, "Could not sync credential export entries")
                PassLogger.w(TAG, error)
            }
        }
    }

    private fun Account.toExportAccount(user: User?): ExportAccount = ExportAccount(
        userId = userId,
        displayName = user?.email ?: user?.displayName ?: username ?: PROVIDER_NAME
    )

    private data class ExportAccount(
        val userId: UserId,
        val displayName: String
    )

    private companion object {

        private const val TAG = "CredentialExchangeRegistry"

        private const val PROVIDER_NAME = "Proton Pass"

        private const val ICON_SIZE_PX = 32

    }

}
