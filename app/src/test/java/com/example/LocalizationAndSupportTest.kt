package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.UserPreferencesStore
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocaleFormatters
import com.example.ui.i18n.StringsEn
import com.example.ui.i18n.StringsHi
import com.example.ui.i18n.StringsHinglish
import com.example.util.SupportCategory
import com.example.util.SupportHelper
import com.example.util.SupportRequestDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.URLDecoder
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationAndSupportTest {

    private lateinit var context: Context
    private lateinit var store: UserPreferencesStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        store = UserPreferencesStore(context)
    }

    // -------------------------------------------------------------------------
    // 1. AppLanguage
    // -------------------------------------------------------------------------

    @Test
    fun `app language defines exactly EN, HI, and HINGLISH with expected codes and labels`() {
        val all = AppLanguage.values()
        assertEquals(3, all.size)

        assertEquals("en", AppLanguage.EN.code)
        assertEquals("English", AppLanguage.EN.englishName)
        assertEquals("English", AppLanguage.EN.nativeName)

        assertEquals("hi", AppLanguage.HI.code)
        assertEquals("Hindi", AppLanguage.HI.englishName)
        assertEquals("हिन्दी", AppLanguage.HI.nativeName)

        assertEquals("hinglish", AppLanguage.HINGLISH.code)
        assertEquals("Hinglish", AppLanguage.HINGLISH.englishName)
        assertEquals("Hinglish", AppLanguage.HINGLISH.nativeName)
    }

    @Test
    fun `fromCode handles case, whitespace, null, blank, and invalid codes safely`() {
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.HI, AppLanguage.fromCode("hi"))
        assertEquals(AppLanguage.HINGLISH, AppLanguage.fromCode("hinglish"))

        // Case & whitespace normalization
        assertEquals(AppLanguage.HI, AppLanguage.fromCode("  HI  "))
        assertEquals(AppLanguage.HINGLISH, AppLanguage.fromCode("\tHingLish\n"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("  EN "))

        // Null, blank, and unsupported codes fall back to EN
        assertEquals(AppLanguage.EN, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode(""))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("   "))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("fr"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("gu"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("xyz"))
    }

    // -------------------------------------------------------------------------
    // 2. Translation Dictionary Completeness (reflection)
    // -------------------------------------------------------------------------

    @Test
    fun `all 16 nested sections in AppStrings are non-blank and free of TODO placeholders in EN, HI, and HINGLISH`() {
        val sections = AppStrings::class.java.declaredFields.filterNot { it.isSynthetic }
        assertEquals("Expected 16 nested string sections in AppStrings", 16, sections.size)

        val dicts = listOf(
            "StringsEn" to StringsEn,
            "StringsHi" to StringsHi,
            "StringsHinglish" to StringsHinglish
        )

        dicts.forEach { (dictName, dict) ->
            val collected = collectStringFields(dict, dictName)
            assertTrue("$dictName should contain string properties", collected.isNotEmpty())

            val blankKeys = collected.filter { (_, value) -> value.isBlank() }.map { it.first }
            assertTrue(
                "$dictName has blank string entries: $blankKeys",
                blankKeys.isEmpty()
            )

            val todoKeys = collected
                .filter { (_, value) -> value.contains("TODO", ignoreCase = true) }
                .map { it.first }
            assertTrue(
                "$dictName contains placeholder TODO entries: $todoKeys",
                todoKeys.isEmpty()
            )
        }
    }

    @Test
    fun `StringsHi contains Devanagari script in core nav and settings labels`() {
        assertTrue(containsDevanagari(StringsHi.dashboard.title))
        assertTrue(containsDevanagari(StringsHi.nav.quotes))
        assertTrue(containsDevanagari(StringsHi.nav.customers))
        assertTrue(containsDevanagari(StringsHi.nav.products))
        assertTrue(containsDevanagari(StringsHi.nav.settings))
        assertTrue(containsDevanagari(StringsHi.settings.title))
        assertTrue(containsDevanagari(StringsHi.settings.contactSupport))
    }

    @Test
    fun `StringsHinglish is distinct from StringsHi and uses Roman script for support and action phrases`() {
        assertNotEquals(StringsHi.nav.quotes, StringsHinglish.nav.quotes)
        assertNotEquals(StringsHi.nav.settings, StringsHinglish.nav.settings)
        assertNotEquals(StringsHi.support.title, StringsHinglish.support.title)
        assertNotEquals(StringsHi.support.whatsappAction, StringsHinglish.support.whatsappAction)
        assertNotEquals(StringsHi.support.callAction, StringsHinglish.support.callAction)
        assertNotEquals(StringsHi.support.sendOnWhatsApp, StringsHinglish.support.sendOnWhatsApp)

        assertFalse(containsDevanagari(StringsHinglish.support.title))
        assertFalse(containsDevanagari(StringsHinglish.support.whatsappAction))
        assertFalse(containsDevanagari(StringsHinglish.support.callAction))
        assertFalse(containsDevanagari(StringsHinglish.support.sendOnWhatsApp))
        assertFalse(containsDevanagari(StringsHinglish.common.save))
        assertFalse(containsDevanagari(StringsHinglish.nav.newQuote))
    }

    // -------------------------------------------------------------------------
    // 3. Persistence & Isolation (UserPreferencesStore)
    // -------------------------------------------------------------------------

    @Test
    fun `selecting Hindi persists across a brand new UserPreferencesStore instance`() {
        val uid = "user_lang_hi_persist"
        val updated = store.setLanguage(uid, AppLanguage.HI)
        assertEquals(AppLanguage.HI.code, updated.languageCode)

        val reloaded = UserPreferencesStore(context).loadState(uid)
        assertEquals(AppLanguage.HI.code, reloaded.languageCode)
    }

    @Test
    fun `selecting Hinglish persists cleanly across reloads`() {
        val uid = "user_lang_hinglish_persist"
        val updated = store.setLanguage(uid, AppLanguage.HINGLISH)
        assertEquals(AppLanguage.HINGLISH.code, updated.languageCode)

        val reloaded = UserPreferencesStore(context).loadState(uid)
        assertEquals(AppLanguage.HINGLISH.code, reloaded.languageCode)
    }

    @Test
    fun `language preference is strictly isolated per user including guest`() {
        val userA = "user_a"
        val userB = "user_b"
        val guest = "guest"

        store.setLanguage(userA, AppLanguage.HI)
        store.setLanguage(userB, AppLanguage.HINGLISH)
        store.setLanguage(guest, AppLanguage.EN)

        val freshStore = UserPreferencesStore(context)
        assertEquals("hi", freshStore.loadState(userA).languageCode)
        assertEquals("hinglish", freshStore.loadState(userB).languageCode)
        assertEquals("en", freshStore.loadState(guest).languageCode)

        // Updating one user must never affect the others
        freshStore.setLanguage(userA, AppLanguage.EN)
        assertEquals("en", freshStore.loadState(userA).languageCode)
        assertEquals("hinglish", freshStore.loadState(userB).languageCode)
        assertEquals("en", freshStore.loadState(guest).languageCode)
    }

    @Test
    fun `invalid or corrupted languageCode in stored JSON safely falls back to en`() {
        val uid = "user_lang_invalid_json"
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(
            "appearance_$uid",
            """{"selectedThemeId":"default_light","languageCode":"fr"}"""
        ).apply()

        assertEquals("en", UserPreferencesStore(context).loadState(uid).languageCode)

        // Corrupted JSON falls back cleanly to default state ("en")
        prefs.edit().putString("appearance_$uid", "{not-valid-json").apply()
        assertEquals("en", UserPreferencesStore(context).loadState(uid).languageCode)
    }

    @Test
    fun `backward compatibility loads existing JSON without languageCode as en`() {
        val uid = "user_lang_legacy_json"
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(
            "appearance_$uid",
            """{"themeMode":"light","selectedThemeId":"default_light","fontScale":1.1}"""
        ).apply()

        val loaded = UserPreferencesStore(context).loadState(uid)
        assertEquals("en", loaded.languageCode)
        assertEquals(1.1f, loaded.fontScale, 0.001f)
    }

    // -------------------------------------------------------------------------
    // 4. Contact Support (SupportHelper)
    // -------------------------------------------------------------------------

    @Test
    fun `SupportHelper exposes exact contact constants, tel url, and mailto url`() {
        assertEquals("+91 99343 09053", SupportHelper.WHATSAPP_DISPLAY)
        assertEquals("https://wa.me/919934309053", SupportHelper.WHATSAPP_BASE_URL)
        assertEquals("7903603102", SupportHelper.PHONE_DISPLAY)
        assertEquals("tel:7903603102", SupportHelper.PHONE_TEL_URL)
        assertEquals("tel:7903603102", SupportHelper.buildTelUrl())
        assertEquals("support@whishpertales.store", SupportHelper.SUPPORT_EMAIL)
        assertEquals("mailto:support@whishpertales.store", SupportHelper.SUPPORT_EMAIL_MAILTO_URL)
        assertEquals("mailto:support@whishpertales.store", SupportHelper.buildEmailUrl())
    }

    @Test
    fun `buildEmailUrl encodes subject, body, special characters, and Devanagari text cleanly`() {
        val subject = "BizQuote Support - तकनीकी सहायता & Billing?"
        val body = "Need help with GST=18#tax + invoice\nलाइन 2: सहायता चाहिए"
        val url = SupportHelper.buildEmailUrl(subject = subject, body = body)

        val prefix = "mailto:support@whishpertales.store?"
        assertTrue("URL must start with $prefix, got: $url", url.startsWith(prefix))

        val query = url.removePrefix(prefix)
        val params = query.split("&").associate { pair ->
            val idx = pair.indexOf("=")
            pair.substring(0, idx) to pair.substring(idx + 1)
        }
        assertEquals(subject, URLDecoder.decode(params.getValue("subject"), "UTF-8"))
        assertEquals(body, URLDecoder.decode(params.getValue("body"), "UTF-8"))
        assertFalse("Encoded subject must not use '+' for spaces", params.getValue("subject").contains("+"))
        assertFalse("Encoded body must not use '+' for spaces", params.getValue("body").contains("+"))

        val subjectOnlyUrl = SupportHelper.buildEmailUrl(subject = "BizQuote Support")
        assertEquals("mailto:support@whishpertales.store?subject=BizQuote%20Support", subjectOnlyUrl)
    }

    @Test
    fun `all 3 locales include support email unavailable fallback and email subtitle`() {
        val dicts = listOf(
            "EN" to StringsEn,
            "HI" to StringsHi,
            "HINGLISH" to StringsHinglish
        )
        dicts.forEach { (label, strings) ->
            assertTrue("$label emailSubtitle must not be blank", strings.support.emailSubtitle.isNotBlank())
            assertTrue(
                "$label emailUnavailable must contain exact email support@whishpertales.store",
                strings.support.emailUnavailable.contains("support@whishpertales.store")
            )
            assertFalse(
                "$label contactSupportSubtitle should mention email",
                strings.settings.contactSupportSubtitle.isBlank()
            )
        }
    }

    @Test
    fun `buildWhatsAppUrl encodes special characters, newlines, and Devanagari text cleanly`() {
        val specialMessage = "Need help with GST & CGST? rate=18#tax + extra\nलाइन 2: सहायता चाहिए"
        val draft = SupportRequestDraft(
            category = SupportCategory.TECHNICAL_ISSUE,
            message = specialMessage
        )

        val url = SupportHelper.buildWhatsAppUrl(
            draft = draft,
            strings = StringsHi,
            appVersion = "1.2.3"
        )

        val prefix = "https://wa.me/919934309053?text="
        assertTrue("URL must start with $prefix, got: $url", url.startsWith(prefix))

        val encodedQuery = url.removePrefix(prefix)
        assertFalse("Raw '&' must be URL-encoded", encodedQuery.contains("&"))
        assertFalse("Raw '?' must be URL-encoded", encodedQuery.contains("?"))
        assertFalse("Raw '=' must be URL-encoded", encodedQuery.contains("="))
        assertFalse("Raw '#' must be URL-encoded", encodedQuery.contains("#"))
        assertFalse("Raw '+' must be URL-encoded", encodedQuery.contains("+"))
        assertFalse("Raw newline must be URL-encoded", encodedQuery.contains("\n"))

        val decoded = URLDecoder.decode(encodedQuery, "UTF-8")
        assertTrue(decoded.contains(specialMessage))
        assertTrue(decoded.contains("1.2.3"))
    }

    @Test
    fun `all 5 SupportCategory values produce distinct non-blank titles, descriptions, and WhatsApp messages in all 3 languages`() {
        val dictionaries = listOf(
            "EN" to StringsEn,
            "HI" to StringsHi,
            "HINGLISH" to StringsHinglish
        )
        val categories = SupportCategory.values()
        assertEquals(5, categories.size)

        dictionaries.forEach { (langLabel, strings) ->
            val titles = mutableSetOf<String>()
            val descriptions = mutableSetOf<String>()
            val messages = mutableSetOf<String>()

            categories.forEach { category ->
                val title = SupportHelper.categoryTitle(category, strings)
                val desc = SupportHelper.categoryDescription(category, strings)
                val msg = SupportHelper.buildWhatsAppMessage(
                    draft = SupportRequestDraft(
                        category = category,
                        message = "Sample message for $category"
                    ),
                    strings = strings,
                    appVersion = "2.0.0"
                )

                assertTrue("$langLabel title blank for $category", title.isNotBlank())
                assertTrue("$langLabel description blank for $category", desc.isNotBlank())
                assertTrue("$langLabel message blank for $category", msg.isNotBlank())

                titles.add(title)
                descriptions.add(desc)
                messages.add(msg)
            }

            assertEquals("$langLabel category titles must be distinct", 5, titles.size)
            assertEquals("$langLabel category descriptions must be distinct", 5, descriptions.size)
            assertEquals("$langLabel category WhatsApp messages must be distinct", 5, messages.size)
        }
    }

    @Test
    fun `FEATURE_CUSTOMIZATION draft includes feature name, current behavior, expected behavior, reason, and message`() {
        val draft = SupportRequestDraft(
            category = SupportCategory.FEATURE_CUSTOMIZATION,
            featureName = "Dual GST Columns",
            currentBehavior = "Only single tax column shows",
            expectedBehavior = "Show CGST and SGST separately",
            reason = "Required by enterprise clients",
            message = "Can we get this in the next release?"
        )

        val message = SupportHelper.buildWhatsAppMessage(
            draft = draft,
            strings = StringsEn,
            appVersion = "1.5.0"
        )

        assertTrue(message.contains("Dual GST Columns"))
        assertTrue(message.contains("Only single tax column shows"))
        assertTrue(message.contains("Show CGST and SGST separately"))
        assertTrue(message.contains("Required by enterprise clients"))
        assertTrue(message.contains("Can we get this in the next release?"))
        assertTrue(message.contains("1.5.0"))
    }

    // -------------------------------------------------------------------------
    // 5. LocaleFormatters
    // -------------------------------------------------------------------------

    @Test
    fun `formatCurrency preserves exact numeric value with rupee symbol across all 3 languages`() {
        AppLanguage.values().forEach { lang ->
            val formatted = LocaleFormatters.formatCurrency(1250.5, lang)
            assertTrue(
                "Expected rupee prefix for $lang, got: $formatted",
                formatted.startsWith("₹")
            )
            assertTrue(
                "Expected '1,250.50' in formatted currency for $lang, got: $formatted",
                formatted.contains("1,250.50")
            )
        }
    }

    @Test
    fun `formatDate returns non-blank formatted date across all 3 languages`() {
        val sampleMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.APRIL, 15, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        AppLanguage.values().forEach { lang ->
            val formatted = LocaleFormatters.formatDate(sampleMillis, lang)
            assertTrue(
                "Expected non-blank formatted date for $lang",
                formatted.isNotBlank()
            )
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun collectStringFields(instance: Any, path: String): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        for (field in instance.javaClass.declaredFields) {
            if (field.isSynthetic) continue
            field.isAccessible = true
            val value = field.get(instance) ?: continue
            val fieldPath = "$path.${field.name}"
            if (field.type == String::class.java) {
                results.add(fieldPath to (value as String))
            } else if (value.javaClass.`package`?.name == "com.example.ui.i18n") {
                results.addAll(collectStringFields(value, fieldPath))
            }
        }
        return results
    }

    private fun containsDevanagari(text: String): Boolean {
        return text.any { ch -> ch in '\u0900'..'\u097F' }
    }

    companion object {
        private const val PREFS_NAME = "bizquote_user_appearance_prefs"
    }
}
