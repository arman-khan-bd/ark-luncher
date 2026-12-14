package com.ak.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.ak.launcher.core.system.PackageUninstallLauncher
import org.junit.Assert.assertFalse
import org.junit.Test

class PackageUninstallAndNavGuardTest {

    @Test
    fun packageUninstallLauncherRejectsBlankPackageWithoutThrowing() {
        val dummyContext = object : android.content.ContextWrapper(null) {
            override fun startActivity(intent: Intent?) {
                error("Should never start activity for blank package")
            }

            override fun getPackageManager(): PackageManager {
                error("Should not query PackageManager for blank package")
            }
        }
        assertFalse(PackageUninstallLauncher.launch(dummyContext, ""))
        assertFalse(PackageUninstallLauncher.launch(dummyContext, "   "))
    }
}
