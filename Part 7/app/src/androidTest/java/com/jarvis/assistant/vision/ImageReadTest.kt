package com.jarvis.assistant.vision

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImageReadTest {
    private fun sample(line: String): Bitmap {
        val image = Bitmap.createBitmap(1100, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.drawColor(Color.WHITE)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 82f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        canvas.drawText(line, 50f, 165f, ink)
        return image
    }

    @Test fun englishFromSyntheticImage() = runBlocking {
        val text = withTimeout(45000L) { SharedImageReader.recognize(sample("HELLO WORLD"), false) }
        assertTrue("Missing fixture text", text.contains("HELLO", true) && text.contains("WORLD", true))
    }

    @Test fun hindiFromSyntheticImage() = runBlocking {
        val text = withTimeout(45000L) { SharedImageReader.recognize(sample("भारत देश"), true) }
        assertTrue("Missing Hindi fixture text", text.contains("भारत"))
    }

    private fun control(id: Int, label: String) = UiElementInfo(
        id, label, "", "android.widget.Button", "demo:id/button",
        Rect(0, id * 100, 420, id * 100 + 96), true, false, false, false, false
    )

    @Test fun staleIdsAndDuplicateControlsDoNotResolve() {
        val engine = UiGroundingEngine()
        val initial = listOf(control(1, "Open"), control(2, "Back"))
        assertEquals(1, engine.findTargetElement(initial, "Open", elementId = 1)?.id)
        val changed = listOf(control(1, "Back"), control(2, "Open"))
        assertNull(engine.findTargetElement(changed, "Open", elementId = 1))
        assertNull(engine.findTargetElement(initial + control(3, "Open"), "Open"))
    }

    @Test fun editableAndPrivateStringsStayOutOfSummary() {
        val row = control(1, "private draft").copy(isEditable = true)
        val summary = UiGroundingEngine().formatElementsSummary(listOf(row, control(2, "OTP 123456")))
        assertFalse(summary.contains("private draft"))
        assertFalse(summary.contains("123456"))
        assertTrue(summary.contains("[hidden]"))
    }
}
