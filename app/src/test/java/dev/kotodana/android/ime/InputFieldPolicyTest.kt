package dev.kotodana.android.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputFieldPolicyTest {
    @Test
    fun passwordFieldsArePrivate() {
        val text = InputType.TYPE_CLASS_TEXT
        listOf(
            text or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            text or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        ).forEach { assertTrue("inputType=$it", isPrivateInputField(it, 0)) }
    }

    @Test
    fun noPersonalizedLearningIsPrivate() {
        assertTrue(
            isPrivateInputField(
                InputType.TYPE_CLASS_TEXT,
                EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            )
        )
    }

    @Test
    fun ordinaryFieldsAreNotPrivate() {
        listOf(
            InputType.TYPE_NULL,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_CLASS_NUMBER,
            // 数値パスワードと同じ値だが、テキストでは URI を表す
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        ).forEach { assertFalse("inputType=$it", isPrivateInputField(it, EditorInfo.IME_ACTION_DONE)) }
    }
}
