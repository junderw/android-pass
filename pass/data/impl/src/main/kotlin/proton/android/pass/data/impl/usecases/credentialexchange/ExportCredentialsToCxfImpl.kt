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
import kotlinx.datetime.Clock
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportItem
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportRequest
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportResult
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportVault
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeSerializer
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeType
import proton.android.pass.crypto.api.context.EncryptionContextProvider
import proton.android.pass.data.api.repositories.ItemRepository
import proton.android.pass.data.api.usecases.ItemTypeFilter
import proton.android.pass.data.api.usecases.ObserveVaults
import proton.android.pass.data.api.usecases.credentialexchange.ExportCredentialsToCxf
import proton.android.pass.domain.ItemEncrypted
import proton.android.pass.domain.ItemState
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareSelection
import proton.android.pass.domain.UserId
import proton.android.pass.domain.VaultProperties
import javax.inject.Inject

class ExportCredentialsToCxfImpl @Inject constructor(
    private val observeVaults: ObserveVaults,
    private val itemRepository: ItemRepository,
    private val encryptionContextProvider: EncryptionContextProvider,
    private val credentialExchangeSerializer: CredentialExchangeSerializer,
    private val appDispatchers: AppDispatchers
) : ExportCredentialsToCxf {

    override suspend fun invoke(
        userId: UserId,
        credentialTypes: Set<CredentialExchangeType>
    ): CredentialExchangeExportResult = withContext(appDispatchers.default) {
        val vaults = observeVaults(userId = userId, includeHidden = true).first()
        val itemsByShare = getActiveItemsByShare(userId, vaults.map { it.shareId })

        val exportVaults = encryptionContextProvider.withEncryptionContext {
            vaults.map { vault ->
                CredentialExchangeExportVault(
                    properties = VaultProperties(
                        name = vault.name,
                        description = "",
                        icon = vault.icon,
                        color = vault.color
                    ),
                    items = itemsByShare[vault.shareId].orEmpty().map { item ->
                        CredentialExchangeExportItem(
                            serializedContent = decrypt(item.content),
                            createTime = item.createTime,
                            modificationTime = item.modificationTime,
                            isPinned = item.isPinned
                        )
                    }
                )
            }
        }

        try {
            credentialExchangeSerializer.export(
                CredentialExchangeExportRequest(
                    vaults = exportVaults,
                    exporterRpId = EXPORTER_RP_ID,
                    exporterDisplayName = EXPORTER_DISPLAY_NAME,
                    timestamp = Clock.System.now(),
                    allowedTypes = credentialTypes
                )
            )
        } finally {
            exportVaults.forEach { vault -> vault.items.forEach { item -> item.serializedContent.fill(0) } }
        }
    }

    private suspend fun getActiveItemsByShare(
        userId: UserId,
        shareIds: List<ShareId>
    ): Map<ShareId, List<ItemEncrypted>> {
        if (shareIds.isEmpty()) return emptyMap()

        return itemRepository.observeEncryptedItems(
            userId = userId,
            shareSelection = ShareSelection.Shares(shareIds),
            itemState = ItemState.Active,
            itemTypeFilter = ItemTypeFilter.All,
            itemFlags = emptyMap(),
            includeHidden = true
        )
            .first()
            .groupBy { it.shareId }
    }

    private companion object {

        private const val EXPORTER_RP_ID = "proton.me"

        private const val EXPORTER_DISPLAY_NAME = "Proton Pass"

    }

}
