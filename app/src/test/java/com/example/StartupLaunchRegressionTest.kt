package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.core.app.ApplicationProvider
import com.example.data.UserPreferencesStore
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.UserAppearanceState
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupLaunchRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        composeRule.mainClock.autoAdvance = true
        val app = ApplicationProvider.getApplicationContext<Application>()
        runCatching {
            val dbId = app.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId).terminate()
        }
    }

    @Test
    fun `MainActivity cold launch succeeds even when FirebaseInitProvider has not run yet`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertTrue(FirebaseApp.getApps(activity.applicationContext).isNotEmpty())
        controller.pause().stop().destroy()
    }

    @Test
    fun `MainActivity repeated launch, background pause-resume, and recreate remain stable`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }

        // Launch 1 + pause/stop/resume + recreate
        val firstController = Robolectric.buildActivity(MainActivity::class.java).setup()
        val firstActivity = firstController.get()
        assertNotNull(firstActivity)
        firstController.pause().stop().restart().resume()
        firstController.recreate()
        firstController.destroy()

        // Launch 2 (fresh cold activity)
        val secondController = Robolectric.buildActivity(MainActivity::class.java).setup()
        val secondActivity = secondController.get()
        assertNotNull(secondActivity)
        secondController.destroy()
    }

    @Test
    fun `SessionViewModelStoreOwner supplies APPLICATION_KEY in defaultViewModelCreationExtras`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val owner = SessionViewModelStoreOwner(app)
        try {
            val extraApp = owner.defaultViewModelCreationExtras[APPLICATION_KEY]
            assertEquals(app, extraApp)
        } finally {
            owner.viewModelStore.clear()
        }
    }

    @Test
    fun `authenticated workspace mounts inside SessionViewModelStoreOwner without CreationExtras crash`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
        val prefsStore = UserPreferencesStore(app)
        composeRule.mainClock.autoAdvance = false
        var activeOwner: SessionViewModelStoreOwner? = null

        composeRule.setContent {
            val sessionOwner = remember {
                SessionViewModelStoreOwner(app).also { activeOwner = it }
            }
            DisposableEffect(sessionOwner) {
                onDispose { sessionOwner.viewModelStore.clear() }
            }
            CompositionLocalProvider(LocalViewModelStoreOwner provides sessionOwner) {
                MyApplicationTheme {
                    BizQuoteAuthenticatedWorkspace(
                        currentUserId = "startup_test_uid",
                        sessionEpoch = 1,
                        userEmailOrPhone = "startup@bizquote.in",
                        prefsStore = prefsStore,
                        appearanceState = UserAppearanceState.DEFAULT,
                        onAppearanceStateChanged = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("nav_tab_quotations").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_customers").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_products").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_business").assertIsDisplayed()
        activeOwner?.viewModelStore?.clear()
    }

    @Test
    fun `session rotation across sign-out and sign-in recreates clean SessionViewModelStoreOwner`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
        val prefsStore = UserPreferencesStore(app)
        composeRule.mainClock.autoAdvance = false
        var epoch by mutableIntStateOf(1)
        var userId by mutableStateOf("user_a")
        val owners = mutableListOf<SessionViewModelStoreOwner>()

        composeRule.setContent {
            key(userId, epoch) {
                val owner = remember(userId, epoch) {
                    SessionViewModelStoreOwner(app).also { owners.add(it) }
                }
                DisposableEffect(owner) {
                    onDispose { owner.viewModelStore.clear() }
                }
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    MyApplicationTheme {
                        BizQuoteAuthenticatedWorkspace(
                            currentUserId = userId,
                            sessionEpoch = epoch,
                            userEmailOrPhone = "$userId@bizquote.in",
                            prefsStore = prefsStore,
                            appearanceState = UserAppearanceState.DEFAULT,
                            onAppearanceStateChanged = {}
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("nav_tab_quotations").assertIsDisplayed()

        composeRule.runOnUiThread {
            userId = "user_b"
            epoch = 2
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("nav_tab_quotations").assertIsDisplayed()

        assertEquals(2, owners.size)
        assertTrue(owners[0] !== owners[1])
        owners.forEach { it.viewModelStore.clear() }
    }
}
