package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppIconManager
import com.example.data.AppIconOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppIconManagerTest {

    @Test
    fun `all 8 app icon options have valid preview drawables and switch aliases cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        assertEquals(8, AppIconOption.entries.size)
        AppIconOption.entries.forEach { option ->
            assertTrue("Expected drawable resource for ${option.name}", option.previewDrawableRes != 0)
        }

        val switched = AppIconManager.selectIcon(context, AppIconOption.COSMIC)
        assertTrue("Expected selectIcon to succeed", switched)
        assertEquals(AppIconOption.COSMIC, AppIconManager.selectedIcon.value)

        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            pm.getComponentEnabledSetting(ComponentName(context.packageName, AppIconOption.COSMIC.aliasClassName))
        )
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            pm.getComponentEnabledSetting(ComponentName(context.packageName, AppIconOption.DEFAULT.aliasClassName))
        )

        AppIconManager.init(context)
        assertEquals(AppIconOption.COSMIC, AppIconManager.selectedIcon.value)

        // Restore Default cleanly
        AppIconManager.selectIcon(context, AppIconOption.DEFAULT)
        assertEquals(AppIconOption.DEFAULT, AppIconManager.selectedIcon.value)
    }
}
