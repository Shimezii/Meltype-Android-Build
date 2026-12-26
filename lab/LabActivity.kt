// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.kazumaproject.markdownhelperkeyboard.setting_activity.MainActivity

/**
 * Compatibility entry point: redirects any legacy shortcut or intent targeting LabActivity
 * directly into the unified Sumire MainActivity settings screen.
 */
class LabActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        )
        finish()
    }
}
