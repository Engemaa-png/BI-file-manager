package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.app.screens.Guide
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The guide says something in every language it claims.
 *
 * A missing translation does not fail a build, it shows up as an English line in the middle of
 * an Arabic guide, so the guide is walked here and every title and body is read in all three.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GuideTest {

    private fun resourcesIn(language: String): android.content.res.Resources {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale(language))
        return context.createConfigurationContext(configuration).resources
    }

    @Test
    fun `every line of the guide is written in English, Arabic and German`() {
        val groups = Guide.groups
        assertTrue("the guide has groups", groups.isNotEmpty())
        groups.forEach { group ->
            assertTrue("a group has entries", group.entries.isNotEmpty())
        }
        listOf("en", "ar", "de").forEach { language ->
            val resources = resourcesIn(language)
            groups.forEach { group ->
                assertTrue(
                    "the group title is missing in $language",
                    resources.getString(group.title).isNotBlank(),
                )
                group.entries.forEach { entry ->
                    assertTrue(
                        "a title is missing in $language",
                        resources.getString(entry.title).isNotBlank(),
                    )
                    assertTrue(
                        "a body is missing in $language",
                        resources.getString(entry.body).isNotBlank(),
                    )
                }
            }
        }
    }

    @Test
    fun `no line of the guide is still English in Arabic or German`() {
        val english = resourcesIn("en")
        val titlesAndBodies = Guide.groups.flatMap { group ->
            listOf(group.title) + group.entries.flatMap { listOf(it.title, it.body) }
        }
        listOf("ar", "de").forEach { language ->
            val resources = resourcesIn(language)
            titlesAndBodies.forEach { id ->
                val said = resources.getString(id)
                assertTrue(
                    "still English in $language: $said",
                    said != english.getString(id),
                )
            }
        }
    }
}
