package app.lawnchair.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import rikka.shizuku.Shizuku

private const val SHIZUKU_PERMISSION_REQUEST = 7142
private const val ONE_UI_HOME_PACKAGE = "com.sec.android.app.launcher"

fun switchToSamsungHome(context: Context) {
    val appContext = context.applicationContext
    if (!Shizuku.pingBinder()) {
        Toast.makeText(appContext, "Shizuku is not running. Start Shizuku and try again.", Toast.LENGTH_LONG).show()
        return
    }

    if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
        applyOneUiHome(appContext)
        return
    }

    val listener = object : Shizuku.OnRequestPermissionResultListener {
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
            if (requestCode != SHIZUKU_PERMISSION_REQUEST) return
            Shizuku.removeRequestPermissionResultListener(this)
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                applyOneUiHome(appContext)
            } else {
                showResult(appContext, "Shizuku permission was denied.")
            }
        }
    }
    Shizuku.addRequestPermissionResultListener(listener)
    try {
        Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST)
    } catch (exception: Exception) {
        Shizuku.removeRequestPermissionResultListener(listener)
        showResult(appContext, "Unable to request Shizuku permission: ${exception.message ?: "unknown error"}")
    }
}

private fun applyOneUiHome(context: Context) {
    Thread {
        try {
            val script = """
                component=${'$'}(cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME -p $ONE_UI_HOME_PACKAGE | grep -m1 '$ONE_UI_HOME_PACKAGE/')
                if [ -z "${'$'}component" ]; then
                    echo 'One UI Home activity was not found'
                    exit 42
                fi
                cmd package set-home-activity --user 0 "${'$'}component"
            """.trimIndent()
            val factory = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java).apply { isAccessible = true }
            val process = factory.invoke(null, arrayOf("sh", "-c", script), null, null) as Process
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val error = process.errorStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode == 0) {
                showResult(context, "Default launcher switched to One UI Home.")
            } else {
                val details = (error.ifBlank { output }).trim()
                showResult(context, details.ifBlank { "Could not switch to One UI Home (exit code $exitCode)." })
            }
        } catch (exception: Exception) {
            showResult(context, "Could not switch to One UI Home: ${exception.message ?: "unknown error"}")
        }
    }.start()
}

private fun showResult(context: Context, message: String) {
    Handler(Looper.getMainLooper()).post {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
