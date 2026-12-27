package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.AgentHubTask
import com.example.core.ApiHubService
import com.example.core.ApiHubSummary
import com.example.core.ApiProviderId
import com.example.core.MetaGraphHelper
import com.example.core.MetaLinkStatus
import com.example.core.SecureApiVault
import com.example.core.SocialPostDraft
import com.example.core.SocialTargetPlatform
import com.example.core.TokenHealth
import com.example.ui.screens.DataApiHubScreen
import com.example.ui.theme.CrimsonOrbitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiHubUnitTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun secureApiVault_masksEncryptsAndRedactsSecrets() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val vault = SecureApiVault(ctx)
        val rawToken = "EAAG_FAKE_TEST_TOKEN_9876"
        val rawSecret = "super_secret_app_key_4321"

        vault.saveProviderSecrets(ApiProviderId.META_GRAPH, rawToken, rawSecret)
        val loadedConfig = vault.loadProviderConfig(ApiProviderId.META_GRAPH)

        assertTrue(loadedConfig.hasPrimaryKey)
        assertEquals("••••••••9876", loadedConfig.maskedPrimaryKey)
        assertEquals("••••••••4321", loadedConfig.maskedSecondarySecret)
        assertNotEquals(rawToken, loadedConfig.maskedPrimaryKey)
        assertEquals(rawToken, vault.readPrimarySecret(ApiProviderId.META_GRAPH))
        assertEquals(rawSecret, vault.readSecondarySecret(ApiProviderId.META_GRAPH))

        val errorMsg = "HTTP 401 Bearer $rawToken failed with ?key=AIzaSyExampleKey1234567890"
        val sanitized = SecureApiVault.redactSecrets(errorMsg, listOf(rawToken, rawSecret))
        assertFalse(sanitized.contains(rawToken))
        assertFalse(sanitized.contains("AIzaSyExampleKey"))
    }

    @Test
    fun apiHubService_enforcesEnableToggleAndGuidesUserToHub() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val vault = SecureApiVault(ctx)
        val service = ApiHubService(ctx, vault)

        // Disabled by default -> helpful guidance directing to Data & API Hub
        val initialGuidance = service.checkTaskReadiness(AgentHubTask.YOUTUBE_LOOKUP)
        assertTrue(initialGuidance != null && initialGuidance.contains("Data & API Hub"))
        assertTrue(service.requireActiveKey(ApiProviderId.YOUTUBE_DATA).isFailure)

        // Save key & enable -> unlocks readiness
        service.saveProviderConfig(
            id = ApiProviderId.YOUTUBE_DATA,
            enabled = true,
            newPrimaryKeyOrNull = "AIzaTestYouTube1234",
            newSecondarySecretOrNull = null,
            extra1 = "",
            extra2 = "",
            extra3 = "",
            extra4 = "",
            backendProxyUrl = "",
            tokenExpiryDays = null
        )
        assertEquals(null, service.checkTaskReadiness(AgentHubTask.YOUTUBE_LOOKUP))
        assertEquals("AIzaTestYouTube1234", service.requireActiveKey(ApiProviderId.YOUTUBE_DATA).getOrNull())

        // Disable toggle -> blocks agent from using key even when saved
        service.setProviderEnabled(ApiProviderId.YOUTUBE_DATA, false)
        assertFalse(service.isProviderEnabledAndConfigured(ApiProviderId.YOUTUBE_DATA))
        assertTrue(service.requireActiveKey(ApiProviderId.YOUTUBE_DATA).isFailure)
    }

    @Test
    fun metaGraphHelper_validatesInstagramPublicHttpsRequirement() {
        val helper = MetaGraphHelper()
        val missingHttpsDraft = SocialPostDraft(
            caption = "Hello Meta!",
            localMediaUriString = "content://media/picker/101",
            publicImageUrl = "",
            platform = SocialTargetPlatform.INSTAGRAM
        )
        val (okInvalid, msgInvalid) = helper.buildPayloadPreview(
            draft = missingHttpsDraft,
            pageId = "111222",
            igAccountId = "333444",
            proxyUrl = ""
        )
        assertFalse(okInvalid)
        assertTrue(msgInvalid.contains("public HTTPS Image URL"))

        val validBothDraft = missingHttpsDraft.copy(
            publicImageUrl = "https://cdn.example.com/photo.jpg",
            platform = SocialTargetPlatform.BOTH
        )
        val (okValid, msgValid) = helper.buildPayloadPreview(
            draft = validBothDraft,
            pageId = "111222",
            igAccountId = "333444",
            proxyUrl = ""
        )
        assertTrue(okValid)
        assertTrue(msgValid.contains("/v21.0/111222/photos"))
        assertTrue(msgValid.contains("/v21.0/333444/media_publish"))
    }

    @Test
    fun tokenHealth_detectsExpiringAndExpiredStates() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val vault = SecureApiVault(ctx)
        val service = ApiHubService(ctx, vault)
        val now = 1_700_000_000_000L

        service.saveProviderConfig(
            id = ApiProviderId.META_GRAPH,
            enabled = true,
            newPrimaryKeyOrNull = "EAA_SAMPLE_9999",
            newSecondarySecretOrNull = "APP_SECRET_8888",
            extra1 = "999",
            extra2 = "888",
            extra3 = "777",
            extra4 = "verify",
            backendProxyUrl = "",
            tokenExpiryDays = 5
        )
        val cfg = service.providers.value.first { it.id == ApiProviderId.META_GRAPH }
        val exp = cfg.tokenExpiresAtMillis!!
        assertEquals(TokenHealth.EXPIRING_SOON, cfg.tokenHealth(exp - 2L * 24L * 60L * 60L * 1000L))
        assertEquals(TokenHealth.EXPIRED, cfg.tokenHealth(exp + 1000L))
        assertEquals(TokenHealth.HEALTHY, cfg.tokenHealth(now))
    }

    @Test
    fun dataApiHubScreen_filtersProvidersAndSwitchesToSocialManager() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val service = ApiHubService(ctx, SecureApiVault(ctx))
        var testAllTriggered = false

        composeRule.setContent {
            CrimsonOrbitTheme {
                DataApiHubScreen(
                    providers = service.providers.value,
                    summary = ApiHubSummary(totalProviders = 6, configuredCount = 1, activeCount = 1),
                    isTestingAll = false,
                    metaLinkStatus = MetaLinkStatus(facebookConnected = true, facebookPageName = "MOUSOMI Studio"),
                    socialDrafts = emptyList(),
                    socialActivityLogs = emptyList(),
                    pickedSocialImageUri = "",
                    socialPayloadPreview = null,
                    isPublishingSocial = false,
                    onTestAllConnections = { testAllTriggered = true },
                    onToggleProviderEnabled = { _, _ -> },
                    onSaveProviderConfig = { _, _, _, _, _, _, _, _, _ -> },
                    onTestProviderConnection = {},
                    onRevealSecretForView = { _, _ -> "" },
                    onCopySecret = { _, _ -> },
                    onClearProviderSecrets = {},
                    onPickSocialPhoto = {},
                    onSaveSocialDraft = {},
                    onDeleteSocialDraft = {},
                    onTestSocialPayload = {},
                    onPublishSocialNow = {}
                )
            }
        }

        composeRule.onNodeWithTag("hub_global_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_test_all_button").performClick()
        assertTrue(testAllTriggered)

        composeRule.onNodeWithTag("hub_search_input").performTextInput("Meta")
        composeRule.onNodeWithTag("provider_card_META_GRAPH").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("hub_subtab_social").performScrollTo().performClick()
        composeRule.onNodeWithTag("social_account_link_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("FB: MOUSOMI Studio").assertIsDisplayed()
    }
}
