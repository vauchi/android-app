// SPDX-FileCopyrightText: 2026 Mattia Egloff <mattia.egloff@pm.me>
// SPDX-License-Identifier: GPL-3.0-or-later

package app.vauchi.ui.coreui

import android.app.KeyguardManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.vauchi.contract.AddressBookField
import app.vauchi.contract.Command
import app.vauchi.data.OldStorageKeyProvider
import app.vauchi.data.VauchiPreferences
import app.vauchi.data.VauchiRepository
import app.vauchi.screenshots.FakeAndroidKeyStore
import app.vauchi.screenshots.HostCoreLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uniffi.vauchi_platform.PlatformAppEngine

private class FakeAddressBookCommandPort(
    var granted: Boolean,
) : AddressBookCommandPort {
    val commands = mutableListOf<Command>()

    override fun hasPermission(): Boolean = granted

    override fun execute(command: Command): Boolean {
        commands.add(command)
        return true
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [HostCoreLibrary.SDK])
class AddressBookCommandRoutingTest {
    private lateinit var context: Context
    private val engines = mutableListOf<PlatformAppEngine>()

    @Before
    fun setUp() {
        HostCoreLibrary.assumePresentInSharedSandbox()
        FakeAndroidKeyStore.install()
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(VauchiPreferences.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.filesDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(keyguard).setIsDeviceSecure(true)
    }

    @After
    fun tearDown() {
        engines.forEach(PlatformAppEngine::close)
        Dispatchers.resetMain()
    }

    // @scenario: contacts_management :: An opted-in contact update reaches the phone address book
    @Test
    fun permittedCommandsPreserveContactAndFieldValues() {
        val port = FakeAddressBookCommandPort(granted = true)
        val viewModel = viewModel(port)
        val fields = listOf(AddressBookFieldDTO("phone", "Mobile", "+41 79 000 00 01"))

        viewModel.handleExchangeCommands(
            listOf(
                CommandDTO.UpsertAddressBookContact("c1", "Böb", fields),
                CommandDTO.RemoveAddressBookContact("c1"),
            ),
        )

        assertEquals(
            listOf(
                Command.UpsertAddressBookContact(
                    "c1",
                    "Böb",
                    listOf(AddressBookField("phone", "Mobile", "+41 79 000 00 01")),
                ),
                Command.RemoveAddressBookContact("c1"),
            ),
            port.commands,
        )
        assertEquals(null, viewModel.addressBookPermissionRequest.value)
    }

    // @internal
    @Test
    fun permissionGrantExecutesOnlyThePendingCommand() {
        val port = FakeAddressBookCommandPort(granted = false)
        val viewModel = viewModel(port)
        val pending = CommandDTO.RemoveAddressBookContact("c1")

        viewModel.handleExchangeCommands(listOf(pending))

        assertEquals(pending, viewModel.addressBookPermissionRequest.value)
        assertEquals(emptyList<Command>(), port.commands)

        port.granted = true
        viewModel.onAddressBookPermissionResult(granted = true)

        assertEquals(listOf(Command.RemoveAddressBookContact("c1")), port.commands)
        assertEquals(null, viewModel.addressBookPermissionRequest.value)
    }

    // @internal
    @Test
    fun permissionDenialDropsPendingExecution() {
        val port = FakeAddressBookCommandPort(granted = false)
        val viewModel = viewModel(port)
        val pending = CommandDTO.UpsertAddressBookContact("c1", "Bob", emptyList())

        viewModel.handleExchangeCommands(listOf(pending))
        viewModel.onAddressBookPermissionResult(granted = false)

        assertEquals(emptyList<Command>(), port.commands)
        assertEquals(null, viewModel.addressBookPermissionRequest.value)
    }

    private fun viewModel(port: AddressBookCommandPort): CoreAppViewModel {
        val engine = VauchiRepository(context, OldStorageKeyProvider()).appEngine.also(engines::add)
        return CoreAppViewModel(appEngine = engine, addressBook = port)
    }
}
