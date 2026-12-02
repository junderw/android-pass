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

package proton.android.pass.data.impl.usecases.credentialexchange

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportOptions
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportedVault
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeSerializer
import proton.android.pass.crypto.api.context.EncryptionContextProvider
import proton.android.pass.data.api.repositories.ImportItemContent
import proton.android.pass.data.api.repositories.ItemRepository
import proton.android.pass.data.api.usecases.CreateVault
import proton.android.pass.data.api.usecases.ObserveVaults
import proton.android.pass.data.api.usecases.capabilities.CanCreateVault
import proton.android.pass.data.api.usecases.credentialexchange.CredentialExchangeImportSummary
import proton.android.pass.data.api.usecases.credentialexchange.GetCredentialExchangePolicy
import proton.android.pass.data.api.usecases.credentialexchange.ImportCredentialsFromCxf
import proton.android.pass.data.api.usecases.credentialexchange.NoVaultAvailableForImportException
import proton.android.pass.data.api.usecases.defaultvault.ObserveDefaultVault
import proton.android.pass.domain.ShareColor
import proton.android.pass.domain.ShareIcon
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareRole
import proton.android.pass.domain.UserId
import proton.android.pass.domain.Vault
import proton.android.pass.domain.VaultProperties
import proton.android.pass.domain.entity.NewVault
import proton.android.pass.log.api.PassLogger
import javax.inject.Inject

class ImportCredentialsFromCxfImpl @Inject constructor(
    private val getCredentialExchangePolicy: GetCredentialExchangePolicy,
    private val credentialExchangeSerializer: CredentialExchangeSerializer,
    private val canCreateVault: CanCreateVault,
    private val createVault: CreateVault,
    private val observeVaults: ObserveVaults,
    private val observeDefaultVault: ObserveDefaultVault,
    private val itemRepository: ItemRepository,
    private val encryptionContextProvider: EncryptionContextProvider,
    private val appDispatchers: AppDispatchers
) : ImportCredentialsFromCxf {

    override suspend fun invoke(
        userId: UserId,
        payload: String,
        sourceName: String
    ): CredentialExchangeImportSummary {
        val policy = getCredentialExchangePolicy(userId)
        val parsed = withContext(appDispatchers.default) {
            credentialExchangeSerializer.import(
                payload = payload,
                options = CredentialExchangeImportOptions(
                    allowTotp = policy.canStoreTotp,
                    allowPasskeys = policy.canStorePasskeys
                )
            )
        }

        var importedItemCount = 0
        var failedItemCount = 0
        var createdVaultCount = 0
        var fallbackShareId: ShareId? = null

        try {
            groupByVaultName(parsed.vaults, sourceName).forEach { (vaultName, importedVaults) ->
                val createdShareId = createVaultIfAllowed(
                    userId = userId,
                    name = vaultName,
                    properties = importedVaults.firstNotNullOfOrNull { it.properties }
                )
                if (createdShareId != null) createdVaultCount++

                val destination = createdShareId
                    ?: fallbackShareId
                    ?: resolveFallbackShareId(userId).also { fallbackShareId = it }

                val result = itemRepository.importItems(
                    userId = userId,
                    shareId = destination,
                    items = importedVaults
                        .flatMap { it.items }
                        .map { item -> ImportItemContent(serializedContent = item.serializedContent) }
                )
                importedItemCount += result.importedItemIds.size
                failedItemCount += result.failedItemCount
            }
        } finally {
            parsed.vaults.forEach { vault -> vault.items.forEach { item -> item.serializedContent.fill(0) } }
        }

        return CredentialExchangeImportSummary(
            importedItemCount = importedItemCount,
            failedItemCount = failedItemCount,
            skippedItemCount = parsed.skippedItemCount,
            createdVaultCount = createdVaultCount
        )
    }

    private fun groupByVaultName(
        vaults: List<CredentialExchangeImportedVault>,
        sourceName: String
    ): Map<String, List<CredentialExchangeImportedVault>> = vaults
        .filter { it.items.isNotEmpty() }
        .groupBy { vault ->
            vault.properties
                ?.name
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: sourceName
        }

    private suspend fun createVaultIfAllowed(
        userId: UserId,
        name: String,
        properties: VaultProperties?
    ): ShareId? {
        if (!canCreateVault(userId).first()) return null

        val newVault = encryptionContextProvider.withEncryptionContext {
            NewVault(
                name = encrypt(name.take(MAX_VAULT_NAME_LENGTH)),
                description = encrypt(properties?.description.orEmpty()),
                icon = properties?.icon ?: ShareIcon.Icon1,
                color = properties?.color ?: ShareColor.Color1
            )
        }

        return safeRunCatching { createVault(userId = userId, vault = newVault).id }
            .onFailure { error ->
                PassLogger.w(TAG, "Could not create a vault for imported items")
                PassLogger.w(TAG, error)
            }
            .getOrNull()
    }

    private suspend fun resolveFallbackShareId(userId: UserId): ShareId {
        val defaultVault = observeDefaultVault().first().value()?.vault?.vault
        if (defaultVault != null && defaultVault.userId == userId && defaultVault.canWrite()) {
            return defaultVault.shareId
        }

        val vaults = observeVaults(userId = userId, includeHidden = false).first()
        val destination = vaults.firstOrNull { it.isOwned && it.canWrite() }
            ?: vaults.firstOrNull { it.canWrite() }
            ?: throw NoVaultAvailableForImportException()

        return destination.shareId
    }

    private fun Vault.canWrite(): Boolean = role == ShareRole.Admin || role == ShareRole.Write

    private companion object {

        private const val TAG = "ImportCredentialsFromCxf"

        private const val MAX_VAULT_NAME_LENGTH = 100

    }

}
