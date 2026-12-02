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

import proton.android.pass.data.api.usecases.credentialexchange.CredentialExchangeImportSummary
import proton.android.pass.data.api.usecases.credentialexchange.ImportCredentialsFromCxf
import proton.android.pass.domain.UserId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeImportCredentialsFromCxf @Inject constructor() : ImportCredentialsFromCxf {

    private var result: Result<CredentialExchangeImportSummary> = Result.success(
        CredentialExchangeImportSummary(
            importedItemCount = 0,
            failedItemCount = 0,
            skippedItemCount = 0,
            createdVaultCount = 0
        )
    )

    private val memory: MutableList<Payload> = mutableListOf()

    fun setResult(value: Result<CredentialExchangeImportSummary>) {
        result = value
    }

    fun getMemory(): List<Payload> = memory

    override suspend fun invoke(
        userId: UserId,
        payload: String,
        sourceName: String
    ): CredentialExchangeImportSummary {
        memory.add(Payload(userId = userId, payload = payload, sourceName = sourceName))
        return result.getOrThrow()
    }

    data class Payload(
        val userId: UserId,
        val payload: String,
        val sourceName: String
    )

}
