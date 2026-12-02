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

/**
 * Converts Proton Pass items to and from the FIDO Credential Exchange Format (CXF).
 *
 * The conversion itself lives in the shared Rust library. On Android the operating system moves the
 * payload between apps over a content URI, so the CXF JSON is exchanged directly and the CXP
 * (HPKE) envelope is not used.
 */
interface CredentialExchangeSerializer {

    /**
     * Builds a CXF payload containing only the credentials of [CredentialExchangeExportRequest.allowedTypes].
     */
    fun export(request: CredentialExchangeExportRequest): CredentialExchangeExportResult

    /**
     * Parses a CXF payload. Credentials that [options] disallow are removed.
     */
    fun import(payload: String, options: CredentialExchangeImportOptions): CredentialExchangeImportResult

}
