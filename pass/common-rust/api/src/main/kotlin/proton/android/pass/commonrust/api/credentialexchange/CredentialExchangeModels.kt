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

package proton.android.pass.commonrust.api.credentialexchange

import kotlinx.datetime.Instant
import proton.android.pass.domain.VaultProperties

data class CredentialExchangeExportRequest(
    val vaults: List<CredentialExchangeExportVault>,
    val exporterRpId: String,
    val exporterDisplayName: String,
    val timestamp: Instant,
    val allowedTypes: Set<CredentialExchangeType>
)

data class CredentialExchangeExportVault(
    val properties: VaultProperties,
    val items: List<CredentialExchangeExportItem>
)

/**
 * An item to export.
 *
 * [serializedContent] holds the decrypted item protobuf. Callers own the array and are expected to
 * wipe it once the export has completed.
 */
data class CredentialExchangeExportItem(
    val serializedContent: ByteArray,
    val createTime: Instant,
    val modificationTime: Instant,
    val isPinned: Boolean
) {

    override fun equals(other: Any?): Boolean = other is CredentialExchangeExportItem &&
        serializedContent.contentEquals(other.serializedContent) &&
        createTime == other.createTime &&
        modificationTime == other.modificationTime &&
        isPinned == other.isPinned

    override fun hashCode(): Int {
        var result = serializedContent.contentHashCode()
        result = 31 * result + createTime.hashCode()
        result = 31 * result + modificationTime.hashCode()
        result = 31 * result + isPinned.hashCode()
        return result
    }

}

data class CredentialExchangeExportResult(
    val payload: String,
    val exportedItemCount: Int,
    val skippedItemCount: Int,
    val warnings: List<CredentialExchangeWarning>
)

data class CredentialExchangeImportOptions(
    val allowTotp: Boolean,
    val allowPasskeys: Boolean
)

data class CredentialExchangeImportResult(
    val vaults: List<CredentialExchangeImportedVault>,
    val skippedItemCount: Int,
    val warnings: List<CredentialExchangeWarning>
)

data class CredentialExchangeImportedVault(
    val properties: VaultProperties?,
    val items: List<CredentialExchangeImportedItem>
)

/**
 * An imported item, already converted to the Proton Pass item protobuf with a fresh item UUID.
 */
data class CredentialExchangeImportedItem(val serializedContent: ByteArray) {

    override fun equals(other: Any?): Boolean = other is CredentialExchangeImportedItem &&
        serializedContent.contentEquals(other.serializedContent)

    override fun hashCode(): Int = serializedContent.contentHashCode()

}

data class CredentialExchangeWarning(
    val itemTitle: String?,
    val message: String,
    val kind: Kind
) {

    enum class Kind {
        UnsupportedCredential,
        UnsupportedItemType,
        PartialFieldMapping,
        MalformedInput
    }

}
