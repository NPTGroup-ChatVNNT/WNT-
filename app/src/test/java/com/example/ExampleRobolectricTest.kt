package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("WNT | Soạn Thảo Word", appName)
  }

  @Test
  fun `new word document defaults to A4 portrait`() {
    val doc = com.example.model.CloudDocument()
    assertEquals(com.example.model.PageSize.A4, doc.pageSize)
    assertEquals(com.example.model.PageOrientation.PORTRAIT, doc.orientation)
  }
}
