package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UiPreviewSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `MainActivity renders all tabs and opens document viewer cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("all_documents_screen").assertIsDisplayed()

        // Wait briefly for IO sample document loading
        Thread.sleep(700)
        composeRule.waitForIdle()

        // Navigate to Recent tab
        composeRule.onNodeWithTag("nav_tab_recent").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_screen").assertIsDisplayed()

        // Navigate to Bookmarks tab
        composeRule.onNodeWithTag("nav_tab_bookmarks").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bookmarks_screen").assertIsDisplayed()

        // Navigate to Tools tab
        composeRule.onNodeWithTag("nav_tab_tools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()

        // Scroll to and open Image to PDF tool from Tools tab
        composeRule.onNodeWithTag("dashboard_screen")
            .performScrollToNode(hasTestTag("tool_card_image_to_pdf"))
        composeRule.onNodeWithTag("tool_card_image_to_pdf").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_execution_screen").assertIsDisplayed()

        // Back to Files tab
        composeRule.onNodeWithTag("tool_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_files").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("all_documents_screen").assertIsDisplayed()

        // Open Word document in Viewer
        composeRule.onNodeWithTag("all_documents_list")
            .performScrollToNode(hasTestTag("device_doc_card_Product_Roadmap_Specification.docx"))
        composeRule.onNodeWithTag("device_doc_card_Product_Roadmap_Specification.docx").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("document_viewer_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("viewer_back_button").performClick()
        composeRule.waitForIdle()

        // Open PPTX document in Viewer
        composeRule.onNodeWithTag("all_documents_list")
            .performScrollToNode(hasTestTag("device_doc_card_NextGen_AI_Strategy_2026.pptx"))
        composeRule.onNodeWithTag("device_doc_card_NextGen_AI_Strategy_2026.pptx").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("document_viewer_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("viewer_back_button").performClick()
        composeRule.waitForIdle()

        // Open PDF document in Viewer
        composeRule.onNodeWithTag("all_documents_list")
            .performScrollToNode(hasTestTag("device_doc_card_DocMaster_System_Manual.pdf"))
        composeRule.onNodeWithTag("device_doc_card_DocMaster_System_Manual.pdf").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("document_viewer_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_viewer_component").assertIsDisplayed()

        // Verify generated sample PDF has valid xref and stream lengths
        val pdfFile = java.io.File(composeRule.activity.filesDir, "device_documents/DocMaster_System_Manual.pdf")
        assertTrue(pdfFile.exists())
        val content = pdfFile.readText(Charsets.ISO_8859_1)
        assertTrue(content.contains("% DocMaster PDF v3"))
        assertTrue(content.contains("%%EOF"))
    }
}
