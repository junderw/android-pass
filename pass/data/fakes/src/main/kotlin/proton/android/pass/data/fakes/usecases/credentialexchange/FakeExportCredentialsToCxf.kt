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

package proton.android.pass.data.fakes.usecases.credentialexchange

import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeExportResult
import proton.android.pass.commonrust.api.credentialexchange.CredentialExchangeType
import proton.android.pass.data.api.usecases.credentialexchange.ExportCredentialsToCxf
import proton.android.pass.domain.UserId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeExportCredentialsToCxf @Inject constructor() : ExportCredentialsToCxf {

    private var result: Result<CredentialExchangeExportResult> = Result.success(
        CredentialExchangeExportResult(
            payload = "{}",
            exportedItemCount = 0,
            skippedItemCount = 0,
            warnings = emptyList()
        )
    )

    private val memory: MutableList<Pair<UserId, Set<CredentialExchangeType>>> = mutableListOf()

    fun setResult(value: Result<CredentialExchangeExportResult>) {
        result = value
    }

    fun getMemory(): List<Pair<UserId, Set<CredentialExchangeType>>> = memory

    override suspend fun invoke(
        userId: UserId,
        credentialTypes: Set<CredentialExchangeType>
    ): CredentialExchangeExportResult {
        memory.add(userId to credentialTypes)
        return result.getOrThrow()
    }

}
