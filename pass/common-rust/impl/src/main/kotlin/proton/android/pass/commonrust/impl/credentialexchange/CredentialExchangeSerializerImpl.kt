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

package proton.android.pass.commonrust.impl.credentialexchange

import proton.android.pass.commonrust.CxfSerialization
import proton.android.pass.commonrust.ProtonPassSerialization
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportItem
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportRequest
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportResult
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportOptions
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportResult
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportedItem
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeImportedVault
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeSerializer
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeWarning
import proton.android.pass.commonrust.impl.toLibraryVaultData
import proton.android.pass.commonrust.impl.toVaultProperties
import proton.android.pass.log.api.PassLogger
import java.util.UUID
import javax.inject.Inject
import proton.android.pass.common.CxfExportInput as LibraryCxfExportInput
import proton.android.pass.common.CxfVaultWithItems as LibraryCxfVaultWithItems
import proton.android.pass.common.CxfWarning as LibraryCxfWarning
import proton.android.pass.common.CxfWarningKind as LibraryCxfWarningKind
import proton.android.pass.common.ItemMetadata as LibraryItemMetadata
import proton.android.pass.common.ItemWithMetadata as LibraryItemWithMetadata
import proton.android.pass.types.ItemData as LibraryItemData

class CredentialExchangeSerializerImpl @Inject constructor() : CredentialExchangeSerializer {

    private val serialization by lazy { ProtonPassSerialization() }

    private val cxf by lazy { CxfSerialization() }

    override fun export(request: CredentialExchangeExportRequest): CredentialExchangeExportResult {
        var unreadableItemCount = 0

        val vaults = request.vaults.mapNotNull { vault ->
            val items = vault.items.mapNotNull { item ->
                val itemData = deserializeOrNull(item.serializedContent)
                if (itemData == null) {
                    unreadableItemCount++
                    return@mapNotNull null
                }

                itemData.restrictToCredentialTypes(request.allowedTypes)
                    ?.let { restricted ->
                        LibraryItemWithMetadata(item = restricted, metadata = item.toLibraryMetadata())
                    }
            }

            items
                .takeIf { it.isNotEmpty() }
                ?.let { LibraryCxfVaultWithItems(vault = vault.properties.toLibraryVaultData(), items = it) }
        }

        if (unreadableItemCount > 0) {
            PassLogger.w(TAG, "Skipped $unreadableItemCount unreadable items while exporting")
        }

        val result = cxf.export(
            LibraryCxfExportInput(
                vaults = vaults,
                exporterRpId = request.exporterRpId,
                exporterDisplayName = request.exporterDisplayName,
                timestamp = request.timestamp.epochSeconds.toULong()
            )
        )

        return CredentialExchangeExportResult(
            payload = result.payload,
            exportedItemCount = vaults.sumOf { it.items.size },
            skippedItemCount = unreadableItemCount,
            warnings = result.warnings.map { it.toDomain() }
        )
    }

    override fun import(payload: String, options: CredentialExchangeImportOptions): CredentialExchangeImportResult {
        val result = cxf.import(payload)
        var skippedItemCount = 0

        val vaults = result.vaults.map { importedVault ->
            val items = importedVault.items.mapNotNull { itemData ->
                val sanitized = itemData.sanitizeForImport(options)
                if (sanitized == null) {
                    skippedItemCount++
                    return@mapNotNull null
                }

                // CXF items carry no Proton item UUID, so every imported item gets a new one
                val withUuid = sanitized.copy(itemUuid = UUID.randomUUID().toString())
                CredentialExchangeImportedItem(serializedContent = serialization.itemDataSerialize(withUuid))
            }

            CredentialExchangeImportedVault(
                properties = importedVault.vault?.toVaultProperties(),
                items = items
            )
        }

        return CredentialExchangeImportResult(
            vaults = vaults,
            skippedItemCount = skippedItemCount,
            warnings = result.warnings.map { it.toDomain() }
        )
    }

    private fun deserializeOrNull(bytes: ByteArray): LibraryItemData? =
        runCatching { serialization.itemDataDeserialize(bytes) }
            .onFailure { PassLogger.w(TAG, "Could not read item for export") }
            .getOrNull()

    private fun CredentialExchangeExportItem.toLibraryMetadata(): LibraryItemMetadata = LibraryItemMetadata(
        createdAt = createTime.epochSeconds.coerceAtLeast(0).toULong(),
        modifiedAt = modificationTime.epochSeconds.coerceAtLeast(0).toULong(),
        pinned = isPinned
    )

    private fun LibraryCxfWarning.toDomain(): CredentialExchangeWarning = CredentialExchangeWarning(
        itemTitle = itemTitle,
        message = message,
        kind = when (kind) {
            LibraryCxfWarningKind.UNSUPPORTED_CREDENTIAL -> CredentialExchangeWarning.Kind.UnsupportedCredential
            LibraryCxfWarningKind.UNSUPPORTED_ITEM_TYPE -> CredentialExchangeWarning.Kind.UnsupportedItemType
            LibraryCxfWarningKind.PARTIAL_FIELD_MAPPING -> CredentialExchangeWarning.Kind.PartialFieldMapping
            LibraryCxfWarningKind.MALFORMED_INPUT -> CredentialExchangeWarning.Kind.MalformedInput
        }
    )

    private companion object {

        private const val TAG = "CredentialExchangeSerializer"

    }

}
