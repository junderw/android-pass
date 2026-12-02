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

package proton.android.pass.features.credentials.exchange.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import proton.android.pass.features.credentials.exchange.registry.CredentialExchangeEntryStore
import proton.android.pass.features.credentials.exchange.registry.CredentialExchangeEntryStoreImpl
import proton.android.pass.features.credentials.exchange.registry.CredentialExchangeRegistry
import proton.android.pass.features.credentials.exchange.registry.CredentialExchangeRegistryImpl
import javax.inject.Singleton

@[Module InstallIn(SingletonComponent::class)]
internal abstract class CredentialExchangeModule {

    @[Binds Singleton]
    internal abstract fun bindCredentialExchangeEntryStore(
        impl: CredentialExchangeEntryStoreImpl
    ): CredentialExchangeEntryStore

    @[Binds Singleton]
    internal abstract fun bindCredentialExchangeRegistry(
        impl: CredentialExchangeRegistryImpl
    ): CredentialExchangeRegistry

}
