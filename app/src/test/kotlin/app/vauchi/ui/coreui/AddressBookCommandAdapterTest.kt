// SPDX-FileCopyrightText: 2026 Mattia Egloff <mattia.egloff@pm.me>
// SPDX-License-Identifier: GPL-3.0-or-later

package app.vauchi.ui.coreui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.vauchi.contract.Command
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
class AddressBookCommandAdapterTest {
    // @internal
    @Test
    fun missingPermissionReturnsCanonicalEventJson() {
        val events = mutableListOf<String>()
        val adapter =
            AddressBookCommandAdapter(
                ApplicationProvider.getApplicationContext<Application>(),
                Executor(Runnable::run),
                onEventJson = {
                    events.add(it)
                    true
                },
            )

        assertEquals(false, adapter.hasPermission())
        assertEquals(
            true,
            adapter.execute(Command.UpsertAddressBookContact("c1", "Bob", emptyList())),
        )
        assertEquals(listOf("{\"PermissionRequired\":{\"transport\":\"contacts\"}}"), events)

        adapter.close()
        assertEquals(false, adapter.hasPermission())
    }
}
